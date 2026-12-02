package com.akreutz.knitting.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.io.Serializable

/**
 * A piece of a project with its own steps, like a sock, a sleeve or the assembly at the end. A part knitted several times
 * (two socks) is defined once with a [count]; each copy has its own counters. A project made in one piece has a single
 * part with no name.
 */
@Entity(
    tableName = "parts",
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
data class Part(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    /** Empty for the part of a project made in one piece. */
    val name: String = "",
    /** How many times the part is knitted, at least 1. */
    @ColumnInfo(defaultValue = "1")
    val count: Int = 1,
    /** Where this part sits in its project; parts are shown in ascending order. */
    @ColumnInfo(defaultValue = "0")
    val position: Int = 0,
) : Serializable

/** The most copies of a part the project form offers. */
const val MAX_PART_COUNT = 9

/**
 * The counters of one copy of a step: the copy is the 0-based number of the part's copy, e.g. 1 for the second sock.
 * A step copy without a row has not been counted yet, as if both counters were 0.
 */
@Entity(
    tableName = "step_counters",
    primaryKeys = ["stepId", "copy"],
    foreignKeys = [
        ForeignKey(
            entity = Step::class,
            parentColumns = ["id"],
            childColumns = ["stepId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class StepProgress(
    val stepId: Long,
    val copy: Int,
    /** See [TrackedStep.progress]. */
    val progress: Int,
    /** See [TrackedStep.patternRow]. */
    val patternRow: Int,
)
