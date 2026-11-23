package com.penguiniq.ai

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.AssetTextReader
import com.penguiniq.ai.net.AttachmentRef
import com.penguiniq.ai.net.BuddyState
import com.penguiniq.ai.net.ConfigDisk
import com.penguiniq.ai.net.CredentialStore
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.GenerationParams
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.LearnerBuddy
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.PhaseKey
import com.penguiniq.ai.net.RealStreamingFacade
import com.penguiniq.ai.net.RemoteConfigManager
import com.penguiniq.ai.net.RequestSnapshot
import com.penguiniq.ai.net.RetrievalEngine
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.SupabaseConfig
import com.penguiniq.ai.net.WirePayload
import com.penguiniq.ai.net.composeRetrievalQuery
import com.penguiniq.ai.net.detectImageMime
import com.penguiniq.ai.net.friendlyMessage
import com.penguiniq.ai.net.newRequestId
import com.penguiniq.ai.net.parseExifOrientation
import com.penguiniq.ai.net.remoteJson
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

/**
 * Phase 9 tests — image pipeline: capability gate, vision wire format +
 * failure mapping, query composition, one-call-per-request, Buddy wiring,
 * EXIF fixtures, unsupported-type handling. HTTP is faked throughout.
 */
class Phase9ImageTest {

    private val jsonMedia = "application/json".toMediaType()
    private val sseMedia = "text/event-stream".toMediaType()

    private class FakeCall(private val req: Request, private val handler: (Request) -> Response) : Call {
        private var executed = false
        override fun request(): Request = req
        override fun execute(): Response {
            check(!executed)
            executed = true
            return handler(req)
        }
        override fun enqueue(responseCallback: Callback) {
            executed = true
            Thread {
                try {
                    responseCallback.onResponse(this, handler(req))
                } catch (e: IOException) {
                    responseCallback.onFailure(this, e)
                }
            }.start()
        }
        override fun cancel() = Unit
        override fun isExecuted(): Boolean = executed
        override fun isCanceled(): Boolean = false
        override fun clone(): Call = FakeCall(req, handler)
        override fun timeout(): okio.Timeout = okio.Timeout.NONE
    }

    private class FakeCalls(
        val handler: (Request) -> Response,
        val seen: MutableList<Request> = mutableListOf(),
        val bodies: MutableList<String> = mutableListOf(),
    ) : Call.Factory {
        override fun newCall(request: Request): Call {
            seen.add(request)
            request.body?.let { body ->
                val buffer = Buffer()
                body.writeTo(buffer)
                bodies.add(buffer.readUtf8())
            }
            return FakeCall(request, handler)
        }
    }

    private class FakeStore(var key: String? = "test-key") : CredentialStore {
        override suspend fun saveKey(providerId: String, key: String) { this.key = key }
        override suspend fun loadKey(providerId: String): String? = key
        override suspend fun clearKey(providerId: String) { key = null }
        override suspend fun hasKey(providerId: String): Boolean = key != null
    }

    private class MemDisk : ConfigDisk {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(json: String) { raw = json }
        override fun clear() { raw = null }
    }

    private fun jsonResponse(req: Request, code: Int, body: String): Response = Response.Builder()
        .request(req).protocol(Protocol.HTTP_1_1).code(code).message("m")
        .body(body.toResponseBody(jsonMedia)).build()

    private fun vectorJson(n: Int): String =
        "{\"embedding\":{\"values\":[" + (1..n).joinToString(",") { (it * 0.001f).toString() } + "]}}"

    private fun rpcRow(id: String, similarity: Double): String =
        "{\"id\":\"$id\",\"display_text\":\"drift speed current\",\"unit_title\":\"T $id\"," +
            "\"section_path\":\"Physics > Ch7 X\",\"page_start\":114,\"page_end\":114," +
            "\"unit_type\":\"concept\",\"similarity\":$similarity}"

    private fun sseData(text: String): String =
        "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$text\"}]}}]}"

    private fun bodyOf(req: Request): String {
        val buffer = Buffer()
        req.body?.writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun genJson(text: String): String =
        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$text\"}]}}]}"

    /** Full fake net: vision (inline_data) vs answer-generation routing. */
    private fun fullCalls(visionText: String = "VISIONDESC question about refraction?"): FakeCalls =
        FakeCalls({ req ->
            val body = bodyOf(req)
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, "[${rpcRow("U1", 0.8)}]")
                req.url.encodedPath.contains("streamGenerateContent") -> {
                    val sse = "${sseData("Ans. ")}\n${sseData("Sources: [S1]")}\ndata: [DONE]\n"
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
                        .body(sse.toResponseBody(sseMedia)).build()
                }
                body.contains("inline_data") -> jsonResponse(req, 200, genJson(visionText))
                else -> jsonResponse(req, 200, genJson("Buddy hi"))
            }
        })

    private fun configManager(): RemoteConfigManager = RemoteConfigManager(
        disk = MemDisk(),
        assets = AssetTextReader { "ASSET-TEXT" },
        appVersionCode = 1,
    )

    private fun facade(calls: FakeCalls, store: FakeStore = FakeStore(), manager: RemoteConfigManager = configManager()): RealStreamingFacade =
        RealStreamingFacade(
            credentialStore = store,
            remoteConfig = manager,
            supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")),
            calls = calls,
        )

    private fun tempImage(prefix: String, bytes: ByteArray): File =
        File.createTempFile(prefix, ".jpg").apply { writeBytes(bytes); deleteOnExit() }

    private fun jpegBytes(size: Int = 256): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) + ByteArray(size) { (it % 251).toByte() }

    private fun answerSnapshot(query: String, attachment: AttachmentRef?): RequestSnapshot = RequestSnapshot(
        requestId = newRequestId(), tool = Tool.ANSWER, query = query,
        subject = "Physics", chapter = "Laws of Motion", buddyMode = BuddyMode.SIMPLE,
        attachment = attachment, conversation = emptyList(), providerId = "", configVersion = "", createdAtMs = 0L,
    )

    // 1. capability gate: vision=false → typed failure, zero network
    @Test
    fun capability_gate_zero_network() = runBlocking {
        val calls = fullCalls()
        val manager = configManager()
        val base = remoteJson.decodeFromString<WirePayload>(manager.encodeCurrent())
        val noVision = base.copy(providers = base.providers.map { it.copy(supportsVision = false) })
        manager.refresh(com.penguiniq.ai.net.RemoteFetcher { remoteJson.encodeToString(noVision) })
        val file = tempImage("gate", jpegBytes())
        val events = facade(calls, manager = manager).streamAnswer(
            answerSnapshot("explain this", AttachmentRef("gate.jpg", file.absolutePath)),
        ).toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        assertTrue(failed.failure is NetworkFailure.UnsupportedProviderCapability)
        assertEquals("vision", (failed.failure as NetworkFailure.UnsupportedProviderCapability).capability)
        assertEquals(
            "This feature isn't available with your current setup.",
            friendlyMessage(failed.failure),
        )
        assertTrue(calls.seen.isEmpty())
    }

    // 2. query composition rules (exact strings)
    @Test
    fun query_composition_rules() {
        assertEquals("user text here", composeRetrievalQuery("user text here", "DESC"))
        assertEquals("DESC", composeRetrievalQuery("   ", "DESC"))
        assertEquals("user text here", composeRetrievalQuery("user text here", null))
        assertEquals("", composeRetrievalQuery("", null))
    }

    // 3. vision wire format: inline_data JPEG + instruction, redacted capture
    @Test
    fun vision_wire_format() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 200, genJson("printed Q1. Define speed")) })
        val client = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val out = client.analyzeImage(jpegBytes(), requestId = "v1")
        assertEquals("printed Q1. Define speed", out)
        val body = calls.bodies.single()
        assertTrue(body.contains("\"inline_data\""))
        assertTrue(body.contains("\"mime_type\":\"image/jpeg\""))
        assertTrue(body.contains("Plain text only."))
        assertTrue(body.contains("\"maxOutputTokens\":1024"))
        // base64 payload is present but never asserted by content (redacted by design)
        assertTrue(body.length > 500)
    }

    // 4. vision failure mapping
    @Test
    fun vision_failure_mapping() = runBlocking {
        suspend fun failureFor(code: Int, body: String = "{}"): NetworkFailure {
            val calls = FakeCalls({ req -> jsonResponse(req, code, body) })
            val client = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
            try {
                client.analyzeImage(jpegBytes(), requestId = "v1")
                throw AssertionError("expected failure for $code")
            } catch (e: com.penguiniq.ai.net.BridgedFailure) {
                return e.failure
            }
        }
        assertTrue(failureFor(400) is NetworkFailure.Unauthorized)
        assertTrue(failureFor(401) is NetworkFailure.Unauthorized)
        assertTrue(failureFor(403) is NetworkFailure.Forbidden)
        assertTrue(failureFor(429) is NetworkFailure.RateLimited)
        assertTrue(failureFor(408) is NetworkFailure.Timeout)
        // 200 but textless → image failure (never silent empty)
        assertTrue(failureFor(200, "{\"candidates\":[]}") is NetworkFailure.UnsupportedImage)
        // missing key → zero requests
        val calls = FakeCalls({ req -> jsonResponse(req, 200, genJson("x")) })
        val noKey = GeminiClient(calls, KeyProvider { null }, "https://generativelanguage.googleapis.com", "m")
        try {
            noKey.analyzeImage(jpegBytes(), requestId = "v1")
            throw AssertionError("expected MissingApiKey")
        } catch (e: com.penguiniq.ai.net.BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.MissingApiKey)
        }
        assertTrue(calls.seen.isEmpty())
    }

    // 5. description cap at 4000 chars
    @Test
    fun description_cap() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 200, genJson("d".repeat(5000))) })
        val client = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        assertEquals(4000, client.analyzeImage(jpegBytes(), requestId = "v1").length)
    }

    // 6. buddy wiring: imageDescription reaches the variables block
    @Test
    fun buddy_image_description_wired() = runBlocking {
        val calls = fullCalls()
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon"))
        val buddy = LearnerBuddy(
            com.penguiniq.ai.net.RetrievalEngine(gemini, supabase), gemini, { "STUB" },
        )
        buddy.turn(
            query = "ye diagram samjhao",
            subject = "Physics",
            state = BuddyState(),
            language = BuddyMode.SIMPLE,
            imageDescription = "DESC diagram of circuit",
            requestId = "b1",
        )
        val gen = calls.bodies.single { it.contains("user_query:") }
        assertTrue(gen.contains("user_image_description: DESC diagram of circuit"))
    }

    // 7. one vision call per request with N questions
    @Test
    fun one_vision_call_per_request() = runBlocking {
        val calls = fullCalls()
        val file = tempImage("multi", jpegBytes())
        val events = facade(calls).streamAnswer(
            answerSnapshot(
                "1. First question here?\n2. Second question here?",
                AttachmentRef("multi.jpg", file.absolutePath),
            ),
        ).toList()
        assertTrue(events.last() is GenerationEvent.Completed)
        assertEquals(1, calls.bodies.count { it.contains("\"inline_data\":{") })
        val gen = calls.bodies.filter { it.contains("user_query:") }
        assertEquals(1, gen.size)
        assertTrue(gen[0].contains("questions: 2"))
        assertTrue(gen[0].contains("user_image_description: VISIONDESC question about refraction?"))
    }

    // 8. EXIF fixtures → degrees
    @Test
    fun exif_fixtures() {
        fun degrees(name: String): Int {
            val stream = javaClass.classLoader.getResourceAsStream("exif/$name")
                ?: throw AssertionError("missing fixture $name")
            return stream.use { parseExifOrientation(it) }
        }
        assertEquals(90, degrees("orientation_6.jpg"))
        assertEquals(180, degrees("orientation_3.jpg"))
        assertEquals(270, degrees("orientation_8.jpg"))
        assertEquals(0, degrees("orientation_1.jpg"))
        assertEquals(0, degrees("no_exif.jpg"))
    }

    // 9. unsupported fallback copy → UnsupportedImage + friendly copy
    @Test
    fun unsupported_type_fails_friendly() = runBlocking {
        val calls = fullCalls()
        val file = tempImage("heic", "not-an-image-at-all".toByteArray())
        val events = facade(calls).streamAnswer(
            answerSnapshot("explain this", AttachmentRef("scan.heic", file.absolutePath)),
        ).toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        assertTrue(failed.failure is NetworkFailure.UnsupportedImage)
        assertEquals(
            "That image couldn't be used. Try a clearer photo or a different image.",
            friendlyMessage(failed.failure),
        )
    }

    // 10. image-only send uses the description as the query
    @Test
    fun image_only_uses_description() = runBlocking {
        val calls = fullCalls("IMAGEDESC what is shown here")
        val file = tempImage("only", jpegBytes())
        val events = facade(calls).streamAnswer(
            answerSnapshot("", AttachmentRef("only.jpg", file.absolutePath)),
        ).toList()
        assertTrue(events.last() is GenerationEvent.Completed)
        // retrieval embedded the description (image-only rule)
        assertTrue(calls.bodies.any { it.contains("IMAGEDESC what is shown here") && it.contains("outputDimensionality") })
        val gen = calls.bodies.single { it.contains("user_query:") }
        assertTrue(gen.contains("user_image_description: IMAGEDESC what is shown here"))
    }

    // embed bodies must not carry explicit nulls (API rejects null fields)
    @Test
    fun embed_body_has_no_explicit_nulls() = runBlocking {
        val calls = fullCalls()
        val client = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        client.embedQuery("hello there", requestId = "e1")
        val body = calls.bodies.single()
        assertTrue(body.contains("RETRIEVAL_QUERY"))
        assertFalse(body.contains("null"))
    }

    // mime sniff: JPEG / PNG / unknown
    @Test
    fun mime_sniff() {
        assertEquals("image/jpeg", detectImageMime(jpegBytes()))
        assertEquals(
            "image/png",
            detectImageMime(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47) + ByteArray(10)),
        )
        assertNull(detectImageMime("hello".toByteArray()))
        assertNull(detectImageMime(ByteArray(0)))
    }

    // oversized / missing files map without network
    @Test
    fun unreadable_and_missing_map() = runBlocking {
        val calls = fullCalls()
        val events = facade(calls).streamAnswer(
            answerSnapshot("explain this", AttachmentRef("gone.jpg", "/nonexistent/path/x.jpg")),
        ).toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        assertTrue(failed.failure is NetworkFailure.UnsupportedImage)
        assertTrue(calls.seen.isEmpty())
    }

    // Batch 5A B2: READING_IMAGE is emitted only for an attached image, and
    // the phase order is understanding → vision → retrieval → drafting.
    @Test
    fun answer_with_image_emits_reading_image_phase() = runBlocking {
        val calls = fullCalls()
        val file = tempImage("phase", jpegBytes())
        val events = facade(calls).streamAnswer(
            answerSnapshot("explain this", AttachmentRef("phase.jpg", file.absolutePath)),
        ).toList()
        val phases = events.filterIsInstance<GenerationEvent.Phase>().map { it.context }
        assertEquals(
            listOf(
                PhaseKey.UNDERSTANDING,
                PhaseKey.READING_IMAGE,
                PhaseKey.SEARCHING_TEXTBOOK,
                PhaseKey.DRAFTING,
            ),
            phases.map { it.phase },
        )
        assertTrue("vision phase must be flagged", phases[1].imageAttached)
        assertTrue(phases.drop(2).all { it.imageAttached })
    }
}
