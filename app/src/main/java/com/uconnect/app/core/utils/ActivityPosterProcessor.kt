package com.uconnect.app.core.utils

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream

data class ProcessedActivityPoster(
    val bytes: ByteArray,
    val mimeType: String,
    val extension: String,
    val width: Int,
    val height: Int
)

/**
 * Memproses poster kegiatan secara proporsional (tanpa crop paksa) agar rasio asli
 * (16:9, 4:3, 1:1, atau potret A4) tetap utuh, dengan sisi terpanjang maks 1280px
 * dan ukuran hasil JPEG <= 2 MiB.
 */
object ActivityPosterProcessor {

    private const val MAX_SIZE = 2 * 1024 * 1024
    private const val MAX_DIMENSION = 1280
    private const val MIN_DIMENSION = 320

    fun process(
        resolver: ContentResolver,
        uri: Uri
    ): ProcessedActivityPoster {
        val mimeType = resolver.getType(uri)
            ?.lowercase()
            ?: throw IllegalArgumentException("Format poster tidak diketahui.")

        require(
            mimeType in setOf(
                "image/jpeg",
                "image/jpg",
                "image/png",
                "image/webp"
            )
        ) {
            "Format poster harus JPEG, PNG, atau WebP."
        }

        val decoded = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val width = info.size.width
                    val height = info.size.height
                    val scale = minOf(
                        1f,
                        MAX_DIMENSION.toFloat() / maxOf(width, height)
                    )
                    decoder.setTargetSize(
                        (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1)
                    )
                    decoder.isMutableRequired = true
                }
            } else {
                decodeLegacy(resolver, uri)
            }
        } catch (e: Exception) {
            throw IllegalArgumentException(
                "Gagal membaca gambar poster: ${e.message ?: "format tidak didukung"}",
                e
            )
        } ?: throw IllegalArgumentException("Gambar poster tidak dapat dibaca.")

        var workingBitmap: Bitmap? = null

        try {
            val scale = minOf(
                1f,
                MAX_DIMENSION.toFloat() / maxOf(decoded.width, decoded.height)
            )
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val initialCanvasBitmap = Bitmap.createBitmap(
                scaled.width,
                scaled.height,
                Bitmap.Config.ARGB_8888
            )
            workingBitmap = initialCanvasBitmap
            Canvas(initialCanvasBitmap).apply {
                drawColor(Color.WHITE)
                drawBitmap(scaled, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            }

            if (scaled !== decoded) scaled.recycle()

            var current = initialCanvasBitmap
            var result: ByteArray? = null

            while (true) {
                for (quality in listOf(88, 78, 68, 58, 48)) {
                    val output = ByteArrayOutputStream()
                    val compressed = current.compress(
                        Bitmap.CompressFormat.JPEG,
                        quality,
                        output
                    )
                    require(compressed) {
                        "Gagal mengonversi poster menjadi JPEG."
                    }
                    val bytes = output.toByteArray()
                    if (bytes.isNotEmpty() && bytes.size <= MAX_SIZE) {
                        result = bytes
                        break
                    }
                }

                if (result != null) break

                val nextWidth = (current.width * 0.8f).toInt()
                val nextHeight = (current.height * 0.8f).toInt()
                require(minOf(nextWidth, nextHeight) >= MIN_DIMENSION) {
                    "Poster tidak dapat dikompres hingga maksimal 2 MiB."
                }
                val smaller = Bitmap.createScaledBitmap(current, nextWidth, nextHeight, true)
                if (smaller !== current) current.recycle()
                current = smaller
                workingBitmap = current
            }

            return ProcessedActivityPoster(
                bytes = requireNotNull(result),
                mimeType = "image/jpeg",
                extension = "jpg",
                width = current.width,
                height = current.height
            )
        } finally {
            workingBitmap?.takeIf { !it.isRecycled }?.recycle()
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    private fun decodeLegacy(
        resolver: ContentResolver,
        uri: Uri
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: throw IllegalArgumentException("Stream gambar tidak dapat dibuka.")

        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "File gambar tidak valid."
        }

        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_DIMENSION) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        return resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw IllegalArgumentException("Gagal mendekode gambar poster.")
    }
}
