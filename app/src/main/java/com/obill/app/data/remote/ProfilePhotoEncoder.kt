package com.obill.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class EncodedProfilePhoto(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String,
)

/**
 * Siapkan foto profil untuk upload multipart: JPEG, maks sisi ~1600px, maks 5 MB.
 * URI content disalin ke cache dulu agar aman dari one-shot / scoped storage.
 */
object ProfilePhotoEncoder {
    private const val MaxBytes = 5 * 1024 * 1024
    private const val MaxEdgePx = 1600

    fun encode(context: Context, uri: Uri): EncodedProfilePhoto {
        val app = context.applicationContext
        val cached = copyUriToCache(app, uri)
        try {
            val bitmap = decodeBitmap(app, cached)
                ?: error("Gagal memuat foto.")
            val scaled = scaleDown(bitmap, MaxEdgePx)
            if (scaled !== bitmap) bitmap.recycle()
            try {
                val jpeg = compressUnderLimit(scaled, MaxBytes)
                return EncodedProfilePhoto(
                    bytes = jpeg,
                    fileName = "profile_${System.currentTimeMillis()}.jpg",
                    mimeType = "image/jpeg",
                )
            } finally {
                scaled.recycle()
            }
        } finally {
            cached.delete()
        }
    }

    private fun copyUriToCache(context: Context, uri: Uri): File {
        val out = File(context.cacheDir, "profile_pick_${System.currentTimeMillis()}.img")
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Tidak dapat membaca file foto. Coba pilih ulang dari Galeri.")
        input.use { src ->
            FileOutputStream(out).use { dst -> src.copyTo(dst) }
        }
        if (!out.exists() || out.length() <= 0L) {
            out.delete()
            error("Tidak dapat membaca file foto. Coba pilih ulang dari Galeri.")
        }
        return out
    }

    private fun decodeBitmap(context: Context, file: File): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            runCatching {
                val source = ImageDecoder.createSource(file)
                return ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            // Fallback: coba lewat ContentResolver jika path gagal (jarang untuk cache file)
            context.contentResolver.openInputStream(Uri.fromFile(file))?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = sampleSizeFor(bounds.outWidth, bounds.outHeight, MaxEdgePx)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun sampleSizeFor(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= maxEdge || h / 2 >= maxEdge) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun scaleDown(source: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxEdge) return source
        val scale = maxEdge.toFloat() / longest.toFloat()
        val w = (source.width * scale).roundToInt().coerceAtLeast(1)
        val h = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun compressUnderLimit(bitmap: Bitmap, maxBytes: Int): ByteArray {
        val software = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        } else {
            bitmap
        }
        try {
            var quality = 90
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                if (!software.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                    error("Gagal mengompres foto.")
                }
                bytes = out.toByteArray()
                if (bytes.size <= maxBytes || quality <= 40) break
                quality -= 10
            } while (true)
            if (bytes.size > maxBytes) {
                error("Ukuran foto melebihi 5 MB. Pilih foto yang lebih kecil.")
            }
            return bytes
        } finally {
            if (software !== bitmap) software.recycle()
        }
    }
}
