package com.takeyourpill.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max

/**
 * Persists medication photos locally inside private app storage (`filesDir/med_images/`)
 * downscaled to compact JPEGs (~30-50 KB) so medications display 100% offline.
 */
object ImageStorageManager {

    private const val DIR_NAME = "med_images"
    private const val MAX_DIM_PX = 512
    private const val JPEG_QUALITY = 84

    fun saveFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                saveFromBytes(context, stream.readBytes())
            }
        }.getOrNull()
    }

    fun saveFromStream(context: Context, inputStream: InputStream): String? {
        return runCatching {
            inputStream.use { saveFromBytes(context, it.readBytes()) }
        }.getOrNull()
    }

    fun saveFromBytes(context: Context, rawBytes: ByteArray): String? {
        if (rawBytes.isEmpty()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val srcMax = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (srcMax / sampleSize > MAX_DIM_PX * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return null

            val scaled = downscaleIfNeeded(decoded, MAX_DIM_PX)
            try {
                val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
                val outFile = File(dir, "med_${System.currentTimeMillis()}_${rawBytes.size}.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                }
                outFile.absolutePath
            } finally {
                if (scaled !== decoded) {
                    decoded.recycle()
                }
                scaled.recycle()
            }
        }.getOrNull()
    }

    fun loadBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim || w <= 0 || h <= 0) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
