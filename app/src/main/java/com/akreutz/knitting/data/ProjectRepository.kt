package com.akreutz.knitting.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

/**
 * Reads and changes projects, their parts and their steps; the counters are [CounterRepository]'s. Changes that take
 * several statements are made in one transaction, so they happen completely or not at all.
 */
class ProjectRepository(private val db: KnittingDatabase) {
    private val dao = db.projectDao()

    val projects: Flow<List<Project>> = dao.observeAll()
    val parts: Flow<List<Part>> = dao.observeAllParts()
    val steps: Flow<List<Step>> = dao.observeAllSteps()
    val colors: Flow<List<ProjectColor>> = dao.observeAllColors()

    /** See [contents]; reads in the current transaction if there is one. */
    internal suspend fun read(projectId: Long): ProjectContents? =
        dao.getProject(projectId)?.let {
            ProjectContents(it, dao.getParts(projectId), dao.getSteps(projectId), dao.getColors(projectId))
        }

    suspend fun hasProjectInProgress(): Boolean = dao.getAll().any { it.status == ProjectStatus.InProgress }

    /** Adds a project made in one piece with [steps] in order; does nothing if [name] is blank. */
    suspend fun add(name: String, description: String, steps: List<NewStep> = emptyList()) =
        addWithParts(name, description, listOf(NewPart(steps = steps)))

    /**
     * Adds a project with [parts] in order, each with its steps in order, and the [colors] the steps refer to by the ids
     * they have here; returns its id, or null (and adds nothing) if [name] is blank.
     */
    suspend fun addWithParts(
        name: String,
        description: String,
        parts: List<NewPart>,
        colors: List<ProjectColor> = emptyList(),
    ): Long? {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return null
        return db.withTransaction {
            val projectId = dao.insert(Project(name = trimmedName, description = description.trim().ifEmpty { null }))
            val colorIds = saveColors(projectId, colors)
            // Every project has at least one part to hold its steps.
            parts.ifEmpty { listOf(NewPart()) }.forEachIndexed { partPosition, part ->
                val partId = dao.insertPart(
                    Part(projectId = projectId, name = part.name.trim(), count = part.count.coerceIn(1, MAX_PART_COUNT), position = partPosition),
                )
                part.steps.forEachIndexed { position, step ->
                    dao.insertStep(step.mapColors(colorIds::get).toStep(projectId, partId).copy(position = position))
                }
            }
            projectId
        }
    }

    /**
     * Makes [colors] the project's, in order: its existing ones among them are updated, the others are added as new ones, and
     * existing ones that are missing are deleted. Returns the id to store for each id in [colors].
     */
    private suspend fun saveColors(projectId: Long, colors: List<ProjectColor>): Map<Long, Long> {
        val existing = dao.getColors(projectId).map { it.id }.toSet()
        (existing - colors.map { it.id }.toSet()).forEach { dao.deleteColor(it) }
        return colors.withIndex().associate { (position, color) ->
            val name = color.name.trim()
            val role = color.role?.trim()?.ifEmpty { null }
            color.id to if (color.id in existing) {
                dao.updateColor(color.id, name, role, position)
                color.id
            } else {
                dao.insertColor(ProjectColor(projectId = projectId, name = name, role = role, position = position))
            }
        }
    }

    /**
     * Saves the project form: [parts] are the final parts in order, each with its final steps in order, and
     * [removedPartIds] and [removedStepIds] the existing ones to delete. Edited steps keep the counters they have by now,
     * not the ones they had when the form opened, as far as they still fit; a part knitted fewer times loses the
     * counters of the copies it no longer has. [colors] are the final colors, which the steps refer to; a step loses
     * the ones that are not among them. Null keeps the project's colors as they are. Returns false and changes nothing if the project is gone or, when
     * [expectedRevision] is given, it is no longer the [projectRevision] the form was made from; true when saved.
     */
    suspend fun edit(
        projectId: Long,
        name: String,
        description: String,
        parts: List<FormPart>,
        removedPartIds: List<Long> = emptyList(),
        removedStepIds: List<Long> = emptyList(),
        expectedRevision: String? = null,
        colors: List<ProjectColor>? = null,
    ): Boolean {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return false
        return db.withTransaction {
            val current = read(projectId) ?: return@withTransaction false
            if (expectedRevision != null && current.revision != expectedRevision) {
                return@withTransaction false
            }
            dao.updateDetails(projectId, trimmedName, description.trim().ifEmpty { null })
            val colorIds = saveColors(projectId, colors ?: current.colors)
            removedStepIds.forEach { dao.deleteStep(it) }
            val partIds = parts.mapIndexed { partPosition, part ->
                val count = part.count.coerceIn(1, MAX_PART_COUNT)
                val partId = if (part.partId == 0L) {
                    dao.insertPart(Part(projectId = projectId, name = part.name.trim(), count = count, position = partPosition))
                } else {
                    dao.updatePart(part.partId, part.name.trim(), count, partPosition)
                    part.partId
                }
                part.steps.forEachIndexed { position, formStep ->
                    when (formStep) {
                        is FormStep.Existing -> {
                            dao.updateStepPlace(formStep.step.id, partId, position)
                            val step = dao.getStep(formStep.step.id)
                            // A step that was not edited changes only when it loses a color.
                            val new = (formStep.edited ?: step?.toNewStep())?.mapColors(colorIds::get)
                            if (step != null && new != null && new != step.toNewStep()) {
                                val updated = step.withDefinition(new)
                                dao.updateStep(updated)
                                dao.getCounters(step.id).forEach { dao.upsertCounter(it.clampedTo(updated)) }
                            }
                        }
                        is FormStep.Added -> dao.insertStep(
                            formStep.step.mapColors(colorIds::get).toStep(projectId, partId).copy(position = position),
                        )
                    }
                }
                partId to count
            }
            // Only now, so a step moved out of a removed part is not deleted along with it.
            removedPartIds.forEach { dao.deletePart(it) }
            // After the steps found their parts, so the counters of a step moved to a part with fewer copies go too.
            partIds.forEach { (partId, count) -> dao.deleteCountersFrom(partId, count) }
            true
        }
    }

    /** Adds a new Created project named [name] with the project's description and a fresh copy of its colors, parts and steps. */
    suspend fun duplicate(projectId: Long, name: String) = db.withTransaction {
        val project = dao.getProject(projectId) ?: return@withTransaction
        val copyId = dao.insert(Project(name = name, description = project.description))
        val steps = dao.getSteps(projectId).groupBy { it.partId }
        val colorIds = saveColors(copyId, dao.getColors(projectId))
        // Counters start over; the charted grids are kept.
        dao.getParts(projectId).forEach { part ->
            val partId = dao.insertPart(part.copy(id = 0, projectId = copyId))
            steps[part.id].orEmpty().forEach {
                dao.insertStep(it.withColors(colorIds::get).copy(id = 0, projectId = copyId, partId = partId))
            }
        }
    }

    /**
     * Makes the projects [otherIds] parts of the project [projectId], which is then named [name], and removes them as
     * projects. Their parts follow the project's own, in the order given, and keep their steps and counters. A part
     * without a name, as every project made in one piece has, is named after the project it came from, so that "Left
     * sock" and "Right sock" become the parts of "Socks". The combined project is in progress if any of them was, and
     * finished only if all were. The others' colors are added unless the project has one of the same name.
     * Returns false and changes nothing when that would make more than [MAX_PROJECT_COLORS] colors.
     */
    suspend fun combine(projectId: Long, otherIds: List<Long>, name: String): Boolean {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return true
        return db.withTransaction {
            val project = dao.getProject(projectId) ?: return@withTransaction true
            val others = otherIds.distinct().filter { it != projectId }.mapNotNull { dao.getProject(it) }
            if (others.isEmpty()) return@withTransaction true
            // Every color has an id of its own, so those of all the others can be looked up together.
            val adopted = dao.getColors(projectId).adopting(others.flatMap { dao.getColors(it.id) })
                ?: return@withTransaction false
            val savedIds = saveColors(projectId, adopted.colors)
            var position = 0
            for (source in listOf(project) + others) {
                dao.getParts(source.id).forEach { part ->
                    dao.movePart(part.id, projectId, part.name.ifBlank { source.name }, position++)
                }
                if (source.id != projectId) {
                    dao.getSteps(source.id).forEach { step ->
                        dao.updateStep(step.withColors { id -> adopted.ids[id]?.let(savedIds::get) })
                    }
                    dao.moveSteps(source.id, projectId)
                    dao.delete(source.id)
                }
            }
            val all = listOf(project) + others
            val status = when {
                all.any { it.status == ProjectStatus.InProgress } -> ProjectStatus.InProgress
                all.all { it.status == ProjectStatus.Finished } -> ProjectStatus.Finished
                // Some finished, the rest not started: knitting goes on.
                all.any { it.status == ProjectStatus.Finished } -> ProjectStatus.InProgress
                else -> ProjectStatus.Created
            }
            // The earliest start, or today for a project that only gets started by combining.
            val startedAt = if (status == ProjectStatus.Created) {
                null
            } else {
                all.mapNotNull { it.startedAt }.minOrNull() ?: System.currentTimeMillis()
            }
            val completedAt = all.mapNotNull { it.completedAt }.maxOrNull()
                ?.takeIf { status == ProjectStatus.Finished }
            val description = project.description ?: others.firstNotNullOfOrNull { it.description }
            dao.updateDetails(projectId, trimmedName, description)
            dao.updateStatus(projectId, status, startedAt, completedAt)
            dao.updateActivePart(projectId, null, 0)
            true
        }
    }

    suspend fun setStatus(projectId: Long, status: ProjectStatus) = db.withTransaction {
        val project = dao.getProject(projectId) ?: return@withTransaction
        // Starting stamps today's date once and finishing does the same for completedAt.
        // Resetting to Created clears both; reopening a finished project clears completedAt.
        val now = System.currentTimeMillis()
        val startedAt = when (status) {
            ProjectStatus.Created -> null
            ProjectStatus.InProgress -> project.startedAt ?: now
            ProjectStatus.Finished -> project.startedAt
        }
        val completedAt = if (status == ProjectStatus.Finished) project.completedAt ?: now else null
        dao.updateStatus(projectId, status, startedAt, completedAt)
        // A reset starts the project over, so its counters go back to 0 and it starts with its first part again.
        if (status == ProjectStatus.Created) {
            dao.deleteCounters(projectId)
            dao.updateActivePart(projectId, null, 0)
        }
    }

    suspend fun delete(projectId: Long) = dao.delete(projectId)
}
