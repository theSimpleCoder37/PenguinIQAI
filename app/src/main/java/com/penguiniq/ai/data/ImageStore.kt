package com.penguiniq.ai.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import com.penguiniq.ai.net.parseExifOrientation
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ImageStore — image copy and downscale pipeline (Phase 7).
 *
 * - Bound storage: max dimension 1280px
 * - Output: JPEG at quality 80
 * - Fallback: plain byte copy for non-decodable formats (HEIC, etc.)
 */
object ImageStore {
    const val MAX_DIMENSION = 1280
    const val JPEG_QUALITY = 80

    /** F-04: hard cap shared with the prompt/image validation boundary. */
    internal const val MAX_ATTACHMENT_BYTES = 3L * 1024 * 1024

    /** Calculate inSampleSize for BitmapFactory.Options to achieve maxDim limit. */
    fun calcInSampleSize(srcW: Int, srcH: Int, maxDim: Int = MAX_DIMENSION): Int {
        var sample = 1
        val longest = maxOf(srcW, srcH)
        while (longest / sample > maxDim) {
            sample *= 2
        }
        return sample
    }

    /**
     * Copy and downscale image from URI to internal attachments folder.
     * Returns AttachImage or null.
     *
     * F-04: decoding, EXIF/bitmap work, compression, and file I/O all run on
     * Dispatchers.IO. The non-decodable fallback is hard-capped before the
     * whole source can fill internal storage, and every partial file is
     * deleted on failure.
     */
    suspend fun copyImageToInternal(context: Context, uri: Uri): AttachImage? =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            var target: java.io.File? = null
            try {
                // 1. Extract display name
                val name = queryDisplayName(context, uri) ?: "attached-image"
                val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val file = java.io.File(context.filesDir, "attachments/$safe-${System.currentTimeMillis()}")
                target = file
                file.parentFile?.mkdirs()

                // 2. Decode bounds to get dimensions
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, options)
                }

                val srcW = options.outWidth
                val srcH = options.outHeight

                // 3. Decode with sample size if image is large
                val sampleSize = if (srcW > MAX_DIMENSION || srcH > MAX_DIMENSION) {
                    calcInSampleSize(srcW, srcH, MAX_DIMENSION)
                } else {
                    1
                }

                val bitmap: Bitmap? = resolver.openInputStream(uri)?.use { input ->
                    val decoded = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeStream(input, null, decoded)
                }

                if (bitmap != null) {
                    // Phase 9: honor EXIF orientation (camera photos are often
                    // stored rotated). The sampled bitmap is rotated in place;
                    // only this working copy is ever retained.
                    val upright = applyOrientation(bitmap, exifDegrees(resolver, uri))
                    file.outputStream().use { output ->
                        upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                    }
                    if (upright !== bitmap) bitmap.recycle()
                    upright.recycle()
                } else {
                    // 4. Fallback: capped byte copy for non-decodable formats.
                    val copied = resolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output ->
                            copyAtMost(input, output, MAX_ATTACHMENT_BYTES)
                        }
                    } ?: false
                    if (!copied) {
                        file.delete()
                        return@withContext null
                    }
                }

                if (file.length() > MAX_ATTACHMENT_BYTES) {
                    file.delete()
                    return@withContext null
                }
                AttachImage(name = name, uri = file.absolutePath)
            } catch (e: kotlinx.coroutines.CancellationException) {
                target?.delete()
                throw e
            } catch (e: Exception) {
                target?.delete()
                null
            }
        }

    /** F-04: bounded stream copy. Returns false as soon as [maxBytes] is exceeded. */
    internal fun copyAtMost(input: InputStream, output: OutputStream, maxBytes: Long): Boolean {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return true
            total += read
            if (total > maxBytes) return false
            output.write(buffer, 0, read)
        }
    }

    /** EXIF orientation in degrees (0 when absent/unreadable). Separate stream. */
    fun exifDegrees(resolver: android.content.ContentResolver, uri: Uri): Int {
        return try {
            resolver.openInputStream(uri)?.use { parseExifOrientation(it) } ?: 0
        } catch (e: Exception) {
            0
        }
    }

    /** Returns an upright bitmap, recycling nothing (caller owns both). */
    fun applyOrientation(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees != 90 && degrees != 180 && degrees != 270) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /**
     * Phase 26: Boot-time garbage collection for orphaned images.
     * When a session is deleted, we keep the image file for a while to
     * support "Undo" (restoring the session). This function is called
     * at app boot to safely clean up files that are no longer referenced
     * by any message.
     */
    fun cleanUpOrphanedAttachments(context: Context, activeUris: Set<String>) {
        try {
            val attachmentsDir = java.io.File(context.filesDir, "attachments")
            if (!attachmentsDir.exists()) return
            val files = attachmentsDir.listFiles() ?: return
            for (file in files) {
                if (!activeUris.contains(file.absolutePath)) {
                    // F-05: deleted filenames stay out of logs.
                    file.delete()
                }
            }
        } catch (e: Exception) {
            // F-05: exception text can embed a path/URI; no logging here.
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }
}
