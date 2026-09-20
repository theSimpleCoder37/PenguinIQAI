package com.penguiniq.ai.net

import java.io.File
import java.io.InputStream

/*
 * Phase 9 — Image pipeline helpers (pure Kotlin, JVM-testable).
 *
 * Flow: AttachImage (internal file, <=1280px JPEG q80 from ImageStore) ->
 * bounded byte read -> mime sniff (JPEG/PNG only) -> ONE Gemini vision
 * analysis call per request -> short description text -> retrieval query
 * composition + `user_image_description` variable. Raw image bytes NEVER go
 * into generation, logs, Room, Supabase, or Firebase — only the in-flight
 * vision request and the existing local attachment file.
 *
 * Retrieval query rule (deliberately simple until the Phase 12 perf/parity
 * review): userText wins whenever non-blank; the description is used only
 * for image-only sends. Compound "text + described image" embeddings are
 * avoided to keep retrieval deterministic.
 */

/** Vision input bound (ImageStore output is far smaller in practice). */
const val MAX_IMAGE_BYTES = 3 * 1024 * 1024

/** Vision description output cap (truncate, never malformed). */
const val MAX_DESCRIPTION_CHARS = 4000

/** Fixed app-side analysis instruction (prompt assets untouched). */
const val VISION_ANALYSIS_INSTRUCTION =
    "Read this textbook page/photo. Output: (1) any printed/handwritten question text exactly, " +
        "(2) a short factual description of diagrams/labels/values. Plain text only."

/** Capability string used in UnsupportedProviderCapability for vision. */
const val VISION_CAPABILITY = "vision"

/** Bounded attachment read outcome. */
sealed interface ImageBytes {
    data class Ok(val bytes: ByteArray, val mimeType: String) : ImageBytes
    data object TooLarge : ImageBytes
    data object Unreadable : ImageBytes
    data object UnsupportedType : ImageBytes
}

/** Sniffs JPEG/PNG magic bytes; null for anything else (e.g. HEIC fallback copies). */
fun detectImageMime(bytes: ByteArray): String? {
    if (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) {
        return "image/jpeg"
    }
    if (bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
    ) {
        return "image/png"
    }
    return null
}

/** Reads an attachment file with the 3MB bound + mime sniff. Never throws. */
fun readAttachmentBytes(filePath: String, maxBytes: Int = MAX_IMAGE_BYTES): ImageBytes {
    val file = try {
        File(filePath)
    } catch (e: Exception) {
        return ImageBytes.Unreadable
    }
    if (!file.isFile || !file.canRead()) return ImageBytes.Unreadable
    if (file.length() > maxBytes) return ImageBytes.TooLarge
    val bytes = try {
        file.readBytes()
    } catch (e: Exception) {
        return ImageBytes.Unreadable
    }
    if (bytes.isEmpty()) return ImageBytes.Unreadable
    if (bytes.size > maxBytes) return ImageBytes.TooLarge
    val mime = detectImageMime(bytes) ?: return ImageBytes.UnsupportedType
    return ImageBytes.Ok(bytes, mime)
}

/**
 * Effective retrieval query for one (parsed) question next to an image
 * description. Non-blank user text always wins; image-only sends retrieve
 * with the description itself.
 */
fun composeRetrievalQuery(userText: String, description: String?): String =
    if (userText.isNotBlank()) userText else (description ?: "")

/**
 * JPEG EXIF orientation as clockwise degrees (0/90/180/270; 0 when absent
 * or unparseable). Reads segment-by-segment and stops early, so large
 * images never load fully. Pure Kotlin — no Android/ExifInterface needed.
 */
fun parseExifOrientation(input: InputStream, maxScanBytes: Int = 262_144): Int {
    fun readN(n: Int): ByteArray? {
        val buf = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = try {
                input.read(buf, off, n - off)
            } catch (e: Exception) {
                return null
            }
            if (r < 0) return null
            off += r
        }
        return buf
    }
    var scanned = 0
    val soi = readN(2) ?: return 0
    scanned += 2
    if (soi[0] != 0xFF.toByte() || soi[1] != 0xD8.toByte()) return 0
    while (scanned < maxScanBytes) {
        val prefix = readN(2) ?: return 0
        scanned += 2
        if (prefix[0] != 0xFF.toByte()) return 0
        val marker = prefix[1].toInt() and 0xFF
        if (marker == 0xD8 || marker == 0xD9) continue // SOI/TEM-equivalent padding
        if (marker == 0xDA) return 0 // SOS: image data starts, EXIF would precede it
        if (marker == 0x01 || (marker in 0xD0..0xD7)) continue // standalone markers
        val lenBytes = readN(2) ?: return 0
        scanned += 2
        val length = ((lenBytes[0].toInt() and 0xFF) shl 8) or (lenBytes[1].toInt() and 0xFF)
        if (length < 2) return 0
        val payload = length - 2
        if (marker == 0xE1 && payload >= 6) {
            val head = readN(6) ?: return 0
            scanned += 6
            val rest = payload - 6
            if (head[0] == 'E'.code.toByte() && head[1] == 'x'.code.toByte() &&
                head[2] == 'i'.code.toByte() && head[3] == 'f'.code.toByte()
            ) {
                val tiff = readN(minOf(rest, maxScanBytes - scanned)) ?: return 0
                return orientationFromTiff(tiff)
            }
            var skipped = 0
            while (skipped < rest) {
                val s = try {
                    input.skip((rest - skipped).toLong())
                } catch (e: Exception) {
                    return 0
                }
                if (s <= 0) return 0
                skipped += s.toInt()
            }
            scanned += rest
        } else {
            var skipped = 0
            while (skipped < payload) {
                if (scanned + (payload - skipped) > maxScanBytes) return 0
                val s = try {
                    input.skip((payload - skipped).toLong())
                } catch (e: Exception) {
                    return 0
                }
                if (s <= 0) return 0
                skipped += s.toInt()
            }
            scanned += payload
        }
    }
    return 0
}

private fun orientationFromTiff(tiff: ByteArray): Int {
    if (tiff.size < 8) return 0
    val little = when {
        tiff[0] == 'I'.code.toByte() && tiff[1] == 'I'.code.toByte() -> true
        tiff[0] == 'M'.code.toByte() && tiff[1] == 'M'.code.toByte() -> false
        else -> return 0
    }
    fun u16(off: Int): Int {
        if (off + 1 >= tiff.size) return -1
        val a = tiff[off].toInt() and 0xFF
        val b = tiff[off + 1].toInt() and 0xFF
        return if (little) a or (b shl 8) else (a shl 8) or b
    }
    fun u32(off: Int): Long {
        if (off + 3 >= tiff.size) return -1
        val b = (0..3).map { tiff[off + it].toInt() and 0xFF }
        return if (little) {
            b[0].toLong() or (b[1].toLong() shl 8) or (b[2].toLong() shl 16) or (b[3].toLong() shl 24)
        } else {
            (b[0].toLong() shl 24) or (b[1].toLong() shl 16) or (b[2].toLong() shl 8) or b[3].toLong()
        }
    }
    val ifdOff = u32(4).toInt()
    if (ifdOff < 0 || ifdOff + 1 >= tiff.size) return 0
    val count = u16(ifdOff)
    if (count < 0) return 0
    for (i in 0 until count) {
        val entry = ifdOff + 2 + i * 12
        if (entry + 11 >= tiff.size) break
        if (u16(entry) != 0x0112) continue // Orientation tag
        // SHORT values sit in the first 2 bytes of the value field either way.
        return when (u16(entry + 8)) {
            3 -> 180
            6 -> 90
            8 -> 270
            else -> 0
        }
    }
    return 0
}
