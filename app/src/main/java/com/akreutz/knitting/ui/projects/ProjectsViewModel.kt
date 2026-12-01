package com.akreutz.knitting.ui.projects

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.akreutz.knitting.data.DataContainer
import com.akreutz.knitting.data.FormStep
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.Step
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DataContainer.get(application).projects
    private val counters = DataContainer.get(application).counters

    val projects: StateFlow<List<Project>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stepsByProject: StateFlow<Map<Long, List<Step>>> = repository.steps
        .map { steps -> steps.groupBy { it.projectId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Reads the database once, since [projects] starts out empty before Room has delivered anything. */
    suspend fun hasProjectInProgress(): Boolean = repository.hasProjectInProgress()

    fun setPatternCells(step: Step, cells: String) {
        viewModelScope.launch { repository.setPatternCells(step.id, cells) }
    }

    /** Gives [target] its own copy of [source]'s grid: type, size and painted cells. */
    fun copyPatternGrid(target: Step, source: Step) {
        viewModelScope.launch { repository.copyPatternGrid(target.id, source.id) }
    }

    /** Replaces [step]'s grid with one read from a file: same type, new size and cells. */
    internal fun importPatternGrid(step: Step, grid: ImportedGrid) {
        viewModelScope.launch { repository.replacePatternGrid(step.id, grid.rows, grid.columns, grid.cells) }
    }

    /** Moves the step's count one tap of its + ([delta] = 1) or - (-1) button. */
    fun stepCount(step: Step, delta: Int) {
        viewModelScope.launch { counters.stepCount(step.id, delta) }
    }

    /**
     * Moves a pattern step one row forward or back, where finishing a repeat's last row completes that repeat, or a
     * shaping step one round, where the last round of its interval makes the increase or decrease.
     */
    fun stepPatternRow(step: Step, delta: Int) {
        viewModelScope.launch { counters.stepPatternRow(step.id, delta) }
    }

    fun setStatus(project: Project, status: ProjectStatus) {
        viewModelScope.launch { repository.setStatus(project.id, status) }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch { repository.delete(project.id) }
    }

    /** Saves the project form: [steps] is the final step list in order, [removedSteps] the existing ones to delete. */
    fun editProject(
        project: Project,
        name: String,
        description: String,
        steps: List<FormStep>,
        removedSteps: List<Step>,
    ) {
        viewModelScope.launch {
            repository.edit(project.id, name, description, steps, removedSteps.map { it.id })
        }
    }

    /** Adds a new Created project named [name] with [project]'s description and a fresh copy of its steps. */
    fun duplicateProject(project: Project, name: String) {
        viewModelScope.launch { repository.duplicate(project.id, name) }
    }

    fun addProject(name: String, description: String, steps: List<NewStep>) {
        viewModelScope.launch { repository.add(name, description, steps) }
    }
}
