package com.akreutz.knitting

import com.akreutz.knitting.data.ActiveProject
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.RowPattern
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.TrackedStep
import com.akreutz.knitting.data.activeProject
import com.akreutz.knitting.web.CounterWebServer
import com.akreutz.knitting.web.WebAnswer
import com.akreutz.knitting.web.WebProtocol
import com.akreutz.knitting.web.WebStep
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class WebTest {
    private val project = Project(id = 1, name = "Scarf \"One\"", description = null, status = ProjectStatus.InProgress)

    private fun rows(id: Long, progress: Int, projectId: Long = 1) = TrackedStep(
        Step(id = id, projectId = projectId, name = "Rows $id", type = StepType.PlainRows, targetRows = 10),
        progress = progress,
    )

    @Test
    fun activeProjectListsOnlyItsCountedSteps() {
        val uncounted = TrackedStep(Step(id = 5, projectId = 1, name = "Cast on", type = StepType.CastOn))
        val steps = listOf(rows(1, 10), uncounted, rows(2, 3), rows(3, 0, projectId = 2))
        val active = activeProject(tracking(listOf(project), steps))
        assertEquals(listOf(1L, 2L), active?.steps?.map { it.id })
        assertEquals(2L, active?.current?.id)
    }

    @Test
    fun noActiveProjectWithoutOneInProgress() {
        assertNull(activeProject(tracking(listOf(project.copy(status = ProjectStatus.Created)), listOf(rows(1, 0)))))
    }

    @Test
    fun encodesStateAsJsonWithEscapedNames() {
        val json = WebProtocol.encode(activeProject(tracking(listOf(project), listOf(rows(1, 4)))))
        assertEquals(
            """{"project":"Scarf \"One\"","part":null,"description":null,"progress":0.4000,"steps":[{"id":1,"name":"Rows 1","type":"PlainRows","prog":4,"max":10,""" +
                """"inc":1,"dec":1,"current":true,"done":false}]}""",
            json,
        )
        assertEquals("""{"project":null}""", WebProtocol.encode(null))
    }


    @Test
    fun encodesGridColorAndDetails() {
        val colors = listOf("Navy", "Sunrise", "Red", "Glitter", "Forest green").mapIndexed { i, name -> ProjectColor(id = i + 1L, name = name, role = "Role $i") }
        val step = TrackedStep(
            Step(
                id = 7, projectId = 1, name = "Cables", type = StepType.Pattern,
                patternRows = 2, patternColumns = 2, patternStitches = "0123", patternColors = "3254", patternColorIds = "5,1,2,4,3",
                patternRepeats = 2, colorIds = "5",
            ),
        )
        val cast = TrackedStep(
            Step(
                id = 8, projectId = 1, name = "Cast on", type = StepType.CastOn, stitchCount = 20, method = "Long-tail",
                needleSize = "4.0 mm", colorIds = "1,2", rowPattern = RowPattern.Ribbing1x1,
            ),
        )
        val json = WebProtocol.encode(activeProject(tracking(listOf(project), listOf(step, cast), colors)))
        assertTrue(json.contains(""""row":0,"rows":2,"cols":2,"stitches":"0123","colors":"3254","customColors":["#3f5a3a","#2c3e57",null,null,"#b5493b"],"color":"Forest green","yarns":[{"name":"Forest green","shade":"#3f5a3a"}]"""))
        assertTrue(json.contains(""""color":"Navy / Sunrise","yarns":[{"name":"Navy","shade":"#2c3e57"},{"name":"Sunrise","shade":null}],"rowPattern":"Ribbing1x1","details":[{"k":"method","v":"Long-tail"},{"k":"needle","v":"4.0 mm"}]"""))
        // The roles don't matter any more while knitting.
        assertFalse(json.contains("Role"))
    }

    @Test
    fun encodesAllStitchesAndNoUnusedLayer() {
        val step = TrackedStep(
            Step(
                id = 7, projectId = 1, name = "Cables", type = StepType.Pattern,
                patternRows = 1, patternColumns = 13, patternStitches = "0123456789ABC", patternRepeats = 1,
            ),
        )
        val json = WebProtocol.encode(activeProject(tracking(listOf(project), listOf(step))))
        assertTrue(json.contains(""""stitches":"0123456789ABC""""))
        assertFalse(json.contains("colors", ignoreCase = true))
    }

    @Test
    fun encodesStitchesBetweenShaping() {
        fun json(progress: Int) = WebProtocol.encode(activeProject(tracking(listOf(project), listOf(TrackedStep(
            Step(id = 7, projectId = 1, name = "Yoke", type = StepType.Increases, shapingCount = 10, shapingGaps = "6, 4x7"),
            progress = progress,
        )))))
        assertTrue(json(2).contains(""""gaps":"6, 4x7","next":{"stitches":7,"repeat":1,"repeats":2,"index":3,"of":5}"""))
        assertFalse(json(10).contains("next"))
    }

    @Test
    fun encodesTheStitchesOnTheNeedles() {
        val cast = TrackedStep(Step(id = 1, projectId = 1, name = "Cast on", type = StepType.CastOn, stitchCount = 68), progress = 68)
        val yoke = TrackedStep(Step(id = 2, projectId = 1, name = "Yoke", type = StepType.Increases, shapingCount = 10, position = 1), progress = 2)
        val ends = TrackedStep(Step(id = 3, projectId = 1, name = "Ends", type = StepType.Special, position = 2))
        val json = WebProtocol.encode(activeProject(tracking(listOf(project), listOf(cast, yoke, ends))))
        assertTrue(json.contains(""""needles":{"after":68,"now":68}"""))
        assertTrue(json.contains(""""needles":{"before":68,"after":78,"now":70}"""))
        assertTrue(json.contains(""""needles":{"before":78,"now":78}"""))
    }

    @Test
    fun encodesThePartCopy() {
        val active = ActiveProject(project, listOf(rows(1, 4)), null, partLabel = "Sleeve 2", progress = 0.25f)
        assertTrue(WebProtocol.encode(active).contains(""""part":"Sleeve 2","description":null,"progress":0.2500,"""))
    }

    @Test
    fun parsesStepTaps() {
        assertEquals(WebStep(12, 1), WebProtocol.parseStep("step=12&delta=1"))
        assertEquals(WebStep(12, -1), WebProtocol.parseStep("delta=-1&step=12"))
        assertNull(WebProtocol.parseStep("step=12&delta=5"))
        assertNull(WebProtocol.parseStep("step=x&delta=1"))
        assertNull(WebProtocol.parseStep(""))
    }

    private fun request(port: Int, path: String, method: String = "GET", pin: String? = null, body: String? = null): Pair<Int, String> {
        val connection = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        connection.requestMethod = method
        if (pin != null) connection.setRequestProperty("X-Pin", pin)
        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = connection.responseCode
        val text = (if (code < 400) connection.inputStream else connection.errorStream).use { it.readBytes().decodeToString() }
        return code to text
    }

    @Test
    fun serverChecksThePinAndRelaysTaps() = runBlocking {
        val taps = mutableListOf<WebStep>()
        val server = CounterWebServer(
            port = 0,
            pin = { "123456" },
            page = { "<html>".toByteArray() },
            state = { """{"project":null}""" },
            step = { taps += it },
            script = { ByteArray(0) },
            projects = { "" },
            project = { null },
            saveProject = { WebAnswer(200, "") },
            colors = { "" },
            importGrid = { WebAnswer(400, "") },
            gridScript = { ByteArray(0) },
            colorToolsScript = { ByteArray(0) },
        )
        val job = launch { server.run() }
        try {
            val port = withTimeout(5_000) { server.boundPort.await() }
            assertEquals(200 to "<html>", request(port, "/"))
            assertEquals(401, request(port, "/api/state").first)
            assertEquals(401, request(port, "/api/state", pin = "000000").first)
            assertEquals(200 to """{"project":null}""", request(port, "/api/state", pin = "123456"))
            assertEquals(400, request(port, "/api/step", "POST", "123456", "step=1&delta=7").first)
            assertEquals(200, request(port, "/api/step", "POST", "123456", "step=3&delta=-1").first)
            assertEquals(405, request(port, "/api/step", "GET", "123456").first)
            assertEquals(404, request(port, "/nope").first)
            assertEquals(listOf(WebStep(3, -1)), taps)
        } finally {
            job.cancel()
        }
    }

    private fun serving(
        saveProject: suspend (String) -> WebAnswer = { WebAnswer(200, "{}") },
        projects: suspend () -> String = { "[]" },
        project: suspend (Long) -> String? = { null },
        script: () -> ByteArray = { ByteArray(0) },
        colors: suspend () -> String = { "{}" },
        importGrid: suspend (String) -> WebAnswer = { WebAnswer(200, "{}") },
        gridScript: () -> ByteArray = { ByteArray(0) },
        colorToolsScript: () -> ByteArray = { ByteArray(0) },
        block: suspend (Int) -> Unit,
    ) = runBlocking {
        val server = CounterWebServer(
            port = 0,
            pin = { "123456" },
            page = { "<html>".toByteArray() },
            state = { """{"project":null}""" },
            step = {},
            script = script,
            projects = projects,
            project = project,
            saveProject = saveProject,
            colors = colors,
            importGrid = importGrid,
            gridScript = gridScript,
            colorToolsScript = colorToolsScript,
        )
        val job = launch { server.run() }
        try {
            block(withTimeout(5_000) { server.boundPort.await() })
        } finally {
            job.cancel()
        }
    }

    @Test
    fun projectRoutesNeedThePin() = serving { port ->
        assertEquals(401, request(port, "/api/projects").first)
        assertEquals(401, request(port, "/api/project?id=1").first)
        assertEquals(401, request(port, "/api/project", "POST", body = "{}").first)
        assertEquals(401, request(port, "/api/project", "POST", "000000", "{}").first)
    }

    @Test
    fun projectRoutesRelay() {
        val saved = mutableListOf<String>()
        serving(
            projects = { """{"projects":[]}""" },
            project = { if (it == 7L) """{"id":7}""" else null },
            saveProject = { saved += it; WebAnswer(409, """{"error":"changed"}""") },
            script = { "var a;".toByteArray() },
        ) { port ->
            assertEquals(200 to """{"projects":[]}""", request(port, "/api/projects", pin = "123456"))
            assertEquals(200 to """{"id":7}""", request(port, "/api/project?id=7", pin = "123456"))
            assertEquals(404, request(port, "/api/project?id=8", pin = "123456").first)
            assertEquals(404, request(port, "/api/project", pin = "123456").first)
            assertEquals(404, request(port, "/api/project?id=x", pin = "123456").first)
            assertEquals(404, request(port, "/api/project?id=%zz", pin = "123456").first)
            assertEquals(409 to """{"error":"changed"}""", request(port, "/api/project", "POST", "123456", "{\"a\":1}"))
            assertEquals(listOf("{\"a\":1}"), saved)
            assertEquals(200 to "var a;", request(port, "/projects.js"))
        }
    }

    @Test
    fun largeProjectBodyIsAccepted() {
        var length = 0
        serving(saveProject = { length = it.length; WebAnswer(200, "{}") }) { port ->
            assertEquals(200, request(port, "/api/project", "POST", "123456", "x".repeat(300_000)).first)
            assertEquals(300_000, length)
        }
    }

    @Test
    fun oversizedBodyAnswers413() {
        serving { port ->
            assertEquals(413, request(port, "/api/project", "POST", "123456", "x".repeat(2_000_000)).first)
            assertEquals(413, request(port, "/api/step", "POST", "123456", "x".repeat(2_000)).first)
        }
    }

    @Test
    fun bodyIsReadAsUtf8() {
        val text = "Ärmel „links“ 🧶"
        var received = ""
        serving(saveProject = { received = it; WebAnswer(200, "{}") }) { port ->
            request(port, "/api/project", "POST", "123456", text)
            assertEquals(text, received)
        }
    }

    @Test
    fun oversizedBodyWithoutThePinAnswers401() {
        serving { port ->
            // Only the headers are sent; the server must answer without waiting for the 2 MB it announces.
            java.net.Socket("127.0.0.1", port).use { socket ->
                socket.soTimeout = 4_000
                socket.getOutputStream().write(
                    "POST /api/project HTTP/1.1\r\nContent-Length: 2000000\r\n\r\n".toByteArray(),
                )
                val status = socket.getInputStream().bufferedReader().readLine()
                assertTrue(status, status.startsWith("HTTP/1.1 401"))
            }
        }
    }

    @Test
    fun gridRoutesNeedThePin() = serving { port ->
        assertEquals(401, request(port, "/api/colors").first)
        assertEquals(401, request(port, "/api/grid/import", "POST", body = "0").first)
        assertEquals(401, request(port, "/api/grid/import", "POST", "000000", "0").first)
    }

    @Test
    fun gridRoutesRelay() {
        val imported = mutableListOf<String>()
        serving(
            colors = { """{"colors":[]}""" },
            importGrid = { imported += it; WebAnswer(400, """{"error":"invalid"}""") },
        ) { port ->
            assertEquals(200 to """{"colors":[]}""", request(port, "/api/colors", pin = "123456"))
            assertEquals(400 to """{"error":"invalid"}""", request(port, "/api/grid/import", "POST", "123456", "01\n10"))
            assertEquals(listOf("01\n10"), imported)
            assertEquals(405, request(port, "/api/grid/import", pin = "123456").first)
        }
    }

    @Test
    fun importBodyLimit() {
        var length = 0
        serving(importGrid = { length = it.length; WebAnswer(200, "{}") }) { port ->
            assertEquals(200, request(port, "/api/grid/import", "POST", "123456", "0".repeat(60 * 1024)).first)
            assertEquals(60 * 1024, length)
            assertEquals(413, request(port, "/api/grid/import", "POST", "123456", "0".repeat(70 * 1024)).first)
        }
    }

    @Test
    fun servesGridScript() = serving(gridScript = { "var g;".toByteArray() }) { port ->
        assertEquals(200 to "var g;", request(port, "/grid.js"))
    }

    @Test
    fun servesColorToolsScript() = serving(colorToolsScript = { "var c;".toByteArray() }) { port ->
        assertEquals(200 to "var c;", request(port, "/colortools.js"))
    }
}
