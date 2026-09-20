package com.penguiniq.ai.net

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.coroutineContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder

/*
 * Phase 5 — Supabase read-only client (UI-free, JVM-pure).
 *
 * Anon key only: service_role/SUPABASE_SERVICE_KEY is rejected at
 * construction and must never reach this layer. The client exposes GET
 * table reads and the match_units() RPC POST — there is deliberately NO
 * insert/update/delete/upsert path, so the Android production path cannot
 * write. (Pinned by unit test + static check.)
 *
 * Status mapping: 401 -> Unauthorized (bad key), 403 -> SupabaseRlsDenied
 * (RLS policy rejection is the only anon 403 source), 404 ->
 * MalformedResponse (wrong table/RPC = schema mismatch, never silent),
 * 429 -> RateLimited, 5xx/timeout -> single pre-completion retry via the
 * caller, never after rows stream.
 */

const val SUPABASE_PROVIDER_ID = "supabase"

/** Public connection values. Blank URL/key means unconfigured: zero requests. */
data class SupabaseConfig(
    val url: String,
    val anonKey: String,
) {
    val isConfigured: Boolean
        get() = url.isNotBlank() && anonKey.isNotBlank()
}

fun supabaseConfigFromBuild(): SupabaseConfig = SupabaseConfig(
    url = com.penguiniq.ai.BuildConfig.SUPABASE_URL.trim(),
    anonKey = com.penguiniq.ai.BuildConfig.SUPABASE_ANON_KEY.trim(),
)

/** One chapters-table row (live catalog). */
data class ChapterRow(
    val classNumber: Int,
    val subjectCode: String,
    val chapterNo: Int,
    val chapterTitle: String,
    val unitCount: Int,
)

/** One match_units() RPC row (exactly the 8 deployed fields). */
data class RpcUnitRow(
    val id: String,
    val displayText: String,
    val unitTitle: String,
    val sectionPath: String,
    val pageStart: Int?,
    val pageEnd: Int?,
    val unitType: String,
    val similarity: Double,
)

/** One units-table row with Exercise Maker source metadata. */
data class ExerciseUnitRow(
    val id: String,
    val chapterNo: Int?,
    val sectionNo: String?,
    val sectionTitle: String?,
    val sectionOrdinal: Int,
    val unitTitle: String,
    val sectionPath: String,
    val pageStart: Int?,
    val pageEnd: Int?,
    val unitType: String,
    val noteRole: String?,
    val hasFormula: Boolean,
    val hasDerivation: Boolean,
    val hasDefinition: Boolean,
    val hasNumbers: Boolean,
    val isTheorem: Boolean,
    val refFigures: List<String>,
    val eqNumbers: List<String>,
    val displayText: String,
)

private val rpcJson = Json { ignoreUnknownKeys = true; isLenient = false; encodeDefaults = true }

class SupabaseClient(
    private val calls: Call.Factory = PenguinHttp.client,
    private val config: SupabaseConfig,
    private val providerId: String = SUPABASE_PROVIDER_ID,
) {
    private fun requireConfigured(requestId: String?) {
        if (!config.isConfigured) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "supabase not configured"))
        }
        if (!isValidProviderUrl(config.url)) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "supabase url is not valid https"))
        }
    }

    private fun headers(): Map<String, String> = mapOf(
        "apikey" to config.anonKey,
        "Authorization" to "Bearer ${config.anonKey}",
        "Accept" to "application/json",
    )

    private suspend fun get(path: String, requestId: String?): ByteArray {
        requireConfigured(requestId)
        val request = Request.Builder().url(config.url.trimEnd('/') + path).apply {
            headers().forEach { (name, value) -> header(name, value) }
        }.get().build()
        return execute(request, requestId)
    }

    private suspend fun postRpc(function: String, bodyJson: String, requestId: String?): ByteArray {
        requireConfigured(requestId)
        val request = Request.Builder().url(config.url.trimEnd('/') + "/rest/v1/rpc/" + function).apply {
            headers().forEach { (name, value) -> header(name, value) }
            header("Content-Type", "application/json")
        }.post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
        return execute(request, requestId)
    }

    private sealed interface ReadOutcome {
        data class Ok(val bytes: ByteArray) : ReadOutcome
        data class Threw(val error: Throwable) : ReadOutcome
    }

    private suspend fun execute(request: Request, requestId: String?): ByteArray {
        // The call is created outside so the cancel path below can abort it.
        // Awaiting the IO child throws immediately on cancel (unlike
        // withContext, which would wait for the blocked read), so the abort
        // below always runs: no join() hang, no leaked socket. The child is
        // total, so fast failures can never escape as uncaught worker errors.
        val call = calls.newCall(request)
        val reader = CoroutineScope(coroutineContext).async(Dispatchers.IO) {
            try {
                val response = suspendCancellableCall(call)
                try {
                    val status = response.code
                    if (status !in 200..299) {
                        val headers = mapOf("retry-after" to (response.header("Retry-After") ?: ""))
                        throw BridgedFailure(supabaseFailure(status, headers, requestId))
                    }
                    ReadOutcome.Ok(readCapped(response, requestId, providerId))
                } finally {
                    response.close()
                }
            } catch (e: Throwable) {
                ReadOutcome.Threw(e)
            }
        }
        try {
            when (val outcome = reader.await()) {
                is ReadOutcome.Ok -> return outcome.bytes
                is ReadOutcome.Threw -> throw outcome.error
            }
        } catch (e: CancellationException) {
            try {
                call.cancel()
            } catch (cancelError: Exception) {
                // Best-effort; the orphaned read ends on the abort.
            }
            reader.cancel()
            throw e
        }
    }

    private suspend fun suspendCancellableCall(call: Call): Response =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation {
                try {
                    call.cancel()
                } catch (e: Exception) {
                    // Best-effort abort while suspended for headers.
                }
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isCancelled) {
                        cont.cancel(CancellationException("cancelled", e))
                    } else {
                        cont.resumeWith(Result.failure(e))
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    cont.resumeWith(Result.success(response))
                }
            })
        }

    private fun supabaseFailure(
        status: Int,
        headers: Map<String, String>,
        requestId: String?,
    ): NetworkFailure = when (status) {
        401 -> NetworkFailure.Unauthorized(requestId, providerId = providerId)
        403 -> NetworkFailure.SupabaseRlsDenied(requestId, providerId = providerId)
        404 -> NetworkFailure.MalformedResponse(requestId, providerId = providerId)
        else -> failureForStatus(status, headers, requestId, providerId)
    }

    /** Live catalog for one class. Used for chapter resolution, never invented. */
    suspend fun readChapters(classNumber: Int, requestId: String? = null): List<ChapterRow> {
        val bytes = get(
            "/rest/v1/chapters?select=class,subject_code,chapter_no,chapter_title,n_units" +
                "&class=eq.$classNumber&order=subject_code,chapter_no&limit=100",
            requestId,
        )
        val rows = decodeRows(bytes, requestId)
        return rows.mapNotNull { row ->
            val chapterNo = row.intOrNull("chapter_no") ?: return@mapNotNull null
            val subjectCode = row.stringOrEmpty("subject_code").ifEmpty { return@mapNotNull null }
            ChapterRow(
                classNumber = row.intOrNull("class") ?: classNumber,
                subjectCode = subjectCode,
                chapterNo = chapterNo,
                chapterTitle = row.stringOrEmpty("chapter_title"),
                unitCount = row.intOrNull("n_units") ?: 0,
            )
        }
    }

    /**
     * Vector candidate generation. filter_chapter is ALWAYS null here: the
     * selected chapter is a local ranking boost, never a hard RPC filter.
     */
    suspend fun matchUnits(
        embedding: List<Float>,
        classNumber: Int,
        subjectCode: String,
        matchCount: Int,
        requestId: String? = null,
    ): List<RpcUnitRow> {
        val body = buildJsonObject {
            putJsonArray("query_embedding") {
                embedding.forEach { add(JsonPrimitive(it)) }
            }
            put("filter_class", classNumber)
            put("filter_subject", subjectCode)
            put("filter_chapter", JsonNull)
            put("match_count", matchCount)
        }.toString()
        val bytes = postRpc("match_units", body, requestId)
        return decodeRows(bytes, requestId).map { row ->
            RpcUnitRow(
                id = row.stringOrEmpty("id"),
                displayText = row.stringOrEmpty("display_text"),
                unitTitle = row.stringOrEmpty("unit_title"),
                sectionPath = row.stringOrEmpty("section_path"),
                pageStart = row.intOrNull("page_start"),
                pageEnd = row.intOrNull("page_end"),
                unitType = row.stringOrEmpty("unit_type").ifEmpty { "concept" },
                similarity = row.doubleOrNull("similarity") ?: 0.0,
            )
        }
    }

    /**
     * Chapter-scoped unit read for Exercise Maker source selection. No
     * embedding column is selected: vectors would bloat a mobile response.
     */
    suspend fun readChapterUnits(
        classNumber: Int,
        subjectCode: String,
        chapterNo: Int,
        eligibleTypes: List<String>,
        requestId: String? = null,
    ): List<ExerciseUnitRow> {
        val columns = listOf(
            "id", "chapter_no", "section_no", "section_title", "section_ordinal",
            "unit_title", "section_path", "page_start", "page_end", "unit_type",
            "note_role", "has_formula", "has_derivation", "has_definition",
            "has_numbers", "is_theorem", "ref_figures", "eq_numbers", "display_text",
        ).joinToString(",")
        val types = eligibleTypes.joinToString(",") { encode(it) }
        val bytes = get(
            "/rest/v1/units?select=$columns&class=eq.$classNumber" +
                "&subject_code=eq.${encode(subjectCode)}&chapter_no=eq.$chapterNo" +
                "&unit_type=in.($types)&order=section_ordinal,id&limit=500",
            requestId,
        )
        return decodeRows(bytes, requestId).map { row ->
            ExerciseUnitRow(
                id = row.stringOrEmpty("id"),
                chapterNo = row.intOrNull("chapter_no"),
                sectionNo = row.stringOrNull("section_no"),
                sectionTitle = row.stringOrNull("section_title"),
                sectionOrdinal = row.intOrNull("section_ordinal") ?: 0,
                unitTitle = row.stringOrEmpty("unit_title"),
                sectionPath = row.stringOrEmpty("section_path"),
                pageStart = row.intOrNull("page_start"),
                pageEnd = row.intOrNull("page_end"),
                unitType = row.stringOrEmpty("unit_type").ifEmpty { "concept" },
                noteRole = row.stringOrNull("note_role"),
                hasFormula = row.boolOrNull("has_formula") == true,
                hasDerivation = row.boolOrNull("has_derivation") == true,
                hasDefinition = row.boolOrNull("has_definition") == true,
                hasNumbers = row.boolOrNull("has_numbers") == true,
                isTheorem = row.boolOrNull("is_theorem") == true,
                refFigures = row.stringList("ref_figures"),
                eqNumbers = row.stringList("eq_numbers"),
                displayText = row.stringOrEmpty("display_text"),
            )
        }
    }

    private fun decodeRows(bytes: ByteArray, requestId: String?): List<JsonObject> {
        val array: JsonArray = try {
            rpcJson.parseToJsonElement(bytes.decodeToString()).jsonArray
        } catch (e: Exception) {
            throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
        }
        return array.map {
            try {
                it.jsonObject
            } catch (e: Exception) {
                throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
            }
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun JsonObject.stringOrEmpty(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.intOrNull(key: String): Int? = try {
        (this[key] as? JsonPrimitive)?.content?.toDouble()?.toInt()
    } catch (e: Exception) {
        null
    }

    private fun JsonObject.doubleOrNull(key: String): Double? = try {
        (this[key] as? JsonPrimitive)?.content?.toDouble()
    } catch (e: Exception) {
        null
    }

    private fun JsonObject.boolOrNull(key: String): Boolean? = try {
        (this[key] as? JsonPrimitive)?.booleanOrNull
    } catch (e: Exception) {
        null
    }

    private fun JsonObject.stringList(key: String): List<String> = try {
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }.orEmpty()
    } catch (e: Exception) {
        emptyList()
    }
}
