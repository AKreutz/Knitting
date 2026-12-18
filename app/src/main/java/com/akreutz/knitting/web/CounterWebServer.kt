package com.akreutz.knitting.web

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.net.Socket
import java.security.MessageDigest

/**
 * A minimal HTTP server that lets a browser on the same network read and change the counters.
 *
 * `GET /` serves [page], `GET /projects.js` serves [script], `GET /grid.js` serves [gridScript] and `GET /colortools.js`
 * serves [colorToolsScript]. Every path under `/api/` needs the [pin] in an `X-Pin` header, so a page from another site
 * cannot use them (the header forces a preflight, which this server never allows): `GET /api/state`, `POST /api/step`,
 * `GET /api/projects`, `GET /api/project?id=`, `POST /api/project`, `GET /api/colors` and `POST /api/grid/import`.
 */
class CounterWebServer(
    private val port: Int,
    private val pin: () -> String,
    private val page: () -> ByteArray,
    private val state: suspend () -> String,
    private val step: suspend (WebStep) -> Unit,
    private val script: () -> ByteArray,
    private val projects: suspend () -> String,
    private val project: suspend (Long) -> String?,
    private val saveProject: suspend (String) -> WebAnswer,
    private val colors: suspend () -> String,
    private val importGrid: suspend (String) -> WebAnswer,
    private val gridScript: () -> ByteArray,
    private val colorToolsScript: () -> ByteArray,
) {
    /** The port the server listens on, once it does; differs from the requested one when that is 0. */
    val boundPort = CompletableDeferred<Int>()

    /** Runs until cancelled. Fails if the port cannot be bound. */
    suspend fun run(): Unit = coroutineScope {
        val server = try {
            withContext(Dispatchers.IO) {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(port))
                }
            }
        } catch (e: IOException) {
            boundPort.completeExceptionally(e)
            throw e
        }
        boundPort.complete(server.localPort)
        launch(Dispatchers.IO) {
            while (isActive) {
                val socket = try {
                    server.accept()
                } catch (e: IOException) {
                    break
                }
                launch { handle(socket) }
            }
        }
        // Closing the socket is what ends the blocking accept above.
        try {
            awaitCancellation()
        } finally {
            server.close()
        }
    }

    private suspend fun handle(socket: Socket): Unit = socket.use {
        socket.soTimeout = READ_TIMEOUT_MS
        try {
            val request = readRequest(BufferedInputStream(socket.getInputStream())) ?: return
            val response = try {
                respond(request)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Response(500, "text/plain", "Internal error".toByteArray())
            }
            socket.getOutputStream().apply {
                write(response.toBytes())
                flush()
            }
        } catch (e: IOException) {
            // The browser went away or was too slow; nothing to answer.
        }
    }

    private suspend fun respond(request: Request): Response {
        if (request.tooLarge) return Response(413, "text/plain", "Payload too large".toByteArray())
        val api = request.path.startsWith("/api/")
        if (api && !pinMatches(request.headers["x-pin"])) {
            // Slows down guessing the PIN without blocking other connections.
            delay(WRONG_PIN_DELAY_MS)
            return Response(401, "text/plain", "Wrong PIN".toByteArray())
        }
        return when {
            request.method == "GET" && (request.path == "/" || request.path == "/index.html") ->
                Response(200, "text/html; charset=utf-8", page())
            request.method == "GET" && request.path == "/api/state" -> json(state())
            request.method == "POST" && request.path == "/api/step" -> {
                val tap = WebProtocol.parseStep(request.body) ?: return Response(400, "text/plain", "Bad request".toByteArray())
                step(tap)
                json(state())
            }
            request.method == "GET" && request.path == "/projects.js" ->
                Response(200, "text/javascript; charset=utf-8", script())
            request.method == "GET" && request.path == "/api/projects" -> json(projects())
            request.method == "GET" && request.path == "/api/project" -> {
                val body = request.query["id"]?.toLongOrNull()?.let { project(it) }
                if (body == null) Response(404, "text/plain", "Not found".toByteArray()) else json(body)
            }
            request.method == "POST" && request.path == "/api/project" -> answer(saveProject(request.body))
            request.method == "GET" && request.path == "/grid.js" ->
                Response(200, "text/javascript; charset=utf-8", gridScript())
            request.method == "GET" && request.path == "/colortools.js" ->
                Response(200, "text/javascript; charset=utf-8", colorToolsScript())
            request.method == "GET" && request.path == "/api/colors" -> json(colors())
            request.method == "POST" && request.path == "/api/grid/import" -> answer(importGrid(request.body))
            api && request.path in API_PATHS -> Response(405, "text/plain", "Method not allowed".toByteArray())
            api -> Response(404, "text/plain", "Not found".toByteArray())
            else -> Response(404, "text/plain", "Not found".toByteArray())
        }
    }

    private fun json(body: String) = Response(200, "application/json; charset=utf-8", body.toByteArray())

    private fun answer(answer: WebAnswer) = Response(answer.status, "application/json; charset=utf-8", answer.json.toByteArray())

    private fun pinMatches(given: String?): Boolean =
        given != null && MessageDigest.isEqual(given.toByteArray(), pin().toByteArray())

    private class Request(
        val method: String,
        val path: String,
        val query: Map<String, String>,
        val headers: Map<String, String>,
        val body: String,
        val tooLarge: Boolean = false,
    )

    private class Response(val status: Int, val contentType: String, val body: ByteArray) {
        fun toBytes(): ByteArray {
            val reason = when (status) {
                200 -> "OK"
                400 -> "Bad Request"
                401 -> "Unauthorized"
                404 -> "Not Found"
                405 -> "Method Not Allowed"
                409 -> "Conflict"
                413 -> "Payload Too Large"
                else -> "Internal Server Error"
            }
            val head = "HTTP/1.1 $status $reason\r\nContent-Type: $contentType\r\nContent-Length: ${body.size}\r\n" +
                "Cache-Control: no-store\r\nConnection: close\r\n\r\n"
            return head.toByteArray() + body
        }
    }

    private fun readRequest(input: InputStream): Request? {
        val requestLine = input.readLine() ?: return null
        val parts = requestLine.split(' ')
        if (parts.size < 2) return null
        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = input.readLine() ?: return null
            if (line.isEmpty()) break
            if (headers.size >= MAX_HEADERS) return null
            val colon = line.indexOf(':')
            if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
        val length = headers["content-length"]?.toIntOrNull() ?: 0
        val path = parts[1].substringBefore('?')
        val query = try {
            parts[1].substringAfter('?', "").split('&').filter { it.isNotEmpty() }.associate {
                URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
            }
        } catch (e: IllegalArgumentException) {
            // A malformed escape; the route will not find what it asks for.
            emptyMap()
        }
        if (length < 0) return null
        // Without the PIN the body is never read, so nobody can make the phone take it in before being let in.
        if (path.startsWith("/api/") && !pinMatches(headers["x-pin"])) {
            return Request(parts[0], path, query, headers, "")
        }
        val limit = when (path) {
            "/api/project" -> MAX_PROJECT_BODY
            "/api/grid/import" -> MAX_IMPORT_BODY
            else -> MAX_BODY
        }
        if (length > limit) {
            // Read what a reasonable client still sends, so closing with unread data does not reset the connection
            // before the browser has seen the 413.
            var left = minOf(length, MAX_DRAIN).toLong()
            val scrap = ByteArray(8_192)
            while (left > 0) {
                val n = input.read(scrap, 0, minOf(scrap.size.toLong(), left).toInt())
                if (n < 0) break
                left -= n
            }
            return Request(parts[0], path, query, headers, "", tooLarge = true)
        }
        val body = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(body, read, length - read)
            if (n < 0) return null
            read += n
        }
        return Request(parts[0], path, query, headers, String(body, Charsets.UTF_8))
    }

    private fun InputStream.readLine(): String? {
        val line = StringBuilder()
        while (true) {
            val b = read()
            if (b < 0) return if (line.isEmpty()) null else line.toString()
            if (b == '\n'.code) return line.toString()
            if (b != '\r'.code) line.append(b.toChar())
            if (line.length > MAX_LINE) throw IOException("Line too long")
        }
    }

    private companion object {
        const val READ_TIMEOUT_MS = 5_000
        const val WRONG_PIN_DELAY_MS = 1_000L
        const val MAX_HEADERS = 64
        const val MAX_LINE = 8_192
        const val MAX_BODY = 1_024
        const val MAX_DRAIN = 8_388_608
        const val MAX_PROJECT_BODY = 1_048_576
        const val MAX_IMPORT_BODY = 65_536
        val API_PATHS = setOf("/api/state", "/api/step", "/api/projects", "/api/project", "/api/colors", "/api/grid/import")
    }
}
