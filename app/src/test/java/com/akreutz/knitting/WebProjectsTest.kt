package com.akreutz.knitting

import androidx.room.Room
import com.akreutz.knitting.data.KnittingDatabase
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectRepository
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepProgress
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.web.WebProjects
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class WebProjectsTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), KnittingDatabase::class.java).build()
    private val dao = db.projectDao()
    private val web = WebProjects(ProjectRepository(db))

    @After
    fun close() = db.close()

    /** A project with one part and a rows step (progress 8 of 10) and a pattern step with a painted grid. */
    private data class Ids(val project: Long, val part: Long, val rows: Long, val pattern: Long)

    private suspend fun project(name: String = "Scarf"): Ids {
        val project = dao.insert(Project(name = name, description = "Wool", status = ProjectStatus.InProgress, startedAt = 1))
        val part = dao.insertPart(Part(projectId = project, name = "", count = 1))
        val rows = dao.insertStep(
            Step(projectId = project, partId = part, name = "Body", type = StepType.PlainRows, targetRows = 10, position = 0),
        )
        val pattern = dao.insertStep(
            Step(
                projectId = project, partId = part, name = "Cable", type = StepType.Pattern, patternRows = 2,
                patternColumns = 2, patternRepeats = 5, patternStitches = "0123", patternColors = "0000", position = 1,
            ),
        )
        dao.upsertCounter(StepProgress(rows, 0, 8, 0))
        return Ids(project, part, rows, pattern)
    }

    private fun JSONObject.steps(part: Int = 0): JSONArray = getJSONArray("parts").getJSONObject(part).getJSONArray("steps")

    private suspend fun current(id: Long) = JSONObject(web.get(id)!!)

    /** A save body of [project] as the browser sends it back after [change]. */
    private suspend fun body(id: Long, change: (JSONObject) -> Unit = {}): String {
        val json = current(id)
        change(json)
        return json.toString()
    }

    @Test
    fun savesEditsKeepingCounters() = runBlocking {
        val ids = project()
        val answer = web.save(
            body(ids.project) {
                it.put("name", "Long scarf")
                it.steps().getJSONObject(0).put("name", "Main").put("targetRows", 5)
            },
        )
        assertEquals(200, answer.status)
        val saved = JSONObject(answer.json)
        assertEquals("Long scarf", saved.getString("name"))
        assertEquals("Main", saved.steps().getJSONObject(0).getString("name"))
        assertEquals(5, saved.steps().getJSONObject(0).getInt("targetRows"))
        assertEquals(5, dao.getCounter(ids.rows, 0)?.progress)
        assertEquals(ids.rows, saved.steps().getJSONObject(0).getLong("id"))
    }

    @Test
    fun savingUnchangedKeepsTheRevision() = runBlocking {
        val ids = project()
        // An added color no cell uses would be dropped by rewriting the step.
        dao.updateStep(dao.getStep(ids.pattern)!!.copy(patternCustomColors = "Teal"))
        val before = current(ids.project)
        val answer = web.save(before.toString())
        assertEquals(200, answer.status)
        assertEquals(before.getString("revision"), JSONObject(answer.json).getString("revision"))
        assertEquals(before.getString("revision"), current(ids.project).getString("revision"))
    }

    @Test
    fun removesWhatIsMissing()= runBlocking {
        val ids = project()
        val second = dao.insertPart(Part(projectId = ids.project, name = "Sleeve", count = 1, position = 1))
        dao.insertStep(Step(projectId = ids.project, partId = second, name = "x", type = StepType.Special))
        val answer = web.save(
            body(ids.project) {
                val parts = it.getJSONArray("parts")
                parts.getJSONObject(0).put("name", "Body").getJSONArray("steps").remove(0)
                it.put("parts", JSONArray().put(parts.getJSONObject(0)))
            },
        )
        assertEquals(200, answer.status)
        assertEquals(1, dao.getParts(ids.project).size)
        assertEquals(listOf(ids.pattern), dao.getSteps(ids.project).map { it.id })
    }

    @Test
    fun existingStepWithoutGridKeepsItsStoredGrid() = runBlocking {
        val ids = project()
        val before = current(ids.project).getString("revision")
        val unchanged = web.save(body(ids.project) { it.steps().getJSONObject(1).remove("grid") })
        assertEquals(before, JSONObject(unchanged.json).getString("revision"))
        val answer = web.save(
            body(ids.project) { it.steps().getJSONObject(1).put("patternRows", 3).remove("grid") },
        )
        assertEquals(200, answer.status)
        val step = dao.getStep(ids.pattern)!!
        assertEquals(3, step.patternRows)
        assertEquals("000123", step.patternStitches)
    }

    private fun gridJson(rows: Int, cols: Int, stitches: String, colors: String, vararg names: String) =
        JSONObject().put("rows", rows).put("cols", cols).put("stitches", stitches).put("colors", colors)
            .put("colorNames", JSONArray(names.toList()))

    @Test
    fun paintedGridOfAnExistingStepIsSaved() = runBlocking {
        val ids = project()
        val before = current(ids.project).getString("revision")
        val answer = web.save(
            body(ids.project) {
                it.steps().getJSONObject(1).put("grid", gridJson(2, 2, "2d00", "0550", "Teal", "Navy"))
            },
        )
        assertEquals(200, answer.status)
        val step = dao.getStep(ids.pattern)!!
        assertEquals("2D00", step.patternStitches)
        // Teal is not used, so it goes and Navy becomes the first added color.
        assertEquals("0440", step.patternColors)
        assertEquals("Navy", step.patternCustomColors)
        assertTrue(before != JSONObject(answer.json).getString("revision"))
    }

    @Test
    fun invalidBodyGridIsReported() = runBlocking {
        val ids = project()
        val answer = web.save(
            body(ids.project) { it.steps().getJSONObject(1).put("grid", gridJson(2, 2, "0000", "0500", "Navy")) },
        )
        assertEquals(400, answer.status)
        val error = JSONObject(answer.json)
        assertEquals(0, error.getInt("part"))
        assertEquals(1, error.getInt("step"))
        assertEquals("0123", dao.getStep(ids.pattern)!!.patternStitches)
    }

    @Test
    fun unknownColorNameIsReported() = runBlocking {
        val ids = project()
        val answer = web.save(
            body(ids.project) { it.steps().getJSONObject(1).put("grid", gridJson(2, 2, "0000", "4000", "Glitter")) },
        )
        assertRefused(answer, ids)
    }

    /** A 400 that names the second step of the first part, with nothing stored. */
    private suspend fun assertRefused(answer: com.akreutz.knitting.web.WebAnswer, ids: Ids) {
        assertEquals(400, answer.status)
        val error = JSONObject(answer.json)
        assertEquals(0, error.getInt("part"))
        assertEquals(1, error.getInt("step"))
        val step = dao.getStep(ids.pattern)!!
        assertEquals("0123", step.patternStitches)
        assertEquals("0000", step.patternColors)
    }

    @Test
    fun wrongLayerLengthNamesTheStep() = runBlocking {
        val ids = project()
        assertRefused(web.save(body(ids.project) { it.steps().getJSONObject(1).put("grid", gridJson(2, 2, "000", "0000")) }), ids)
    }

    @Test
    fun oversizedGridNamesTheStep() = runBlocking {
        val ids = project()
        val cells = "0".repeat(51 * 2)
        assertRefused(web.save(body(ids.project) { it.steps().getJSONObject(1).put("grid", gridJson(51, 2, cells, cells)) }), ids)
    }

    @Test
    fun copiedGridIsCheckedToo() = runBlocking {
        val ids = project()
        val copied = JSONObject()
            .put("name", "Motif").put("type", "Pattern").put("patternRows", 1).put("patternColumns", 2)
            .put("patternRepeats", 1).put("grid", gridJson(1, 2, "0Z", "00"))
        assertEquals(400, web.save(body(ids.project) { it.steps().put(copied) }).status)
        assertTrue(dao.getSteps(ids.project).none { it.name == "Motif" })
    }

    @Test
    fun paintingKeepsCounters() = runBlocking {
        val ids = project()
        dao.upsertCounter(StepProgress(ids.pattern, 0, 2, 1))
        val answer = web.save(
            body(ids.project) { it.steps().getJSONObject(1).put("grid", gridJson(2, 2, "1111", "0000")) },
        )
        assertEquals(200, answer.status)
        assertEquals("1111", dao.getStep(ids.pattern)!!.patternStitches)
        val counter = dao.getCounter(ids.pattern, 0)!!
        assertEquals(2, counter.progress)
        assertEquals(1, counter.patternRow)
    }

    @Test
    fun copiedStepTakesTheGridFromTheBody() = runBlocking {
        val ids = project()
        val copied = JSONObject()
            .put("name", "Motif").put("type", "Pattern").put("patternRows", 2).put("patternColumns", 2)
            .put("patternRepeats", 1)
            .put("grid", JSONObject().put("rows", 2).put("cols", 2).put("stitches", "0110").put("colors", "0000"))
        val answer = web.save(body(ids.project) { it.steps().put(copied) })
        assertEquals(200, answer.status)
        val added = dao.getSteps(ids.project).single { it.name == "Motif" }
        assertEquals("0110", added.patternStitches)
    }

    @Test
    fun newProjectIsAdded() = runBlocking {
        val body = """{"id":null,"revision":null,"name":"New","description":"","parts":[
            {"id":null,"name":"","count":1,"steps":[{"id":null,"name":"Cast on","type":"CastOn","stitchCount":20}]}]}"""
        val answer = web.save(body)
        assertEquals(200, answer.status)
        val saved = JSONObject(answer.json)
        assertTrue(saved.getLong("id") > 0)
        assertTrue(saved.getString("revision").isNotEmpty())
        assertEquals(20, saved.steps().getJSONObject(0).getInt("stitchCount"))
    }

    @Test
    fun invalidStepIsReported() = runBlocking {
        val ids = project()
        val before = web.get(ids.project)
        val answer = web.save(body(ids.project) { it.steps().put(1, it.steps().getJSONObject(1).put("name", "Bad").put("type", "CastOn").put("stitchCount", 0)) })
        assertEquals(400, answer.status)
        assertEquals("""{"error":"invalid","part":0,"step":1}""", answer.json)
        assertEquals(before, web.get(ids.project))
    }

    @Test
    fun projectNameAndPartNamesAreRequired() = runBlocking {
        val ids = project()
        assertEquals(400 to """{"error":"invalid"}""", web.save(body(ids.project) { it.put("name", "  ") }).let { it.status to it.json })
        val twoParts = body(ids.project) {
            val parts = it.getJSONArray("parts")
            parts.put(JSONObject().put("name", "").put("count", 1).put("steps", JSONArray()))
            parts.getJSONObject(0).put("name", "Body")
        }
        assertEquals(400, web.save(twoParts).status)
    }

    @Test
    fun staleRevisionIsAConflict() = runBlocking {
        val ids = project()
        val stale = body(ids.project)
        dao.updateDetails(ids.project, "Renamed", null)
        val answer = web.save(stale)
        assertEquals(409, answer.status)
        assertEquals("""{"error":"changed"}""", answer.json)
    }

    @Test
    fun deletedProjectIsGone() = runBlocking {
        val ids = project()
        val stale = body(ids.project)
        dao.delete(ids.project)
        val answer = web.save(stale)
        assertEquals(404, answer.status)
        assertEquals("""{"error":"gone"}""", answer.json)
    }

    @Test
    fun foreignIdsAreRejected() = runBlocking {
        val ids = project()
        val other = project("Other")
        val foreignStep = body(ids.project) { it.steps().getJSONObject(0).put("id", other.rows) }
        assertEquals(400, web.save(foreignStep).status)
        val foreignPart = body(ids.project) { it.getJSONArray("parts").getJSONObject(0).put("id", other.part) }
        assertEquals(400, web.save(foreignPart).status)
        assertNotNull(dao.getStep(other.rows))
    }
}
