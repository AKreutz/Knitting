package com.akreutz.knitting.ui.projects

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.akreutz.knitting.data.CounterRepository
import com.akreutz.knitting.data.KnittingDatabase
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.progressTarget
import com.akreutz.knitting.data.usesShapingRounds
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = KnittingDatabase.get(application).projectDao()
    private val counters = CounterRepository(dao)

    val projects: StateFlow<List<Project>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stepsByProject: StateFlow<Map<Long, List<Step>>> = dao.observeAllSteps()
        .map { steps -> steps.groupBy { it.projectId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Reads the database once, since [projects] starts out empty before Room has delivered anything. */
    suspend fun hasProjectInProgress(): Boolean =
        dao.observeAll().first().any { it.status == ProjectStatus.InProgress }

    private fun NewStep.toStep(projectId: Long) = Step(
        projectId = projectId,
        name = name.trim(),
        type = type,
        color = color,
        targetRows = targetRows,
        stitchCount = stitchCount,
        method = method,
        needleSize = needleSize,
        description = description,
        shapingCount = shapingCount,
        pattern = pattern,
        shapingInterval = shapingInterval,
        patternType = patternType,
        rowPattern = rowPattern,
        patternRows = patternRows,
        patternColumns = patternColumns,
        patternRepeats = patternRepeats,
        trackInCm = trackInCm,
        targetMm = targetMm,
    )

    fun setPatternCells(step: Step, cells: String) {
        viewModelScope.launch { dao.updatePatternCells(step.id, cells) }
    }

    /** Gives [target] its own copy of [source]'s grid: type, size and painted cells. */
    fun copyPatternGrid(target: Step, source: Step) {
        val rows = source.patternRows ?: return
        val columns = source.patternColumns ?: return
        viewModelScope.launch {
            dao.updatePatternGrid(target.id, source.patternType, rows, columns, source.patternCells)
        }
    }

    /** Replaces [step]'s grid with one read from a file: same type, new size and cells. */
    internal fun importPatternGrid(step: Step, grid: ImportedGrid) {
        viewModelScope.launch {
            dao.updatePatternGrid(step.id, step.patternType, grid.rows, grid.columns, grid.cells)
        }
    }

    fun setStepProgress(step: Step, progress: Int) {
        viewModelScope.launch { counters.setProgress(step, progress) }
    }

    /**
     * Moves a pattern step one row forward or back, where finishing a repeat's last row completes that repeat, or a
     * shaping step one round, where the last round of its interval makes the increase or decrease.
     */
    fun stepPatternRow(step: Step, delta: Int) {
        viewModelScope.launch { counters.stepPatternRow(step, delta) }
    }

    fun setStatus(project: Project, status: ProjectStatus) {
        // Starting stamps today's date once and finishing does the same for completedAt.
        // Resetting to Created clears both; reopening a finished project clears completedAt.
        val now = System.currentTimeMillis()
        val startedAt = when (status) {
            ProjectStatus.Created -> null
            ProjectStatus.InProgress -> project.startedAt ?: now
            ProjectStatus.Finished -> project.startedAt
        }
        val completedAt = if (status == ProjectStatus.Finished) project.completedAt ?: now else null
        viewModelScope.launch {
            dao.updateStatus(project.id, status, startedAt, completedAt)
            // A reset starts the project over, so its step counters go back to 0 too.
            if (status == ProjectStatus.Created) dao.resetStepProgress(project.id)
        }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch { dao.delete(project) }
    }

    /** Saves the project form: [steps] is the final step list in order, [removedSteps] the existing ones to delete. */
    internal fun editProject(
        project: Project,
        name: String,
        description: String,
        steps: List<FormStep> = emptyList(),
        removedSteps: List<Step> = emptyList(),
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        viewModelScope.launch {
            dao.updateDetails(project.id, trimmedName, description.trim().ifEmpty { null })
            removedSteps.forEach { dao.deleteStep(it) }
            steps.forEachIndexed { position, formStep ->
                when (formStep) {
                    is FormStep.Existing -> {
                        val edited = formStep.edited
                        if (edited == null) {
                            if (formStep.step.position != position) dao.updateStepPosition(formStep.step.id, position)
                        } else {
                            dao.updateStep(editedStep(formStep.step, edited, project.id).copy(position = position))
                        }
                    }
                    is FormStep.Added -> dao.insertStep(formStep.step.toStep(project.id).copy(position = position))
                }
            }
        }
    }

    private fun editedStep(old: Step, new: NewStep, projectId: Long): Step {
        // The painted cells only stay valid while the grid keeps its type and size.
        val sameGrid = old.type == StepType.Pattern && new.type == StepType.Pattern &&
            old.patternType == new.patternType &&
            old.patternRows == new.patternRows &&
            old.patternColumns == new.patternColumns
        val updated = new.toStep(projectId).copy(
            id = old.id,
            patternCells = old.patternCells.takeIf { sameGrid },
        )
        // Keep the counters, but never beyond the edited targets (e.g. fewer repeats than done).
        val progress = old.progress.coerceIn(0, updated.progressTarget() ?: 0)
        val patternRows = updated.patternRows
        val patternRow = if (updated.type == StepType.Pattern && patternRows != null &&
            (updated.trackInCm || progress < (updated.progressTarget() ?: 0))
        ) {
            old.patternRow.coerceIn(0, patternRows - 1)
        } else if (updated.usesShapingRounds() && progress < (updated.progressTarget() ?: 0)) {
            old.patternRow.coerceIn(0, (updated.shapingInterval ?: 1) - 1)
        } else {
            0
        }
        return updated.copy(progress = progress, patternRow = patternRow)
    }

    /** Adds a new Created project named [name] with [project]'s description and a fresh copy of its steps. */
    fun duplicateProject(project: Project, name: String) {
        viewModelScope.launch {
            val copyId = dao.insert(Project(name = name, description = project.description))
            // Counters start over; the charted grids are kept.
            dao.getSteps(project.id).forEach {
                dao.insertStep(it.copy(id = 0, projectId = copyId, progress = 0, patternRow = 0))
            }
        }
    }

    fun addProject(name: String, description: String, steps: List<NewStep> = emptyList()) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        viewModelScope.launch {
            val projectId = dao.insert(
                Project(
                    name = trimmedName,
                    description = description.trim().ifEmpty { null },
                ),
            )
            steps.forEachIndexed { position, step -> dao.insertStep(step.toStep(projectId).copy(position = position)) }
        }
    }
}
