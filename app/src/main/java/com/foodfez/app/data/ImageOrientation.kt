package com.foodfez.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

enum class ImageRotationMode(val id: String, val label: String) {
    NONE("none", "No rotation"),
    ALWAYS_PORTRAIT("always_portrait", "Always Portrait"),
    ALWAYS_LANDSCAPE("always_landscape", "Always Landscape");

    companion object {
        fun fromId(id: String?): ImageRotationMode =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: ALWAYS_PORTRAIT
    }
}

/**
 * Capture orientation helpers: auto-fit portrait/landscape after camera,
 * and 90° clockwise rewrites for the rotate control.
 */
object ImageOrientation {
    private const val JPEG_QUALITY = 92

    fun applyCaptureMode(bitmap: Bitmap, mode: ImageRotationMode): Bitmap {
        if (!needsOrient(bitmap.width, bitmap.height, mode)) return bitmap
        return rotateClockwise90(bitmap)
    }

    /** Pure size check for capture auto-orient (unit-testable). */
    fun needsOrient(width: Int, height: Int, mode: ImageRotationMode): Boolean {
        return when (mode) {
            ImageRotationMode.NONE -> false
            ImageRotationMode.ALWAYS_PORTRAIT -> width > height
            ImageRotationMode.ALWAYS_LANDSCAPE -> height > width
        }
    }

    /** Decode [uri], apply [mode], write a cache JPEG, return its content URI. */
    fun applyCaptureMode(context: Context, uri: Uri, mode: ImageRotationMode): Uri {
        if (mode == ImageRotationMode.NONE) return uri
        val bitmap = decodeBitmap(context, uri) ?: return uri
        val oriented = applyCaptureMode(bitmap, mode)
        if (oriented === bitmap) return uri
        return try {
            writeCacheJpeg(context, oriented)
        } finally {
            if (oriented !== bitmap && !oriented.isRecycled) oriented.recycle()
        }
    }

    fun rotateClockwise90(bitmap: Bitmap): Bitmap {
        val matrix = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** Decode [uri], rotate 90° CW, write a cache JPEG, return its content URI. */
    fun rotateClockwise90(context: Context, uri: Uri): Uri {
        val bitmap = decodeBitmap(context, uri) ?: return uri
        val rotated = rotateClockwise90(bitmap)
        return try {
            writeCacheJpeg(context, rotated)
        } finally {
            if (rotated !== bitmap && !rotated.isRecycled) rotated.recycle()
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    fun writeCacheJpeg(context: Context, bitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, "camera").also { it.mkdirs() }
        val file = File(dir, "orient_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                error("Could not write rotated picture")
            }
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.isMutableRequired = false
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        }.getOrNull()
    }

    fun decodeBitmap(file: File): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.isMutableRequired = false
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                android.graphics.BitmapFactory.decodeFile(file.absolutePath)
            }
        }.getOrNull()
    }

    /** Rotate an on-disk JPEG 90° CW into a new cache content URI. */
    fun rotateClockwise90(context: Context, file: File): Uri {
        val bitmap = decodeBitmap(file) ?: error("Could not read picture")
        val rotated = rotateClockwise90(bitmap)
        return try {
            writeCacheJpeg(context, rotated)
        } finally {
            if (rotated !== bitmap && !rotated.isRecycled) rotated.recycle()
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }
}
