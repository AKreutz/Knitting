package com.akreutz.knitting

import androidx.room.Room
import com.akreutz.knitting.data.CounterRepository
import com.akreutz.knitting.data.FormStep
import com.akreutz.knitting.data.KnittingDatabase
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectRepository
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.paintedGrid
import com.akreutz.knitting.data.toNewStep
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RepositoryTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), KnittingDatabase::class.java).build()
    private val dao = db.projectDao()
    private val projects = ProjectRepository(db)
    private val counters = CounterRepository(db)

    @After
    fun close() = db.close()

    private suspend fun project(status: ProjectStatus = ProjectStatus.InProgress) =
        dao.insert(Project(name = "Scarf", description = "Wool", status = status, startedAt = 1000))

    private fun rows(projectId: Long, target: Int = 100, progress: Int = 0, position: Int = 0) = Step(
        projectId = projectId, name = "Body", type = StepType.PlainRows, targetRows = target, progress = progress,
        position = position,
    )

    private fun pattern(projectId: Long, progress: Int = 0, patternRow: Int = 0) = Step(
        projectId = projectId, name = "Cable", type = StepType.Pattern,
        patternRows = 2, patternColumns = 2, patternRepeats = 5, patternStitches = "0123", patternColors = "3001",
        progress = progress, patternRow = patternRow,
    )

    @Test
    fun tapsThatArriveTogetherAllCount() = runBlocking {
        val id = dao.insertStep(rows(project()))
        withContext(Dispatchers.Default) {
            repeat(20) {
                launch { counters.stepCurrent(1) }
                launch { counters.stepStep(id, 1) }
                launch { counters.stepCount(id, 1) }
            }
        }
        assertEquals(60, dao.getStep(id)?.progress)
    }

    @Test
    fun rowTapsThatArriveTogetherAllCount() = runBlocking {
        val id = dao.insertStep(pattern(project()))
        withContext(Dispatchers.Default) { repeat(7) { launch { counters.stepPatternRow(id, 1) } } }
        val step = dao.getStep(id)!!
        assertEquals(3 to 1, step.progress to step.patternRow)
    }

    @Test
    fun countTapMovesTheRepeatsOfAPattern() = runBlocking {
        val id = dao.insertStep(pattern(project(), progress = 1, patternRow = 1))
        counters.stepCount(id, 1)
        val step = dao.getStep(id)!!
        assertEquals(2 to 0, step.progress to step.patternRow)
    }

    @Test
    fun countTapAtTheEndLeavesTheRowsAlone() = runBlocking {
        val id = dao.insertStep(pattern(project(), progress = 0, patternRow = 1))
        counters.stepCount(id, -1)
        assertEquals(1, dao.getStep(id)?.patternRow)
    }

    @Test
    fun aDoubleTapOnMarkDoneStaysDone() = runBlocking {
        val id = dao.insertStep(Step(projectId = project(), name = "Wash", type = StepType.Special))
        repeat(2) { counters.stepCount(id, 1) }
        assertEquals(1, dao.getStep(id)?.progress)
    }

    @Test
    fun remotesOnlyStepTheActiveProject() = runBlocking {
        val id = dao.insertStep(rows(project(ProjectStatus.Created)))
        counters.stepStep(id, 1)
        counters.stepCurrent(1)
        assertEquals(0, dao.getStep(id)?.progress)
    }

    @Test
    fun addTrimsAndKeepsTheStepOrder() = runBlocking {
        val steps = listOf("A ", "B").map { NewStep(it, StepType.PlainRows, targetRows = 3) }
        projects.add(" Hat ", "  ", steps)
        projects.add("  ", "", steps)
        val project = dao.getAll().single()
        assertEquals("Hat", project.name)
        assertNull(project.description)
        assertEquals(listOf("A" to 0, "B" to 1), dao.getSteps(project.id).map { it.name to it.position })
    }

    @Test
    fun editKeepsTapsMadeWhileTheFormWasOpen() = runBlocking {
        val projectId = project()
        val id = dao.insertStep(rows(projectId))
        val shown = dao.getStep(id)!!
        counters.stepCurrent(1)
        projects.edit(projectId, "Scarf", "", listOf(FormStep.Existing(shown, shown.toNewStep().copy(name = "Long body"))))
        val step = dao.getStep(id)!!
        assertEquals("Long body" to 1, step.name to step.progress)
    }

    @Test
    fun editReordersAddsAndRemoves() = runBlocking {
        val projectId = project()
        val (a, b, c) = List(3) { dao.getStep(dao.insertStep(rows(projectId, position = it)))!! }
        val added = NewStep("New", StepType.PlainRows, targetRows = 1)
        projects.edit(
            projectId, " Shawl ", " ",
            listOf(FormStep.Existing(c), FormStep.Added(added), FormStep.Existing(a, a.toNewStep().copy(name = "Edited"))),
            removedStepIds = listOf(b.id),
        )
        assertEquals("Shawl", dao.getProject(projectId)?.name)
        assertNull(dao.getProject(projectId)?.description)
        val steps = dao.getSteps(projectId)
        assertEquals(listOf("Body", "New", "Edited"), steps.map { it.name })
        assertEquals(listOf(0, 1, 2), steps.map { it.position })
    }

    @Test
    fun editClampsCountersAndSavesTheGrid() = runBlocking {
        val projectId = project()
        val id = dao.insertStep(pattern(projectId, progress = 4, patternRow = 1))
        val shown = dao.getStep(id)!!
        projects.edit(projectId, "S", "", listOf(FormStep.Existing(shown, shown.toNewStep().copy(patternRepeats = 3))))
        val clamped = dao.getStep(id)!!
        assertEquals(3 to 0, clamped.progress to clamped.patternRow)
        assertEquals("0123", clamped.patternStitches)
        val painted = clamped.toNewStep().copy(patternRows = 1, patternColumns = 3, patternStitches = "010")
        projects.edit(projectId, "S", "", listOf(FormStep.Existing(clamped, painted)))
        val step = dao.getStep(id)!!
        assertEquals(Triple(1, 3, "010"), Triple(step.patternRows, step.patternColumns, step.patternStitches))
    }

    @Test
    fun editingTheGridKeepsTheRowUnlessItIsCropped() = runBlocking {
        val projectId = project()
        val id = dao.insertStep(pattern(projectId, progress = 1, patternRow = 1))
        val shown = dao.getStep(id)!!
        val repainted = shown.toNewStep().copy(patternStitches = "3210")
        projects.edit(projectId, "S", "", listOf(FormStep.Existing(shown, repainted)))
        assertEquals("3210" to 1, dao.getStep(id)!!.let { it.patternStitches to it.patternRow })
        val cropped = repainted.copy(patternRows = 1, patternStitches = "10")
        projects.edit(projectId, "S", "", listOf(FormStep.Existing(shown, cropped)))
        assertEquals("10" to 0, dao.getStep(id)!!.let { it.patternStitches to it.patternRow })
    }

    @Test
    fun addedStepsKeepTheirGrid() = runBlocking {
        projects.add("Hat", "", listOf(pattern(0).toNewStep()))
        assertEquals("0123" to "3001", dao.getAllSteps().single().let { it.patternStitches to it.patternColors })
    }

    @Test
    fun gridsResizeFromTheBottomRight() {
        val grid = PaintedGrid(2, 2, "0123", "3001")
        assertEquals(grid, grid.resizedTo(2, 2))
        assertEquals(PaintedGrid(3, 2, "000123", "003001"), grid.resizedTo(3, 2))
        assertEquals(PaintedGrid(2, 3, "001023", "030001"), grid.resizedTo(2, 3))
        assertEquals(PaintedGrid(1, 1, "3", "1"), grid.resizedTo(1, 1))
        assertEquals(4, grid.paintedCount)
        assertEquals(1, grid.copy(stitches = "0000", colors = "0200").paintedCount)
    }

    @Test
    fun aStepHasAPaintedGridOnlyWithPaintedCells() {
        val step = pattern(1).toNewStep()
        assertEquals(PaintedGrid(2, 2, "0123", "3001"), step.paintedGrid())
        assertEquals(PaintedGrid(2, 2, "0123", "0000"), step.copy(patternColors = null).paintedGrid())
        assertEquals(PaintedGrid(2, 2, "0000", "3001"), step.copy(patternStitches = null).paintedGrid())
        assertNull(step.copy(patternStitches = null, patternColors = null).paintedGrid())
        assertNull(step.copy(patternStitches = "0000", patternColors = "0000").paintedGrid())
        assertNull(step.copy(patternStitches = "012", patternColors = null).paintedGrid())
        assertNull(step.copy(type = StepType.Special).paintedGrid())
    }

    @Test
    fun addedColorsAreKeptWithTheGrid() = runBlocking {
        val grid = PaintedGrid(1, 4, "0000", "0451", listOf("Navy", "Hellgrün"))
        val step = pattern(0).toNewStep().copy(
            patternRows = 1, patternColumns = 4, patternStitches = grid.storedStitches,
            patternColors = grid.storedColors, patternCustomColors = grid.storedCustomColors,
        )
        assertEquals(grid, step.paintedGrid())
        projects.add("Hat", "", listOf(step))
        assertEquals(grid, dao.getAllSteps().single().toNewStep().paintedGrid())
        assertEquals(grid.customColors, grid.resizedTo(1, 2).customColors)
    }

    @Test
    fun unusedAddedColorsGoAway() {
        val grid = PaintedGrid(1, 4, "0000", "0631", listOf("Navy", "Teal", "Olive"))
        assertEquals(PaintedGrid(1, 4, "0000", "0431", listOf("Olive")), grid.withoutUnusedColors())
        assertNull(PaintedGrid(1, 1, "0", "0", listOf("Navy")).withoutUnusedColors().storedCustomColors)
        val full = PaintedGrid(1, 2, "00", "0Z", List(PaintedGrid.MAX_CUSTOM_COLORS) { "c$it" })
        assertEquals(PaintedGrid(1, 2, "00", "04", listOf("c31")), full.withoutUnusedColors())
    }

    @Test
    fun unpaintedLayersAreNotStored() {
        assertEquals("0123" to null, PaintedGrid.of(2, 2, "0123", "0000").let { it.storedStitches to it.storedColors })
        assertEquals(null to "3001", PaintedGrid.of(2, 2, null, "3001").let { it.storedStitches to it.storedColors })
    }

    @Test
    fun formStepsSurviveSerialization() {
        val step = pattern(1)
        val steps = listOf(FormStep.Existing(step, step.toNewStep()), FormStep.Added(step.toNewStep()))
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(ArrayList(steps)) }.toByteArray()
        assertEquals(steps, ObjectInputStream(bytes.inputStream()).readObject())
    }

    @Test
    fun aFailedEditChangesNothing() = runBlocking {
        val projectId = project()
        val id = dao.insertStep(rows(projectId))
        // Fails at its very last statement, the insert.
        db.openHelper.writableDatabase.execSQL(
            "CREATE TEMP TRIGGER fail BEFORE INSERT ON steps BEGIN SELECT RAISE(ABORT, 'no'); END",
        )
        assertThrows(Exception::class.java) {
            runBlocking {
                projects.edit(
                    projectId, "Other", "", listOf(FormStep.Added(NewStep("New", StepType.Special))), listOf(id),
                )
            }
        }
        assertEquals("Scarf", dao.getProject(projectId)?.name)
        assertNotNull(dao.getStep(id))
    }

    @Test
    fun duplicateStartsTheCountersOverAndKeepsTheGrid() = runBlocking {
        val projectId = project()
        dao.insertStep(pattern(projectId, progress = 2, patternRow = 1))
        projects.duplicate(projectId, "Copy")
        val copy = dao.getAll().first { it.name == "Copy" }
        assertEquals(ProjectStatus.Created to "Wool", copy.status to copy.description)
        val step = dao.getSteps(copy.id).single()
        assertEquals(0 to 0, step.progress to step.patternRow)
        assertEquals("0123" to "3001", step.patternStitches to step.patternColors)
    }

    @Test
    fun stepsCopiedFromAnotherProjectStartOverAndKeepTheGrid() = runBlocking {
        val sourceId = project()
        val sourceStepId = dao.insertStep(pattern(sourceId, progress = 2, patternRow = 1))
        val targetId = project(ProjectStatus.Created)
        dao.insertStep(rows(targetId))
        val target = dao.getSteps(targetId).single()
        val copied = dao.getStep(sourceStepId)!!.toNewStep()
        projects.edit(targetId, "Hat", "", listOf(FormStep.Existing(target), FormStep.Added(copied)))
        val step = dao.getSteps(targetId).last()
        assertEquals(1 to "Cable", step.position to step.name)
        assertEquals(0 to 0, step.progress to step.patternRow)
        assertEquals("0123" to "3001", step.patternStitches to step.patternColors)
        val source = dao.getStep(sourceStepId)!!
        assertEquals(Triple(sourceId, 2, 1), Triple(source.projectId, source.progress, source.patternRow))
    }

    @Test
    fun statusChangesStampAndClearTheDates() = runBlocking {
        val projectId = project()
        val id = dao.insertStep(rows(projectId, progress = 5))
        projects.setStatus(projectId, ProjectStatus.Finished)
        val finished = dao.getProject(projectId)!!
        assertEquals(1000L, finished.startedAt)
        assertNotNull(finished.completedAt)
        assertEquals(5, dao.getStep(id)?.progress)
        projects.setStatus(projectId, ProjectStatus.InProgress)
        assertNull(dao.getProject(projectId)?.completedAt)
        projects.setStatus(projectId, ProjectStatus.Created)
        assertNull(dao.getProject(projectId)?.startedAt)
        assertEquals(0, dao.getStep(id)?.progress)
    }

    @Test
    fun deletingAProjectDeletesItsSteps() = runBlocking {
        val projectId = project()
        val id = dao.insertStep(rows(projectId))
        projects.delete(projectId)
        assertNull(dao.getStep(id))
    }
}
