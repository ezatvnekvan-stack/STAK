package app.stak.nativeapp

import app.stak.nativeapp.data.*
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.library.LibraryFilterClient
import app.stak.nativeapp.data.library.LibraryFilterConnection
import app.stak.nativeapp.data.library.libraryReasonLabel
import app.stak.nativeapp.data.net.text

/** The organiser queue / manual import protocol, against a local stand-in server. */
class LibraryQueueProtocolTest {
    private lateinit var server: ServerSocket
    private val executor = Executors.newSingleThreadExecutor()
    private val calls = mutableListOf<Pair<String, String>>()
    private val bodies = mutableListOf<String>()

    @Before fun start() {
        server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        executor.submit {
            while (!server.isClosed) {
                val socket = try { server.accept() } catch (_: Exception) { break }
                socket.use { client ->
                    val reader = client.getInputStream().bufferedReader()
                    val request = reader.readLine() ?: return@use
                    val parts = request.split(" ")
                    val headers = mutableMapOf<String, String>()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isBlank()) break
                        headers[line.substringBefore(':').lowercase()] = line.substringAfter(':').trim()
                    }
                    val length = headers["content-length"]?.toIntOrNull() ?: 0
                    val body = if (length > 0) {
                        val chars = CharArray(length); var read = 0
                        while (read < length) read += reader.read(chars, read, length - read)
                        String(chars)
                    } else ""
                    calls += parts[0] to parts[1]
                    bodies += body
                    val (status, payload) = reply(parts[0], parts[1])
                    val raw = payload.toByteArray()
                    val head = "HTTP/1.1 $status OK\r\nContent-Type: application/json\r\nContent-Length: ${raw.size}\r\nConnection: close\r\n\r\n".toByteArray()
                    client.getOutputStream().write(head + raw); client.getOutputStream().flush()
                }
            }
        }
    }

    @After fun stop() { server.close(); executor.shutdownNow() }

    private fun reply(method: String, path: String): Pair<Int, String> = when {
        method == "GET" && path == "/v1/queue" -> 200 to
            """{"items":[{"id":"7","name":"A Show","type":"series","state":"waiting","reason":"source_mapping","note":"Source mapping is missing or ambiguous","updated":1700000000.5}]}"""
        method == "POST" && path == "/v1/approvals/7/retry" -> 200 to
            """{"id":"7","state":"pending","reason":""}"""
        method == "GET" && path == "/v1/approvals/7/candidates" -> 200 to
            """{"folder":"abc-release","items":[{"file":"abc-release/Show.1080p.mkv","name":"Show.1080p.mkv","size":1024,"season":null,"episode":null,"extra":false}]}"""
        method == "POST" && path == "/v1/approvals/7/resolve" -> 200 to
            """{"id":"7","state":"pending","reason":""}"""
        method == "GET" && path == "/v1/selftest" -> 200 to
            """{"ok":true,"checks":[{"id":"source","label":"Zurg source mount","ok":true,"detail":"/source"},{"id":"jellyfin","label":"Jellyfin","ok":false,"detail":"not configured"}]}"""
        else -> 404 to """{"error":"unknown"}"""
    }

    private fun client(): LibraryFilterClient {
        val connection = LibraryFilterConnection("http://127.0.0.1:${server.localPort}/", "fixture-token-".repeat(4), true)
        return LibraryFilterClient(connection)
    }

    @Test fun queueParsesStableReasonsAndTimestamps() = runBlocking {
        val rows = client().queue()
        assertEquals(1, rows.size)
        val row = rows.single()
        assertEquals("7", row.text("id"))
        assertEquals("source_mapping", row.text("reason"))
        assertEquals(1700000000500L, ((row.get("updated").asDouble) * 1000).toLong())
        assertEquals("GET", calls.single().first)
        assertEquals("/v1/queue", calls.single().second)
    }

    @Test fun retryAndResolveUseTheDocumentedPaths() = runBlocking {
        val client = client()
        client.retry("7")
        assertEquals("POST" to "/v1/approvals/7/retry", calls.last())
        val body = JsonObject().apply {
            add("files", JsonParser.parseString("""[{"file":"abc-release/Show.1080p.mkv","season":1,"episode":2}]"""))
        }
        client.resolve("7", body)
        assertEquals("POST" to "/v1/approvals/7/resolve", calls.last())
        assertTrue(bodies.last().contains("abc-release/Show.1080p.mkv"))
        assertTrue(bodies.last().contains("\"season\":1"))
        assertTrue(bodies.last().contains("\"episode\":2"))
    }

    @Test fun candidatesReturnTheMatchedFolderAndParsedFiles() = runBlocking {
        val result = client().candidates("7")
        assertEquals("abc-release", result.text("folder"))
        val file = result.getAsJsonArray("items").single().asJsonObject
        assertEquals("abc-release/Show.1080p.mkv", file.get("file").asString)
        assertTrue(file.get("season").isJsonNull)
        assertEquals(1024L, file.get("size").asLong)
    }

    @Test fun selftestReturnsAChecklist() = runBlocking {
        val result = client().selftest()
        assertTrue(result.get("ok").asBoolean)
        val checks = result.getAsJsonArray("checks")
        assertEquals(2, checks.size())
        assertEquals("source", checks[0].asJsonObject.get("id").asString)
        assertFalse(checks[1].asJsonObject.get("ok").asBoolean)
    }

    @Test fun reasonsHaveReadableLabels() {
        assertEquals("Source mapping is missing or ambiguous", libraryReasonLabel("source_mapping"))
        assertEquals("Waiting for TorBox to finish", libraryReasonLabel("waiting_completion"))
        assertEquals("Waiting for the next check", libraryReasonLabel(""))
        assertEquals("Something new", libraryReasonLabel("something_new"))
    }
}
