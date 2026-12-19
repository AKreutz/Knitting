package com.akreutz.knitting.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY id DESC")
    fun observeAll(): Flow<List<Project>>

    @Query("SELECT * FROM parts ORDER BY position, id")
    fun observeAllParts(): Flow<List<Part>>

    @Query("SELECT * FROM steps ORDER BY position, id")
    fun observeAllSteps(): Flow<List<Step>>

    @Query("SELECT * FROM step_counters")
    fun observeAllCounters(): Flow<List<StepProgress>>

    @Query("SELECT * FROM project_colors ORDER BY position, id")
    fun observeAllColors(): Flow<List<ProjectColor>>

    @Query("SELECT * FROM project_colors ORDER BY position, id")
    suspend fun getAllColors(): List<ProjectColor>

    @Query("SELECT * FROM project_colors WHERE projectId = :projectId ORDER BY position, id")
    suspend fun getColors(projectId: Long): List<ProjectColor>

    @Insert
    suspend fun insertColor(color: ProjectColor): Long

    @Query("UPDATE project_colors SET name = :name, role = :role, position = :position WHERE id = :id")
    suspend fun updateColor(id: Long, name: String, role: String?, position: Int)

    @Query("DELETE FROM project_colors WHERE id = :id")
    suspend fun deleteColor(id: Long)

    @Query("SELECT * FROM projects ORDER BY id DESC")
    suspend fun getAll(): List<Project>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getProject(id: Long): Project?

    @Query("SELECT * FROM parts ORDER BY position, id")
    suspend fun getAllParts(): List<Part>

    @Query("SELECT * FROM parts WHERE projectId = :projectId ORDER BY position, id")
    suspend fun getParts(projectId: Long): List<Part>

    @Query("SELECT * FROM steps ORDER BY position, id")
    suspend fun getAllSteps(): List<Step>

    @Query("SELECT * FROM steps WHERE id = :id")
    suspend fun getStep(id: Long): Step?

    @Query("SELECT * FROM steps WHERE projectId = :projectId ORDER BY position, id")
    suspend fun getSteps(projectId: Long): List<Step>

    @Query("SELECT * FROM step_counters")
    suspend fun getAllCounters(): List<StepProgress>

    @Query("SELECT * FROM step_counters WHERE stepId = :stepId AND copy = :copy")
    suspend fun getCounter(stepId: Long, copy: Int): StepProgress?

    @Query("SELECT * FROM step_counters WHERE stepId = :stepId")
    suspend fun getCounters(stepId: Long): List<StepProgress>

    @Insert
    suspend fun insert(project: Project): Long

    @Insert
    suspend fun insertPart(part: Part): Long

    @Query("UPDATE parts SET name = :name, count = :count, position = :position WHERE id = :id")
    suspend fun updatePart(id: Long, name: String, count: Int, position: Int)

    @Query("UPDATE parts SET projectId = :projectId, name = :name, position = :position WHERE id = :id")
    suspend fun movePart(id: Long, projectId: Long, name: String, position: Int)

    @Query("UPDATE steps SET projectId = :to WHERE projectId = :from")
    suspend fun moveSteps(from: Long, to: Long)

    @Query("DELETE FROM parts WHERE id = :id")
    suspend fun deletePart(id: Long)

    @Insert
    suspend fun insertStep(step: Step): Long

    @Update
    suspend fun updateStep(step: Step)

    @Query("DELETE FROM steps WHERE id = :id")
    suspend fun deleteStep(id: Long)

    @Query("UPDATE steps SET partId = :partId, position = :position WHERE id = :id")
    suspend fun updateStepPlace(id: Long, partId: Long, position: Int)

    @Upsert
    suspend fun upsertCounter(counter: StepProgress)

    /** Removes the counters of the copies of the part [partId] from [copy] on, e.g. after it is knitted fewer times. */
    @Query("DELETE FROM step_counters WHERE copy >= :copy AND stepId IN (SELECT id FROM steps WHERE partId = :partId)")
    suspend fun deleteCountersFrom(partId: Long, copy: Int)

    @Query("DELETE FROM step_counters WHERE stepId IN (SELECT id FROM steps WHERE projectId = :projectId)")
    suspend fun deleteCounters(projectId: Long)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE projects SET name = :name, description = :description WHERE id = :id")
    suspend fun updateDetails(id: Long, name: String, description: String?)

    @Query(
        "UPDATE projects SET status = :status, startedAt = :startedAt, completedAt = :completedAt WHERE id = :id",
    )
    suspend fun updateStatus(id: Long, status: ProjectStatus, startedAt: Long?, completedAt: Long?)

    @Query("UPDATE projects SET activePartId = :partId, activeCopy = :copy WHERE id = :id")
    suspend fun updateActivePart(id: Long, partId: Long?, copy: Int)
}
