package com.akreutz.knitting.data

import java.security.MessageDigest

/** A project with its parts, steps and colors, as read together. */
data class ProjectContents(
    val project: Project,
    val parts: List<Part>,
    val steps: List<Step>,
    val colors: List<ProjectColor> = emptyList(),
) {
    /** See [projectRevision]. */
    val revision: String get() = projectRevision(project, parts, steps, colors)
}

/** The project with its parts, steps and colors, or null if it is gone. */
suspend fun ProjectRepository.contents(projectId: Long): ProjectContents? = read(projectId)

/**
 * A lowercase SHA-256 hex hash of what the project form edits: the name and description, the colors, the parts and
 * the steps with all their fields. Counters, status, dates and the active part are not part of it, so counting does not change it.
 * The order of [parts], [steps] and [colors] as given does not matter; they are sorted by position and id.
 */
fun projectRevision(project: Project, parts: List<Part>, steps: List<Step>, colors: List<ProjectColor>): String {
    val text = buildString {
        fun field(value: Any?) {
            val s = value?.toString()
            // Length-prefixed, so no value can run into the next one; null differs from the empty string.
            if (s == null) append("-;") else append(s.length).append(':').append(s).append(';')
        }
        field(project.name)
        field(project.description)
        for (color in colors.sortedWith(compareBy({ it.position }, { it.id }))) {
            append("C;")
            field(color.id); field(color.name); field(color.role); field(color.position)
        }
        for (part in parts.sortedWith(compareBy({ it.position }, { it.id }))) {
            append("P;")
            field(part.id); field(part.name); field(part.count); field(part.position)
        }
        for (step in steps.sortedWith(compareBy({ it.position }, { it.id }))) {
            append("S;")
            field(step.id); field(step.projectId); field(step.partId); field(step.name); field(step.type)
            field(step.colorIds); field(step.targetRows); field(step.stitchCount); field(step.method)
            field(step.needleSize); field(step.shapingCount); field(step.pattern); field(step.shapingInterval)
            field(step.shapingGaps); field(step.stitchesAfter)
            field(step.patternRows); field(step.patternColumns); field(step.patternRepeats)
            field(step.patternStitches); field(step.patternColors); field(step.patternColorIds)
            field(step.patternGuides)
            field(step.rowPattern); field(step.description); field(step.trackInCm); field(step.targetMm)
            field(step.position)
        }
    }
    return MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}
