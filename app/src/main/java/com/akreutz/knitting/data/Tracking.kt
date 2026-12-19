package com.akreutz.knitting.data

/** One copy of a part, e.g. the second sock, with its steps and their counters for that copy. */
data class TrackedPart(val part: Part, val copy: Int, val steps: List<TrackedStep>) {
    /** "Sock 2" for a part knitted more than once, else the part's name; empty for the part of a one-piece project. */
    val label: String get() = if (part.count > 1) "${part.name} ${copy + 1}".trim() else part.name

    /** Whether every counted step of this copy has reached its target. */
    fun isDone(): Boolean = steps.all { it.step.progressTarget() == null || it.isDone() }

    fun isPart(partId: Long, copy: Int) = part.id == partId && this.copy == copy
}

/** A project with every copy of every part, in order, and the part copy that is worked on now. */
data class ProjectTracking(
    val project: Project,
    val parts: List<TrackedPart>,
    /** The project's colors in order, which its steps refer to. */
    val colors: List<ProjectColor> = emptyList(),
) {
    /**
     * The part copy the user picked, or else the first one that is not done, or the last one once all are; null only
     * for a project without parts.
     */
    val active: TrackedPart? =
        parts.firstOrNull { project.activePartId != null && it.isPart(project.activePartId, project.activeCopy) }
            ?: parts.firstOrNull { !it.isDone() }
            ?: parts.lastOrNull()

    /** All tracked steps of all part copies. */
    val steps: List<TrackedStep> get() = parts.flatMap { it.steps }

    /** Whether the project is made of more than one part copy, so the copies need to be told apart. */
    val hasSeveralParts: Boolean get() = parts.size > 1

    /** The label of [active] when there is something to tell, else null. */
    val activeLabel: String? get() = active?.label?.takeIf { it.isNotBlank() }
}

/**
 * Builds the tracking of every project in [projects] from all [parts], [steps], [counters] and [colors]; they are put in
 * their order, whatever order they come in.
 */
fun trackProjects(
    projects: List<Project>,
    parts: List<Part>,
    steps: List<Step>,
    counters: List<StepProgress>,
    colors: List<ProjectColor> = emptyList(),
): List<ProjectTracking> {
    val partsByProject = parts.groupBy { it.projectId }
    val stepsByPart = steps.groupBy { it.partId }
    val countersByKey = counters.associateBy { it.stepId to it.copy }
    val colorsByProject = colors.groupBy { it.projectId }
    return projects.map { project ->
        val tracked = partsByProject[project.id].orEmpty()
            .sortedWith(compareBy({ it.position }, { it.id }))
            .flatMap { part ->
                val partSteps = stepsByPart[part.id].orEmpty().sortedWith(compareBy({ it.position }, { it.id }))
                List(part.count.coerceAtLeast(1)) { copy ->
                    TrackedPart(part, copy, partSteps.map { trackedStep(it, copy, countersByKey[it.id to copy]) })
                }
            }
        ProjectTracking(
            project,
            tracked,
            colorsByProject[project.id].orEmpty().sortedWith(compareBy({ it.position }, { it.id })),
        )
    }
}
