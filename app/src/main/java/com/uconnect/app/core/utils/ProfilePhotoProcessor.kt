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

data class ProcessedProfilePhoto(
    val bytes: ByteArray,
    val mimeType: String,
    val extension: String
)

object ProfilePhotoProcessor {

    private const val MAX_SIZE = 2 * 1024 * 1024
    private const val MAX_DIMENSION = 2048
    private const val MIN_DIMENSION = 320

    fun process(
        resolver: ContentResolver,
        uri: Uri
    ): ProcessedProfilePhoto {
        val mimeType = resolver.getType(uri)
            ?.lowercase()
            ?: throw IllegalArgumentException("Format foto tidak diketahui.")

        require(
            mimeType in setOf(
                "image/jpeg",
                "image/jpg",
                "image/png",
                "image/webp"
            )
        ) {
            "Format foto harus JPEG, PNG, atau WebP."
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
                "Gagal membaca gambar: ${e.message ?: "format tidak didukung"}",
                e
            )
        } ?: throw IllegalArgumentException("Foto tidak dapat dibaca.")

        var workingBitmap: Bitmap? = null

        try {
            // Batasi dimensi juga untuk hasil decode Android versi lama.
            val scale = minOf(
                1f,
                MAX_DIMENSION.toFloat() /
                    maxOf(decoded.width, decoded.height)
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

            // JPEG tidak mendukung transparansi. Gunakan latar putih.
            workingBitmap = Bitmap.createBitmap(
                scaled.width,
                scaled.height,
                Bitmap.Config.ARGB_8888
            )

            Canvas(workingBitmap!!).apply {
                drawColor(Color.WHITE)
                drawBitmap(
                    scaled,
                    0f,
                    0f,
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
            }

            if (scaled !== decoded) scaled.recycle()

            var current = workingBitmap!!
            var result: ByteArray? = null

            while (true) {
                // Turunkan kualitas secara bertahap.
                for (quality in listOf(90, 80, 70, 60, 50)) {
                    val output = ByteArrayOutputStream()
                    val compressed = current.compress(
                        Bitmap.CompressFormat.JPEG,
                        quality,
                        output
                    )

                    require(compressed) {
                        "Gagal mengubah foto menjadi JPEG."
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

                require(
                    minOf(nextWidth, nextHeight) >= MIN_DIMENSION
                ) {
                    "Foto tidak dapat dikompres hingga maksimal 2 MiB."
                }

                val smaller = Bitmap.createScaledBitmap(
                    current,
                    nextWidth,
                    nextHeight,
                    true
                )

                if (smaller !== current) current.recycle()
                current = smaller
                workingBitmap = current
            }

            return ProcessedProfilePhoto(
                bytes = result!!,
                mimeType = "image/jpeg",
                extension = "jpg"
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
        } ?: throw IllegalArgumentException("Stream foto tidak dapat dibuka.")

        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "File gambar tidak valid."
        }

        var sampleSize = 1
        while (
            maxOf(bounds.outWidth, bounds.outHeight) / sampleSize >
            MAX_DIMENSION
        ) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        return resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw IllegalArgumentException("Gagal mendekode foto.")
    }
}
