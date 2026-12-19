package com.akreutz.knitting.web

import com.akreutz.knitting.data.FormPart
import com.akreutz.knitting.data.FormStep
import com.akreutz.knitting.data.MAX_PROJECT_COLORS
import com.akreutz.knitting.data.NewPart
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectRepository
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.colorNameKey
import com.akreutz.knitting.data.contents
import com.akreutz.knitting.data.hasValidCells
import com.akreutz.knitting.data.paintedGrid
import com.akreutz.knitting.data.toNewStep
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.util.Locale

/** The status and JSON body to answer a browser's save with. */
data class WebAnswer(val status: Int, val json: String)

/** Reads projects for the browser and maps its saves onto the phone's own [ProjectRepository.edit] and [ProjectRepository.addWithParts]. */
class WebProjects(private val repository: ProjectRepository) {
    suspend fun list(): String =
        ProjectProtocol.encodeList(repository.projects.first(), repository.parts.first(), repository.steps.first())

    /** The project as JSON, or null if there is none with this id. */
    suspend fun get(id: Long): String? = repository.contents(id)?.let {
        ProjectProtocol.encode(it, it.revision)
    }

    suspend fun save(body: String): WebAnswer {
        val save = ProjectProtocol.parseSave(body) ?: return invalid()
        val id = save.id
        // The same rules as the phone's form: a name, and a name for every part once there are several.
        if (save.name.isBlank() || (save.parts.size > 1 && save.parts.any { it.name.isBlank() })) return invalid()
        return if (id == null) add(save) else edit(id, save)
    }

    private suspend fun add(save: ProjectSave): WebAnswer {
        // A new project has no ids to refer to.
        if (save.revision != null || save.parts.any { it.id != null || it.steps.any { s -> s.id != null } }) return invalid()
        val colors = save.colors.orEmpty()
        if (!areValid(colors, stored = emptyList())) return invalid()
        val colorIds = colors.map { it.id }.toSet()
        val parts = save.parts.mapIndexed { i, part ->
            val steps = part.steps.mapIndexed { j, step ->
                if (!step.hasValidGrid(colorIds)) return invalid(i, j)
                step.input.toNewStep(step.grid?.normalized()) ?: return invalid(i, j)
            }
            NewPart(part.name, part.count, steps)
        }
        val id = repository.addWithParts(save.name, save.description, parts, colors) ?: return invalid()
        return saved(id) ?: gone()
    }

    private suspend fun edit(id: Long, save: ProjectSave): WebAnswer {
        val current = repository.contents(id) ?: return gone()
        // Without the revision the browser's copy could not be told from a stale one.
        val revision = save.revision ?: return invalid()
        val colors = save.colors ?: current.colors
        if (!areValid(colors, stored = current.colors)) return invalid()
        val colorIds = colors.map { it.id }.toSet()
        val storedParts = current.parts.associateBy { it.id }
        val storedSteps = current.steps.associateBy { it.id }
        val seenParts = HashSet<Long>()
        val seenSteps = HashSet<Long>()
        val parts = save.parts.mapIndexed { i, part ->
            val partId = part.id
            if (partId != null && (partId !in storedParts || !seenParts.add(partId))) return invalid()
            val steps = part.steps.mapIndexed { j, step ->
                val stepId = step.id
                val stored = stepId?.let { storedSteps[it] }
                if (stepId != null && (stored == null || !seenSteps.add(stepId))) return invalid()
                if (!step.hasValidGrid(colorIds)) return invalid(i, j)
                if (stored != null) {
                    val storedNew = stored.toNewStep()
                    // A grid painted in the browser replaces the stored one; without one the stored grid stays.
                    val grid = step.grid?.normalized() ?: storedNew.paintedGrid()
                    val new = step.input.toNewStep(grid) ?: return invalid(i, j)
                    // An unchanged step is left alone, so saving without changes changes nothing.
                    FormStep.Existing(stored, edited = if (new == storedNew.asSaved()) null else new)
                } else {
                    FormStep.Added(step.input.toNewStep(step.grid?.normalized()) ?: return invalid(i, j))
                }
            }
            FormPart(partId = partId ?: 0, name = part.name, count = part.count, steps = steps)
        }
        val saved = repository.edit(
            id, save.name, save.description, parts,
            removedPartIds = storedParts.keys.filter { it !in seenParts },
            removedStepIds = storedSteps.keys.filter { it !in seenSteps },
            expectedRevision = revision,
            colors = colors,
        )
        if (saved) return saved(id) ?: gone()
        return if (repository.contents(id) == null) gone() else WebAnswer(409, """{"error":"changed"}""")
    }

    /**
     * Whether the phone's form would accept [colors] for a project that has the colors [stored]: names that are all there and
     * differ, roles that differ, not too many, and ids of the project's own colors or negative ones for added colors.
     */
    private fun areValid(colors: List<ProjectColor>, stored: List<ProjectColor>): Boolean {
        val storedIds = stored.map { it.id }.toSet()
        return colors.size <= maxOf(MAX_PROJECT_COLORS, stored.size) &&
            colors.all { it.name.isNotBlank() && (it.id < 0 || it.id in storedIds) } &&
            colors.distinctBy { it.id }.size == colors.size &&
            colors.distinctBy { colorNameKey(it.name) }.size == colors.size &&
            colors.mapNotNull { it.role }.let { roles -> roles.distinctBy(::colorNameKey).size == roles.size }
    }

    /**
     * Whether the step uses only the project's colors, those with [colorIds], and its grid from the browser, if it sent one,
     * could have been painted by the app.
     */
    private fun SaveStep.hasValidGrid(colorIds: Set<Long>): Boolean =
        colorIds.containsAll(input.colorIds) &&
            (grid == null || grid.hasValidCells() && colorIds.containsAll(grid.colorIds))

    /** The grid with its digits as the app writes them, in upper case. */
    private fun PaintedGrid.normalized() =
        copy(stitches = stitches.uppercase(Locale.ROOT), colors = colors.uppercase(Locale.ROOT))

    /** This step as saving it unchanged would store it: its grid without layers nothing is painted on and unused colors. */
    private fun NewStep.asSaved(): NewStep {
        if (type != StepType.Pattern) return this
        val grid = paintedGrid()?.withoutUnusedColors()
        return copy(
            patternStitches = grid?.storedStitches, patternColors = grid?.storedColors, patternColorIds = grid?.storedColorIds,
            patternGuides = grid?.storedGuides,
        )
    }

    private suspend fun saved(id: Long): WebAnswer? =
        get(id)?.let { WebAnswer(200, it) }

    private fun gone() = WebAnswer(404, """{"error":"gone"}""")

    private fun invalid(part: Int? = null, step: Int? = null): WebAnswer {
        val json = JSONObject().put("error", "invalid")
        if (part != null && step != null) json.put("part", part).put("step", step)
        return WebAnswer(400, json.toString())
    }
}
