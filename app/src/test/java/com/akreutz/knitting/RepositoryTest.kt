package com.akreutz.knitting

import androidx.room.Room
import com.akreutz.knitting.data.CounterRepository
import com.akreutz.knitting.data.FormStep
import com.akreutz.knitting.data.KnittingDatabase
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.PatternType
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
        projectId = projectId, name = "Cable", type = StepType.Pattern, patternType = PatternType.Cables,
        patternRows = 2, patternColumns = 2, patternRepeats = 5, patternCells = "0123",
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
        assertEquals("0123", clamped.patternCells)
        val painted = clamped.toNewStep().copy(patternRows = 1, patternColumns = 3, patternCells = "010")
        projects.edit(projectId, "S", "", listOf(FormStep.Existing(clamped, painted)))
        val step = dao.getStep(id)!!
        assertEquals(Triple(1, 3, "010"), Triple(step.patternRows, step.patternColumns, step.patternCells))
    }

    @Test
    fun editingTheGridKeepsTheRowUnlessItIsCropped() = runBlocking {
        val projectId = project()
        val id = dao.insertStep(pattern(projectId, progress = 1, patternRow = 1))
        val shown = dao.getStep(id)!!
        val repainted = shown.toNewStep().copy(patternCells = "3210")
        projects.edit(projectId, "S", "", listOf(FormStep.Existing(shown, repainted)))
        assertEquals("3210" to 1, dao.getStep(id)!!.let { it.patternCells to it.patternRow })
        val cropped = repainted.copy(patternRows = 1, patternCells = "10")
        projects.edit(projectId, "S", "", listOf(FormStep.Existing(shown, cropped)))
        assertEquals("10" to 0, dao.getStep(id)!!.let { it.patternCells to it.patternRow })
    }

    @Test
    fun addedStepsKeepTheirGrid() = runBlocking {
        projects.add("Hat", "", listOf(pattern(0).toNewStep()))
        assertEquals("0123", dao.getAllSteps().single().patternCells)
    }

    @Test
    fun gridsResizeFromTheBottomRight() {
        val grid = PaintedGrid(PatternType.Cables, 2, 2, "0123")
        assertEquals("0123", grid.cellsFor(PatternType.Cables, 2, 2))
        assertEquals("000123", grid.cellsFor(PatternType.Cables, 3, 2))
        assertEquals("001023", grid.cellsFor(PatternType.Cables, 2, 3))
        assertEquals("3", grid.cellsFor(PatternType.Cables, 1, 1))
        assertNull(grid.cellsFor(PatternType.Colorwork, 2, 2))
        assertEquals(3, grid.paintedCount)
    }

    @Test
    fun aStepHasAPaintedGridOnlyWithPaintedCells() {
        val step = pattern(1).toNewStep()
        assertEquals(PaintedGrid(PatternType.Cables, 2, 2, "0123"), step.paintedGrid())
        assertNull(step.copy(patternCells = "0000").paintedGrid())
        assertNull(step.copy(patternCells = null).paintedGrid())
        assertNull(step.copy(patternCells = "012").paintedGrid())
        assertNull(step.copy(type = StepType.Special).paintedGrid())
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
        assertEquals("0123", step.patternCells)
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
