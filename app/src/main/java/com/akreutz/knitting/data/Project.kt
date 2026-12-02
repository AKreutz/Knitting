package com.akreutz.knitting.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String?,
    val status: ProjectStatus = ProjectStatus.Created,
    /** Epoch millis of when the project was started; null while it is still Created. */
    val startedAt: Long? = null,
    /** Epoch millis of when the project was finished; null unless its status is Finished. */
    val completedAt: Long? = null,
    /**
     * The part the user picked to work on, with [activeCopy] the copy of it; null when none was picked, and then the
     * first part copy that is not done is worked on (see [ProjectTracking.active]).
     */
    val activePartId: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val activeCopy: Int = 0,
)
