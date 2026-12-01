package com.akreutz.knitting.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

/**
 * Reads and changes projects and their steps; the counters are [CounterRepository]'s. Changes that take several
 * statements are made in one transaction, so they happen completely or not at all.
 */
class ProjectRepository(private val db: KnittingDatabase) {
    private val dao = db.projectDao()

    val projects: Flow<List<Project>> = dao.observeAll()
    val steps: Flow<List<Step>> = dao.observeAllSteps()

    suspend fun hasProjectInProgress(): Boolean = dao.getAll().any { it.status == ProjectStatus.InProgress }

    /** Adds a project with [steps] in order; does nothing if [name] is blank. */
    suspend fun add(name: String, description: String, steps: List<NewStep> = emptyList()) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        db.withTransaction {
            val projectId = dao.insert(Project(name = trimmedName, description = description.trim().ifEmpty { null }))
            steps.forEachIndexed { position, step -> dao.insertStep(step.toStep(projectId).copy(position = position)) }
        }
    }

    /**
     * Saves the project form: [steps] is the final step list in order, [removedStepIds] the existing ones to delete.
     * Edited steps keep the counters they have by now, not the ones they had when the form opened.
     */
    suspend fun edit(
        projectId: Long,
        name: String,
        description: String,
        steps: List<FormStep> = emptyList(),
        removedStepIds: List<Long> = emptyList(),
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        db.withTransaction {
            dao.updateDetails(projectId, trimmedName, description.trim().ifEmpty { null })
            removedStepIds.forEach { dao.deleteStep(it) }
            steps.forEachIndexed { position, formStep ->
                when (formStep) {
                    is FormStep.Existing -> {
                        val edited = formStep.edited
                        if (edited != null) {
                            dao.getStep(formStep.step.id)?.let { dao.updateStep(it.withDefinition(edited)) }
                        }
                        dao.updateStepPosition(formStep.step.id, position)
                    }
                    is FormStep.Added -> dao.insertStep(formStep.step.toStep(projectId).copy(position = position))
                }
            }
        }
    }

    /** Adds a new Created project named [name] with the project's description and a fresh copy of its steps. */
    suspend fun duplicate(projectId: Long, name: String) = db.withTransaction {
        val project = dao.getProject(projectId) ?: return@withTransaction
        val copyId = dao.insert(Project(name = name, description = project.description))
        // Counters start over; the charted grids are kept.
        dao.getSteps(projectId).forEach {
            dao.insertStep(it.copy(id = 0, projectId = copyId, progress = 0, patternRow = 0))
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
        // A reset starts the project over, so its step counters go back to 0 too.
        if (status == ProjectStatus.Created) dao.resetStepProgress(projectId)
    }

    suspend fun delete(projectId: Long) = dao.delete(projectId)

    suspend fun setPatternCells(stepId: Long, cells: String) = dao.updatePatternCells(stepId, cells)

    /** Gives the step [targetId] its own copy of the grid of [sourceId]: type, size and painted cells. */
    suspend fun copyPatternGrid(targetId: Long, sourceId: Long) = db.withTransaction {
        val source = dao.getStep(sourceId) ?: return@withTransaction
        val rows = source.patternRows ?: return@withTransaction
        val columns = source.patternColumns ?: return@withTransaction
        dao.updatePatternGrid(targetId, source.patternType, rows, columns, source.patternCells)
    }

    /** Replaces the grid of the step [stepId]: same type, new size and cells. */
    suspend fun replacePatternGrid(stepId: Long, rows: Int, columns: Int, cells: String) = db.withTransaction {
        val step = dao.getStep(stepId) ?: return@withTransaction
        dao.updatePatternGrid(stepId, step.patternType, rows, columns, cells)
    }
}
