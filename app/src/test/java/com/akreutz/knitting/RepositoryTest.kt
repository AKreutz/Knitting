package com.akreutz.knitting

import androidx.room.Room
import com.akreutz.knitting.data.CounterRepository
import com.akreutz.knitting.data.FormPart
import com.akreutz.knitting.data.FormStep
import com.akreutz.knitting.data.KnittingDatabase
import com.akreutz.knitting.data.NewPart
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.MAX_PROJECT_COLORS
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectRepository
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepProgress
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.Tap
import com.akreutz.knitting.data.contents
import com.akreutz.knitting.data.projectRevision
import com.akreutz.knitting.data.paintedGrid
import com.akreutz.knitting.data.storeColorIds
import com.akreutz.knitting.data.toNewStep
import com.akreutz.knitting.data.usedColorIds
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    /** A project with one part without a name, knitted [count] times. */
    private suspend fun project(status: ProjectStatus = ProjectStatus.InProgress, count: Int = 1): Long {
        val id = dao.insert(Project(name = "Scarf", description = "Wool", status = status, startedAt = 1000))
        dao.insertPart(Part(projectId = id, count = count))
        return id
    }

    private suspend fun partOf(projectId: Long) = dao.getParts(projectId).first().id

    private suspend fun rows(projectId: Long, target: Int = 100, position: Int = 0) = Step(
        projectId = projectId, partId = partOf(projectId), name = "Body", type = StepType.PlainRows, targetRows = target,
        position = position,
    )

    private suspend fun pattern(projectId: Long) = Step(
        projectId = projectId, partId = partOf(projectId), name = "Cable", type = StepType.Pattern,
        patternRows = 2, patternColumns = 2, patternRepeats = 5, patternStitches = "0123", patternColors = "3001",
    )

    /** A pattern step for a form, which belongs to no project yet. */
    private fun patternStep() = NewStep(
        name = "Cable", type = StepType.Pattern,
        patternRows = 2, patternColumns = 2, patternRepeats = 5, patternStitches = "0123", patternColors = "3001",
    )

    /** Inserts [step] with its first copy counted to [progress] and [patternRow]. */
    private suspend fun insert(step: Step, progress: Int = 0, patternRow: Int = 0): Long {
        val id = dao.insertStep(step)
        if (progress != 0 || patternRow != 0) dao.upsertCounter(StepProgress(id, 0, progress, patternRow))
        return id
    }

    /** The counters of copy [copy] of the step [id], as progress to row. */
    private suspend fun counter(id: Long, copy: Int = 0) =
        dao.getCounter(id, copy)?.let { it.progress to it.patternRow } ?: (0 to 0)

    /** The single part of [projectId] in the form, with [steps]. */
    private suspend fun formPart(projectId: Long, steps: List<FormStep>) =
        dao.getParts(projectId).single().let { FormPart(it.id, it.name, it.count, steps) }

    @Test
    fun tapsThatArriveTogetherAllCount() = runBlocking {
        val id = insert(rows(project()))
        withContext(Dispatchers.Default) {
            repeat(20) {
                launch { counters.stepCurrent(1) }
                launch { counters.stepStep(id, 1) }
                launch { counters.stepCount(id, 0, 1) }
            }
        }
        assertEquals(60, counter(id).first)
    }

    @Test
    fun rowTapsThatArriveTogetherAllCount() = runBlocking {
        val id = insert(pattern(project()))
        withContext(Dispatchers.Default) { repeat(7) { launch { counters.stepPatternRow(id, 0, 1) } } }
        assertEquals(3 to 1, counter(id))
    }

    @Test
    fun theCopiesOfAPartCountApart() = runBlocking {
        val id = insert(rows(project(count = 2)))
        withContext(Dispatchers.Default) {
            repeat(10) {
                launch { counters.stepCount(id, 0, 1) }
                launch { counters.stepCount(id, 1, 1) }
                launch { counters.stepCount(id, 1, 1) }
            }
        }
        assertEquals(10 to 20, counter(id, 0).first to counter(id, 1).first)
    }

    @Test
    fun countTapMovesTheRepeatsOfAPattern() = runBlocking {
        val id = insert(pattern(project()), progress = 1, patternRow = 1)
        counters.stepCount(id, 0, 1)
        assertEquals(2 to 0, counter(id))
    }

    @Test
    fun countTapAtTheEndLeavesTheRowsAlone() = runBlocking {
        val id = insert(pattern(project()), patternRow = 1)
        counters.stepCount(id, 0, -1)
        assertEquals(1, counter(id).second)
    }

    @Test
    fun aDoubleTapOnMarkDoneStaysDone() = runBlocking {
        val projectId = project()
        val id = insert(Step(projectId = projectId, partId = partOf(projectId), name = "Wash", type = StepType.Special))
        repeat(2) { counters.stepCount(id, 0, 1) }
        assertEquals(1, counter(id).first)
    }

    @Test
    fun remotesOnlyStepTheActiveProject() = runBlocking {
        val id = insert(rows(project(ProjectStatus.Created)))
        counters.stepStep(id, 1)
        counters.stepCurrent(1)
        assertEquals(0, counter(id).first)
    }

    @Test
    fun aTapTellsWhetherItCountedOrFinishedTheStep() = runBlocking {
        val id = insert(rows(project(), target = 2))
        assertEquals(Tap.Counted, counters.tapCurrent(1))
        assertEquals(Tap.FinishedStep, counters.tapCurrent(1))
        // A finished last step cannot count further.
        assertEquals(Tap.Nothing, counters.tapCurrent(1))
        assertEquals(Tap.Counted, counters.tapCurrent(-1))
        assertEquals(1, counter(id).first)
    }

    @Test
    fun aTapWithNothingInProgressDoesNothing() = runBlocking {
        insert(rows(project(ProjectStatus.Created)))
        assertEquals(Tap.Nothing, counters.tapCurrent(1))
    }

    @Test
    fun remotesStepThePickedPartCopy() = runBlocking {
        val projectId = project(count = 2)
        val id = insert(rows(projectId, target = 3))
        counters.stepCurrent(1)
        counters.selectPart(projectId, partOf(projectId), 1)
        counters.stepCurrent(1)
        counters.stepStep(id, 1)
        assertEquals(1 to 2, counter(id, 0).first to counter(id, 1).first)
        assertEquals("Scarf · 2", counters.current.first()?.let { "${it.project.name} · ${it.partLabel}" })
    }

    @Test
    fun finishingThePickedPartCopyMovesOnToTheNextOneNotDone() = runBlocking {
        val projectId = project(count = 3)
        val id = insert(rows(projectId, target = 1))
        val partId = partOf(projectId)
        counters.selectPart(projectId, partId, 1)
        counters.stepCount(id, 1, 1)
        assertNull(dao.getProject(projectId)?.activePartId)
        assertEquals(0, counters.current.first()?.step?.copy)
        // A part copy picked again after it is done is worked on, so it can be corrected.
        counters.selectPart(projectId, partId, 1)
        assertEquals(1, counters.current.first()?.step?.copy)
        counters.stepCurrent(-1)
        assertEquals(0, counter(id, 1).first)
    }

    @Test
    fun addTrimsAndKeepsTheStepOrder() = runBlocking {
        val steps = listOf("A ", "B").map { NewStep(it, StepType.PlainRows, targetRows = 3) }
        projects.add(" Hat ", "  ", steps)
        projects.add("  ", "", steps)
        val project = dao.getAll().single()
        assertEquals("Hat", project.name)
        assertNull(project.description)
        assertEquals("" to 1, dao.getParts(project.id).single().let { it.name to it.count })
        assertEquals(listOf("A" to 0, "B" to 1), dao.getSteps(project.id).map { it.name to it.position })
    }

    @Test
    fun addKeepsThePartsInOrder() = runBlocking {
        val step = NewStep("Rib", StepType.PlainRows, targetRows = 3)
        projects.addWithParts(
            "Socks", "",
            listOf(NewPart(" Sock ", 2, listOf(step, step)), NewPart("Finishing", 1, listOf(NewStep("Weave in", StepType.Special)))),
        )
        val projectId = dao.getAll().single().id
        val parts = dao.getParts(projectId)
        assertEquals(listOf("Sock" to 2, "Finishing" to 1), parts.map { it.name to it.count })
        val steps = dao.getSteps(projectId).groupBy { it.partId }
        assertEquals(listOf(2, 1), parts.map { steps[it.id]?.size })
    }

    @Test
    fun editKeepsTapsMadeWhileTheFormWasOpen() = runBlocking {
        val projectId = project()
        val id = insert(rows(projectId))
        val shown = dao.getStep(id)!!
        counters.stepCurrent(1)
        projects.edit(
            projectId, "Scarf", "",
            listOf(formPart(projectId, listOf(FormStep.Existing(shown, shown.toNewStep().copy(name = "Long body"))))),
        )
        assertEquals("Long body" to 1, dao.getStep(id)!!.name to counter(id).first)
    }

    @Test
    fun editReordersAddsAndRemoves() = runBlocking {
        val projectId = project()
        val (a, b, c) = List(3) { dao.getStep(insert(rows(projectId, position = it)))!! }
        val added = NewStep("New", StepType.PlainRows, targetRows = 1)
        projects.edit(
            projectId, " Shawl ", " ",
            listOf(
                formPart(
                    projectId,
                    listOf(FormStep.Existing(c), FormStep.Added(added), FormStep.Existing(a, a.toNewStep().copy(name = "Edited"))),
                ),
            ),
            removedStepIds = listOf(b.id),
        )
        assertEquals("Shawl", dao.getProject(projectId)?.name)
        assertNull(dao.getProject(projectId)?.description)
        val steps = dao.getSteps(projectId)
        assertEquals(listOf("Body", "New", "Edited"), steps.map { it.name })
        assertEquals(listOf(0, 1, 2), steps.map { it.position })
    }

    private suspend fun revision(projectId: Long) = projects.contents(projectId)!!.revision

    @Test
    fun revisionIgnoresCountingAndStatus() = runBlocking {
        val projectId = project(ProjectStatus.Created)
        val id = insert(rows(projectId))
        val before = revision(projectId)
        counters.stepStep(id, 1)
        projects.setStatus(projectId, ProjectStatus.InProgress)
        assertEquals(before, revision(projectId))
    }

    @Test
    fun revisionChangesWithAStepField() = runBlocking {
        val projectId = project()
        val step = dao.getStep(insert(rows(projectId)))!!
        val before = revision(projectId)
        projects.edit(
            projectId, "Scarf", "Wool",
            listOf(formPart(projectId, listOf(FormStep.Existing(step, step.toNewStep().copy(needleSize = "4.0 mm"))))),
        )
        assertNotEquals(before, revision(projectId))
    }

    @Test
    fun revisionFromThePhonesFlowsMatchesContents() = runBlocking {
        val projectId = project()
        insert(rows(projectId, position = 0))
        insert(rows(projectId, position = 1).copy(name = "Edge"))
        dao.insertPart(Part(projectId = projectId, name = "Hood", position = 1))
        val hood = dao.getParts(projectId).last().id
        insert(rows(projectId, position = 0).copy(partId = hood, name = "Cap"))
        color(projectId, "Navy")
        color(project(), "Teal") // another project, which the flows also carry
        val flowProject = projects.projects.first().single { it.id == projectId }
        val flowParts = projects.parts.first().filter { it.projectId == projectId }
        val flowSteps = projects.steps.first().filter { it.projectId == projectId }
        assertEquals(2, flowParts.size)
        assertEquals(3, flowSteps.size)
        val flowColors = projects.colors.first().filter { it.projectId == projectId }
        assertEquals(1, flowColors.size)
        assertEquals(revision(projectId), projectRevision(flowProject, flowParts, flowSteps, flowColors))
    }

    @Test
    fun revisionDoesNotDependOnListOrder()= runBlocking {
        val projectId = project()
        insert(rows(projectId, position = 0))
        insert(rows(projectId, position = 1).copy(name = "Edge"))
        dao.insertPart(Part(projectId = projectId, name = "Hood", position = 1))
        color(projectId, "Navy")
        color(projectId, "Teal", position = 1)
        val c = projects.contents(projectId)!!
        assertEquals(c.revision, projectRevision(c.project, c.parts.reversed(), c.steps.reversed(), c.colors.reversed()))
    }

    @Test
    fun editWithAStaleRevisionChangesNothing() = runBlocking {
        val projectId = project()
        val step = dao.getStep(insert(rows(projectId)))!!
        val saved = projects.edit(
            projectId, "Shawl", "",
            listOf(FormPart(partOf(projectId), "Other", 2, listOf(FormStep.Added(NewStep("New", StepType.PlainRows, targetRows = 1))))),
            removedStepIds = listOf(step.id),
            expectedRevision = "stale",
        )
        assertFalse(saved)
        assertEquals("Scarf", dao.getProject(projectId)?.name)
        assertEquals(listOf("" to 1), dao.getParts(projectId).map { it.name to it.count })
        assertEquals(listOf(step), dao.getSteps(projectId))
    }

    @Test
    fun editWithTheCurrentRevisionSaves() = runBlocking {
        val projectId = project()
        insert(rows(projectId))
        val saved = projects.edit(
            projectId, "Shawl", "", listOf(formPart(projectId, emptyList())), expectedRevision = revision(projectId),
        )
        assertTrue(saved)
        assertEquals("Shawl", dao.getProject(projectId)?.name)
    }

    @Test
    fun stepMovedOutOfARemovedPartSurvives() = runBlocking {
        val projectId = project()
        val a = partOf(projectId)
        val b = dao.insertPart(Part(projectId = projectId, name = "B", position = 1))
        val step = dao.getStep(insert(rows(projectId), progress = 3))!!
        val saved = projects.edit(
            projectId, "Scarf", "Wool", listOf(FormPart(b, "B", 1, listOf(FormStep.Existing(step)))),
            removedPartIds = listOf(a),
        )
        assertTrue(saved)
        assertEquals(b, dao.getStep(step.id)?.partId)
        assertEquals(3, counter(step.id).first)
    }

    @Test
    fun addWithPartsReturnsTheId() = runBlocking {
        val id = projects.addWithParts("Hat", "", listOf(NewPart()))
        assertEquals("Hat", dao.getProject(id!!)?.name)
        assertNull(projects.addWithParts("  ", "", listOf(NewPart())))
    }

    @Test
    fun editAddsRemovesAndReordersParts() = runBlocking {
        val projectId = project()
        val body = dao.getStep(insert(rows(projectId), progress = 4))!!
        val oldPart = partOf(projectId)
        val doomed = dao.insertPart(Part(projectId = projectId, name = "Hood", position = 1))
        val hoodStep = dao.insertStep(rows(projectId).copy(partId = doomed))
        projects.edit(
            projectId, "Sweater", "",
            listOf(
                FormPart(name = " Sleeve ", count = 2, steps = listOf(FormStep.Added(NewStep("Cuff", StepType.PlainRows, targetRows = 8)))),
                FormPart(oldPart, "Body", 1, listOf(FormStep.Existing(body))),
            ),
            removedPartIds = listOf(doomed),
        )
        val parts = dao.getParts(projectId)
        assertEquals(listOf("Sleeve" to 2, "Body" to 1), parts.map { it.name to it.count })
        assertEquals(oldPart, parts[1].id)
        assertNull(dao.getStep(hoodStep))
        assertEquals(4, counter(body.id).first)
        assertEquals(parts[0].id, dao.getSteps(projectId).single { it.name == "Cuff" }.partId)
    }

    @Test
    fun knittingAPartFewerTimesDropsTheCountersOfTheCopiesLeftOut() = runBlocking {
        val projectId = project(count = 3)
        val id = insert(rows(projectId), progress = 1)
        counters.stepCount(id, 1, 1)
        counters.stepCount(id, 2, 1)
        val part = dao.getParts(projectId).single()
        projects.edit(projectId, "Scarf", "", listOf(FormPart(part.id, part.name, 2, listOf(FormStep.Existing(dao.getStep(id)!!)))))
        assertEquals(listOf(0, 1), dao.getCounters(id).map { it.copy })
    }

    @Test
    fun editClampsCountersAndSavesTheGrid() = runBlocking {
        val projectId = project(count = 2)
        val id = insert(pattern(projectId), progress = 4, patternRow = 1)
        dao.upsertCounter(StepProgress(id, 1, 1, 1))
        val shown = dao.getStep(id)!!
        projects.edit(projectId, "S", "", listOf(formPart(projectId, listOf(FormStep.Existing(shown, shown.toNewStep().copy(patternRepeats = 3))))))
        assertEquals((3 to 0) to (1 to 1), counter(id, 0) to counter(id, 1))
        val clamped = dao.getStep(id)!!
        assertEquals("0123", clamped.patternStitches)
        val painted = clamped.toNewStep().copy(patternRows = 1, patternColumns = 3, patternStitches = "010")
        projects.edit(projectId, "S", "", listOf(formPart(projectId, listOf(FormStep.Existing(clamped, painted)))))
        val step = dao.getStep(id)!!
        assertEquals(Triple(1, 3, "010"), Triple(step.patternRows, step.patternColumns, step.patternStitches))
    }

    @Test
    fun editingTheGridKeepsTheRowUnlessItIsCropped() = runBlocking {
        val projectId = project()
        val id = insert(pattern(projectId), progress = 1, patternRow = 1)
        val shown = dao.getStep(id)!!
        val repainted = shown.toNewStep().copy(patternStitches = "3210")
        projects.edit(projectId, "S", "", listOf(formPart(projectId, listOf(FormStep.Existing(shown, repainted)))))
        assertEquals("3210" to 1, dao.getStep(id)!!.patternStitches to counter(id).second)
        val cropped = repainted.copy(patternRows = 1, patternStitches = "10")
        projects.edit(projectId, "S", "", listOf(formPart(projectId, listOf(FormStep.Existing(shown, cropped)))))
        assertEquals("10" to 0, dao.getStep(id)!!.patternStitches to counter(id).second)
    }

    @Test
    fun addedStepsKeepTheirGrid() = runBlocking {
        projects.add("Hat", "", listOf(patternStep()))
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
        val step = patternStep()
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
        val grid = PaintedGrid(1, 4, "0000", "0121", listOf(-1, -2))
        val step = patternStep().copy(
            patternRows = 1, patternColumns = 4, patternStitches = grid.storedStitches,
            patternColors = grid.storedColors, patternColorIds = grid.storedColorIds,
        )
        assertEquals(grid, step.paintedGrid())
        val projectId = projects.addWithParts(
            "Hat", "", listOf(NewPart("", 1, listOf(step.copy(colorIds = "-2")))),
            listOf(ProjectColor(id = -1, name = " Navy "), ProjectColor(id = -2, name = "Hellgrün")),
        )!!
        val colors = dao.getColors(projectId)
        assertEquals(listOf("Navy", "Hellgrün"), colors.map { it.name })
        val stored = dao.getAllSteps().single()
        assertEquals(grid.copy(colorIds = colors.map { it.id }), stored.toNewStep().paintedGrid())
        assertEquals("${colors[1].id}", stored.colorIds)
        assertEquals(grid.colorIds, grid.resizedTo(1, 2).colorIds)
    }

    @Test
    fun guideLinesAreKeptWithTheGrid() = runBlocking {
        val step = patternStep().copy(patternGuides = "0,0,2,2;1,0,1,2")
        projects.add("Hat", "", listOf(step))
        val stored = dao.getAllSteps().single()
        assertEquals("0,0,2,2;1,0,1,2", stored.patternGuides)
        assertEquals(2, stored.toNewStep().paintedGrid()?.guides?.size)
    }

    @Test
    fun unusedAddedColorsGoAway() {
        val grid = PaintedGrid(1, 4, "0000", "0313", listOf(5, 6, 7))
        assertEquals(PaintedGrid(1, 4, "0000", "0212", listOf(5, 7)), grid.withoutUnusedColors())
        assertNull(PaintedGrid(1, 1, "0", "0", listOf(5)).withoutUnusedColors().storedColorIds)
        val full = PaintedGrid(1, 2, "00", "0Z", List(PaintedGrid.MAX_COLORS) { it + 1L })
        assertEquals(PaintedGrid(1, 2, "00", "01", listOf(35)), full.withoutUnusedColors())
        // Painting with one more color makes room by dropping unused ones.
        assertEquals(PaintedGrid(1, 2, "00", "21", listOf(35, 99)), full.withCellColor(0, 99))
    }

    @Test
    fun cellsArePaintedWithProjectColors() {
        val grid = PaintedGrid(1, 3, "000", "000").withCellColor(1, 8).withCellColor(2, 5).withCellColor(0, 8)
        assertEquals(PaintedGrid(1, 3, "000", "112", listOf(8, 5)), grid)
        assertEquals("102", grid.withCellColor(1, null).colors)
        // Colors that become the same one are merged, and a removed one leaves no color.
        assertEquals(PaintedGrid(1, 3, "000", "111", listOf(4)), grid.mapColors { 4 })
        assertEquals(PaintedGrid(1, 3, "000", "001", listOf(5)), grid.mapColors { id -> id.takeIf { it == 5L } })
    }

    private suspend fun color(projectId: Long, name: String, position: Int = 0) =
        dao.insertColor(ProjectColor(projectId = projectId, name = name, position = position))

    /** A project with the colors [names] and a step that has all of them, also in its grid. */
    private suspend fun coloredProject(vararg names: String): Pair<Long, List<Long>> {
        val projectId = project()
        val ids = names.mapIndexed { i, name -> color(projectId, name, i) }
        val stored = storeColorIds(ids)
        val cells = names.indices.joinToString("") { (it + 1).digitToChar(36).toString() }
        insert(
            pattern(projectId).copy(
                colorIds = stored, patternRows = 1, patternColumns = names.size, patternStitches = null, patternColors = cells,
                patternColorIds = stored,
            ),
        )
        return projectId to ids
    }

    @Test
    fun editSavesTheColorsAndTakesRemovedOnesOffTheSteps() = runBlocking {
        val (projectId, ids) = coloredProject("Navy", "Cream")
        val step = dao.getSteps(projectId).single()
        val added = NewStep("New", StepType.Special, colorIds = "-1,${ids[1]}")
        projects.edit(
            projectId, "Scarf", "", listOf(formPart(projectId, listOf(FormStep.Existing(step), FormStep.Added(added)))),
            colors = listOf(ProjectColor(id = -1, name = "Teal"), ProjectColor(id = ids[1], name = "Ecru")),
        )
        val colors = dao.getColors(projectId)
        assertEquals(listOf("Teal", "Ecru"), colors.map { it.name })
        assertEquals(ids[1], colors[1].id)
        val (kept, new) = dao.getSteps(projectId)
        assertEquals("${ids[1]}", kept.colorIds)
        assertEquals("01" to "${ids[1]}", kept.patternColors to kept.patternColorIds)
        assertEquals("${colors[0].id},${ids[1]}", new.colorIds)
    }

    @Test
    fun editWithoutColorsKeepsThem() = runBlocking {
        val (projectId, ids) = coloredProject("Navy", "Cream")
        val step = dao.getSteps(projectId).single()
        projects.edit(projectId, "Shawl", "", listOf(formPart(projectId, listOf(FormStep.Existing(step)))))
        assertEquals(ids, dao.getColors(projectId).map { it.id })
        assertEquals(step, dao.getSteps(projectId).single())
    }

    @Test
    fun revisionChangesWithAColor() = runBlocking {
        val (projectId, ids) = coloredProject("Navy")
        val before = revision(projectId)
        dao.updateColor(ids[0], "Teal", null, 0)
        val renamed = revision(projectId)
        assertNotEquals(before, renamed)
        dao.updateColor(ids[0], "Teal", "Background", 0)
        assertNotEquals(renamed, revision(projectId))
    }

    @Test
    fun rolesAreSavedAndCopiedUnlessTaken() = runBlocking {
        val (left, leftIds) = coloredProject("Navy", "Cream")
        val step = dao.getSteps(left).single()
        projects.edit(
            left, "Left", "", listOf(formPart(left, listOf(FormStep.Existing(step)))),
            colors = listOf(ProjectColor(id = leftIds[0], name = "Navy", role = " Background "), ProjectColor(id = leftIds[1], name = "Cream", role = " ")),
        )
        assertEquals(listOf("Background", null), dao.getColors(left).map { it.role })
        assertEquals(listOf("Background · Navy", "Cream"), dao.getColors(left).map { it.label })
        projects.duplicate(left, "Copy")
        assertEquals(listOf("Background", null), dao.getColors(dao.getAll().first { it.name == "Copy" }.id).map { it.role })
        val (right, _) = coloredProject("Cream", "Teal", "Rust")
        listOf("Main", "background", "Contrast").zip(dao.getColors(right)).forEach { (role, color) ->
            dao.updateColor(color.id, color.name, role, color.position)
        }
        projects.combine(left, listOf(right), "Both")
        // Cream stays as it was here, and Teal's role is taken.
        assertEquals(
            listOf("Navy" to "Background", "Cream" to null, "Teal" to null, "Rust" to "Contrast"),
            dao.getColors(left).map { it.name to it.role },
        )
    }

    @Test
    fun duplicateHasColorsOfItsOwn() = runBlocking {
        val (projectId, ids) = coloredProject("Navy", "Cream")
        projects.duplicate(projectId, "Copy")
        val copy = dao.getAll().first { it.name == "Copy" }
        val colors = dao.getColors(copy.id)
        assertEquals(listOf("Navy", "Cream"), colors.map { it.name })
        assertTrue(colors.none { it.id in ids })
        val step = dao.getSteps(copy.id).single()
        assertEquals(storeColorIds(colors.map { it.id }), step.colorIds)
        assertEquals("12" to step.colorIds, step.patternColors to step.patternColorIds)
    }

    @Test
    fun combiningMergesTheColorsByName() = runBlocking {
        val (left, leftIds) = coloredProject("Navy", "Cream")
        val (right, _) = coloredProject("Teal", " navy")
        val rightStep = dao.getSteps(right).single().id
        assertTrue(projects.combine(left, listOf(right), "Both"))
        val colors = dao.getColors(left)
        assertEquals(listOf("Navy", "Cream", "Teal"), colors.map { it.name })
        assertEquals(leftIds, colors.take(2).map { it.id })
        val step = dao.getStep(rightStep)!!
        assertEquals("${colors[2].id},${colors[0].id}", step.colorIds)
        assertEquals("12" to step.colorIds, step.patternColors to step.patternColorIds)
        assertEquals(colors, dao.getAllColors())
    }

    @Test
    fun combiningTooManyColorsChangesNothing() = runBlocking {
        val (left, _) = coloredProject(*Array(MAX_PROJECT_COLORS) { "c$it" })
        val (right, _) = coloredProject("Navy")
        val before = revision(left) to revision(right)
        assertFalse(projects.combine(left, listOf(right), "Both"))
        assertEquals(before, revision(left) to revision(right))
        val (same, _) = coloredProject("C3")
        assertTrue(projects.combine(left, listOf(same), "Both"))
    }

    @Test
    fun usedColorsAreThoseOfTheStepAndItsCells() {
        val step = patternStep().copy(colorIds = "4", patternColors = "0200", patternColorIds = "5,6")
        assertEquals(setOf(4L, 6L), step.usedColorIds())
        assertEquals(setOf(4L), step.copy(patternColors = null, patternColorIds = null).usedColorIds())
    }

    @Test
    fun unpaintedLayersAreNotStored() {
        assertEquals("0123" to null, PaintedGrid.of(2, 2, "0123", "0000").let { it.storedStitches to it.storedColors })
        assertEquals(null to "3001", PaintedGrid.of(2, 2, null, "3001").let { it.storedStitches to it.storedColors })
    }

    @Test
    fun formPartsSurviveSerialization() {
        val step = Step(id = 4, projectId = 1, partId = 2, name = "Cable", type = StepType.Pattern)
        val parts = listOf(
            FormPart(2, "Sock", 2, listOf(FormStep.Existing(step, patternStep()), FormStep.Added(patternStep()))),
            FormPart(name = "Cuff", key = -3),
        )
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(ArrayList(parts)) }.toByteArray()
        assertEquals(parts, ObjectInputStream(bytes.inputStream()).readObject())
    }

    @Test
    fun aFailedEditChangesNothing() = runBlocking {
        val projectId = project()
        val id = insert(rows(projectId))
        // Fails at its very last statement, the insert.
        db.openHelper.writableDatabase.execSQL(
            "CREATE TEMP TRIGGER fail BEFORE INSERT ON steps BEGIN SELECT RAISE(ABORT, 'no'); END",
        )
        assertThrows(Exception::class.java) {
            runBlocking {
                projects.edit(
                    projectId, "Other", "", listOf(formPart(projectId, listOf(FormStep.Added(NewStep("New", StepType.Special))))),
                    removedStepIds = listOf(id),
                )
            }
        }
        assertEquals("Scarf", dao.getProject(projectId)?.name)
        assertNotNull(dao.getStep(id))
    }

    @Test
    fun duplicateStartsTheCountersOverAndKeepsThePartsAndTheGrid() = runBlocking {
        val projectId = project(count = 2)
        insert(pattern(projectId), progress = 2, patternRow = 1)
        counters.selectPart(projectId, partOf(projectId), 1)
        projects.duplicate(projectId, "Copy")
        val copy = dao.getAll().first { it.name == "Copy" }
        assertEquals(ProjectStatus.Created to "Wool", copy.status to copy.description)
        assertNull(copy.activePartId)
        val part = dao.getParts(copy.id).single()
        assertEquals(2, part.count)
        val step = dao.getSteps(copy.id).single()
        assertEquals(part.id, step.partId)
        assertEquals(0 to 0, counter(step.id))
        assertEquals("0123" to "3001", step.patternStitches to step.patternColors)
    }

    @Test
    fun stepsCopiedFromAnotherProjectStartOverAndKeepTheGrid() = runBlocking {
        val sourceId = project()
        val sourceStepId = insert(pattern(sourceId), progress = 2, patternRow = 1)
        val targetId = project(ProjectStatus.Created)
        insert(rows(targetId))
        val target = dao.getSteps(targetId).single()
        val copied = dao.getStep(sourceStepId)!!.toNewStep()
        projects.edit(targetId, "Hat", "", listOf(formPart(targetId, listOf(FormStep.Existing(target), FormStep.Added(copied)))))
        val step = dao.getSteps(targetId).last()
        assertEquals(1 to "Cable", step.position to step.name)
        assertEquals(0 to 0, counter(step.id))
        assertEquals("0123" to "3001", step.patternStitches to step.patternColors)
        val source = dao.getStep(sourceStepId)!!
        assertEquals(sourceId, source.projectId)
        assertEquals(2 to 1, counter(sourceStepId))
    }

    @Test
    fun combiningMakesTheOtherProjectsPartsWithTheirCounters() = runBlocking {
        val left = project(ProjectStatus.Created)
        val leftStep = insert(rows(left))
        val right = dao.insert(Project(name = "Right sock", description = null, status = ProjectStatus.InProgress, startedAt = 500))
        dao.insertPart(Part(projectId = right))
        val rightStep = insert(rows(right), progress = 7)
        val hat = project(ProjectStatus.Created)

        projects.combine(left, listOf(right), " Socks ")

        assertEquals(listOf(left, hat), dao.getAll().map { it.id }.sorted())
        val combined = dao.getProject(left)!!
        assertEquals(Triple("Socks", ProjectStatus.InProgress, 500L), Triple(combined.name, combined.status, combined.startedAt))
        val parts = dao.getParts(left)
        // Parts without a name are named after the project they came from.
        assertEquals(listOf("Scarf" to 0, "Right sock" to 1), parts.map { it.name to it.position })
        assertEquals(listOf(leftStep, rightStep), dao.getSteps(left).sortedBy { it.id }.map { it.id })
        assertEquals(parts[1].id, dao.getStep(rightStep)?.partId)
        assertEquals(7, counter(rightStep).first)
    }

    @Test
    fun combiningFinishedProjectsKeepsThemFinished() = runBlocking {
        val first = dao.insert(Project(name = "A", description = null, status = ProjectStatus.Finished, startedAt = 100, completedAt = 300))
        val second = dao.insert(Project(name = "B", description = "Wool", status = ProjectStatus.Finished, startedAt = 200, completedAt = 400))
        listOf(first, second).forEach { dao.insertPart(Part(projectId = it)) }
        projects.combine(first, listOf(second), "AB")
        val combined = dao.getAll().single()
        assertEquals(ProjectStatus.Finished, combined.status)
        assertEquals(Triple(100L, 400L, "Wool"), Triple(combined.startedAt, combined.completedAt, combined.description))
    }

    @Test
    fun statusChangesStampAndClearTheDates() = runBlocking {
        val projectId = project(count = 2)
        val id = insert(rows(projectId), progress = 5)
        counters.stepCount(id, 1, 1)
        counters.selectPart(projectId, partOf(projectId), 1)
        projects.setStatus(projectId, ProjectStatus.Finished)
        val finished = dao.getProject(projectId)!!
        assertEquals(1000L, finished.startedAt)
        assertNotNull(finished.completedAt)
        assertEquals(5, counter(id).first)
        projects.setStatus(projectId, ProjectStatus.InProgress)
        assertNull(dao.getProject(projectId)?.completedAt)
        projects.setStatus(projectId, ProjectStatus.Created)
        assertNull(dao.getProject(projectId)?.startedAt)
        assertEquals(emptyList<StepProgress>(), dao.getCounters(id))
        assertNull(dao.getProject(projectId)?.activePartId)
    }

    @Test
    fun deletingAProjectDeletesItsPartsAndSteps() = runBlocking {
        val projectId = project()
        val id = insert(rows(projectId), progress = 1)
        projects.delete(projectId)
        assertNull(dao.getStep(id))
        assertEquals(emptyList<Part>(), dao.getAllParts())
        assertEquals(emptyList<StepProgress>(), dao.getAllCounters())
    }
}
