package com.akreutz.knitting

import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectTracking
import com.akreutz.knitting.data.TrackedPart
import com.akreutz.knitting.data.TrackedStep

/** Each of [projects] made in one piece: a single part without a name that holds its [steps], all of the first copy. */
fun tracking(projects: List<Project>, steps: List<TrackedStep>, colors: List<ProjectColor> = emptyList()): List<ProjectTracking> =
    projects.map { project ->
        val part = Part(id = project.id, projectId = project.id)
        ProjectTracking(project, listOf(TrackedPart(part, 0, steps.filter { it.step.projectId == project.id })), colors)
    }
