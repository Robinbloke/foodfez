package com.foodfez.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Downscales source covers and food-list thumbnails for storage size.
 * Recipe page images used for OCR stay full resolution under recipes/.
 */
object ThumbnailImageStore {
    const val MAX_EDGE_PX = 512
    const val JPEG_QUALITY = 85

    fun copyUriToJpeg(context: Context, uri: Uri, outFile: File) {
        outFile.parentFile?.mkdirs()
        val bitmap = decodeBitmap(context, uri)
            ?: error("Could not read picture")
        writeScaledJpeg(bitmap, outFile)
    }

    fun writeScaledJpeg(bitmap: Bitmap, outFile: File) {
        outFile.parentFile?.mkdirs()
        val scaled = scaleToMaxEdge(bitmap, MAX_EDGE_PX)
        try {
            FileOutputStream(outFile).use { output ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                    error("Could not compress picture")
                }
            }
        } finally {
            if (scaled !== bitmap && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
        require(outFile.exists() && outFile.length() > 0L) {
            "Picture was not saved"
        }
    }

    fun scaleToMaxEdge(bitmap: Bitmap, maxEdge: Int = MAX_EDGE_PX): Bitmap {
        val (nw, nh) = targetSize(bitmap.width, bitmap.height, maxEdge)
        if (nw == bitmap.width && nh == bitmap.height) return bitmap
        return Bitmap.createScaledBitmap(bitmap, nw, nh, true)
    }

    /** Pure size math for tests. */
    fun targetSize(width: Int, height: Int, maxEdge: Int = MAX_EDGE_PX): Pair<Int, Int> {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return w to h
        val scale = maxEdge.toFloat() / longest.toFloat()
        return (w * scale).roundToInt().coerceAtLeast(1) to
            (h * scale).roundToInt().coerceAtLeast(1)
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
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
}

/** Shared helper used by repository when persisting source covers. */
object SourceImageStore {
    fun copyUriToJpeg(context: Context, uri: Uri, outFile: File) {
        ThumbnailImageStore.copyUriToJpeg(context, uri, outFile)
    }
}
