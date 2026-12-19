package com.akreutz.knitting.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.io.Serializable
import java.util.Locale

/** The most colors a project can have: what a grid cell's one digit of base 36 can tell apart, next to no color. */
const val MAX_PROJECT_COLORS = PaintedGrid.MAX_COLORS

/**
 * A yarn color of a project. The project's steps and grids refer to it by [id]. A color added in a form has a negative id
 * until the form is saved.
 */
@Entity(
    tableName = "project_colors",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class ProjectColor(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long = 0,
    /** The yarn's shade, e.g. "Navy", which tells the project's colors apart. */
    val name: String,
    /** What the instructions call the color, e.g. "Background"; only shown while the project and its steps are made. */
    val role: String? = null,
    @ColumnInfo(defaultValue = "0")
    val position: Int = 0,
) : Serializable {
    /** The color where a project and its steps are made, e.g. "Background · Navy". */
    val label: String get() = listOfNotNull(role, name).joinToString(" · ")
}

/** What tells color names apart: two that differ only in case or spaces are the same. */
fun colorNameKey(name: String): String = name.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

/** Whether the color has the [role], compared like names. */
fun ProjectColor.hasRole(role: String): Boolean = this.role?.let(::colorNameKey) == colorNameKey(role)

/** The color ids a step stores, e.g. "3,7"; none for null. */
fun parseColorIds(text: String?): List<Long> = text.orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }

/** [ids] as [parseColorIds] reads them; null when there are none. */
fun storeColorIds(ids: List<Long>): String? = ids.joinToString(",").ifEmpty { null }

/** Colors a project took over: its [colors] from then on, and for each id of the other project's colors the one to use. */
data class AdoptedColors(val colors: List<ProjectColor>, val ids: Map<Long, Long>)

/**
 * These colors of a project with [others], colors of another one, added unless there is one of the same name. Added ones
 * get negative ids, and keep their role unless the project has it already. Null when that would make more than [MAX_PROJECT_COLORS].
 */
fun List<ProjectColor>.adopting(others: List<ProjectColor>): AdoptedColors? {
    val colors = toMutableList()
    val ids = others.associate { other ->
        val key = colorNameKey(other.name)
        val color = colors.firstOrNull { colorNameKey(it.name) == key }
            ?: ProjectColor(
                id = colors.newColorId(),
                name = other.name,
                role = other.role?.takeUnless { role -> colors.any { it.hasRole(role) } },
            ).also { colors += it }
        other.id to color.id
    }
    return if (colors.size > size && colors.size > MAX_PROJECT_COLORS) null else AdoptedColors(colors, ids)
}

/** An id for a color added in a form, below those of the others added there. */
fun List<ProjectColor>.newColorId(): Long = minOf(0, minOfOrNull { it.id } ?: 0) - 1

/** The colors the step uses: the ones picked for it and those of its grid's cells. */
fun NewStep.usedColorIds(): Set<Long> =
    (parseColorIds(colorIds) + colorGrid()?.withoutUnusedColors()?.colorIds.orEmpty()).toSet()

/** The step with each color replaced by what [change] gives for its id; a color it gives null for is taken off the step and its grid. */
fun NewStep.mapColors(change: (Long) -> Long?): NewStep {
    val all = parseColorIds(colorIds) + parseColorIds(patternColorIds)
    if (all.all { change(it) == it }) return this
    val grid = colorGrid()?.mapColors(change)
    return copy(
        colorIds = storeColorIds(parseColorIds(colorIds).mapNotNull(change).distinct()),
        patternColors = grid?.storedColors,
        patternColorIds = grid?.storedColorIds,
    )
}

/** The step's grid with only its colors, or null when it has none. */
private fun NewStep.colorGrid(): PaintedGrid? {
    val rows = patternRows ?: return null
    val columns = patternColumns ?: return null
    if (patternColors == null) return null
    return PaintedGrid.of(rows, columns, null, patternColors, patternColorIds)
}
