package com.akreutz.knitting.ui.projects

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.akreutz.knitting.data.DataContainer
import com.akreutz.knitting.data.FormPart
import com.akreutz.knitting.data.NewPart
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.ProjectTracking
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.TrackedPart
import com.akreutz.knitting.data.TrackedStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DataContainer.get(application).projects
    private val counters = DataContainer.get(application).counters
    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val sortState = MutableStateFlow(
        ProjectSort.entries.firstOrNull { it.name == prefs.getString(KEY_SORT, null) } ?: ProjectSort.Newest,
    )

    /** The order of the projects list, kept across launches. */
    val sort: StateFlow<ProjectSort> = sortState.asStateFlow()

    fun setSort(sort: ProjectSort) {
        sortState.value = sort
        prefs.edit { putString(KEY_SORT, sort.name) }
    }

    val projects: StateFlow<List<Project>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stepsByProject: StateFlow<Map<Long, List<Step>>> = repository.steps
        .map { steps -> steps.groupBy { it.projectId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val partsByProject: StateFlow<Map<Long, List<Part>>> = repository.parts
        .map { parts -> parts.groupBy { it.projectId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The colors of every project in order, by project id. */
    val colorsByProject: StateFlow<Map<Long, List<ProjectColor>>> = repository.colors
        .map { colors -> colors.groupBy { it.projectId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Every project's part copies with their counters, by project id. */
    val trackingByProject: StateFlow<Map<Long, ProjectTracking>> = counters.tracking
        .map { tracking -> tracking.associateBy { it.project.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Reads the database once, since [projects] starts out empty before Room has delivered anything. */
    suspend fun hasProjectInProgress(): Boolean = repository.hasProjectInProgress()

    /** Moves the step's count one tap of its + ([delta] = 1) or - (-1) button. */
    fun stepCount(step: TrackedStep, delta: Int) {
        viewModelScope.launch { counters.stepCount(step.id, step.copy, delta) }
    }

    /**
     * Moves a pattern step one row forward or back, where finishing a repeat's last row completes that repeat, or a
     * shaping step one round, where the last round of its interval makes the increase or decrease.
     */
    fun stepPatternRow(step: TrackedStep, delta: Int) {
        viewModelScope.launch { counters.stepPatternRow(step.id, step.copy, delta) }
    }

    /** Makes [part] the part copy the project is worked on, here and on the watch and in the browser. */
    fun selectPart(project: Project, part: TrackedPart) {
        viewModelScope.launch { counters.selectPart(project.id, part.part.id, part.copy) }
    }

    fun setStatus(project: Project, status: ProjectStatus) {
        viewModelScope.launch { repository.setStatus(project.id, status) }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch { repository.delete(project.id) }
    }

    /**
     * Saves the project form: [parts] are the final parts in order with their steps, [removedParts] and [removedSteps]
     * the existing ones to delete, and [colors] the final colors, which the steps refer to.
     */
    fun editProject(
        project: Project,
        name: String,
        description: String,
        colors: List<ProjectColor>,
        parts: List<FormPart>,
        removedParts: List<Long>,
        removedSteps: List<Step>,
        expectedRevision: String,
        onSaved: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            onSaved(
                repository.edit(
                    project.id, name, description, parts, removedParts, removedSteps.map { it.id }, expectedRevision, colors,
                ),
            )
        }
    }

    /** Adds a new Created project named [name] with [project]'s description and a fresh copy of its colors, parts and steps. */
    fun duplicateProject(project: Project, name: String) {
        viewModelScope.launch { repository.duplicate(project.id, name) }
    }

    /** Makes [others] parts of [project], which is then named [name]; [onDone] gets what [com.akreutz.knitting.data.ProjectRepository.combine] returns. */
    fun combineProjects(project: Project, others: List<Long>, name: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(repository.combine(project.id, others, name)) }
    }

    fun addProject(name: String, description: String, colors: List<ProjectColor>, parts: List<NewPart>) {
        viewModelScope.launch { repository.addWithParts(name, description, parts, colors) }
    }

    private companion object {
        const val PREFS = "projects"
        const val KEY_SORT = "sort"
    }
}
