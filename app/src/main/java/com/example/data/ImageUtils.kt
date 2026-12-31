package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageUtils {
    private const val MAX_DIM = 360
    private const val MAX_BASE64_LEN = 320_000

    fun bitmapToCompressedBase64(bitmap: Bitmap, mirrorHorizontally: Boolean = false): String {
        val processed = if (mirrorHorizontally) {
            val matrix = Matrix().apply { preScale(-1f, 1f) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else bitmap

        val maxSide = max(processed.width, processed.height)
        val scale = if (maxSide > MAX_DIM) MAX_DIM.toFloat() / maxSide else 1f
        val targetW = (processed.width * scale).toInt().coerceAtLeast(1)
        val targetH = (processed.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(processed, targetW, targetH, true)
        } else processed

        var quality = 72
        var encoded: String
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            quality -= 12
        } while (encoded.length > MAX_BASE64_LEN && quality >= 24)
        return encoded
    }

    fun uriToCompressedBase64(context: Context, uri: Uri): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            bitmapToCompressedBase64(bitmap, mirrorHorizontally = false)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}
