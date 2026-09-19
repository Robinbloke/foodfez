package com.foodfez.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class OcrService(private val context: Context) {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun extractText(uri: Uri): String = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, uri)
        recognizer.process(image).await().text.orEmpty()
    }

    suspend fun extractText(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image).await().text.orEmpty()
    }

    suspend fun extractLines(uri: Uri): List<OcrLine> = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, uri)
        toOcrLines(recognizer.process(image).await(), image.height, image.width)
    }

    suspend fun extractLines(bitmap: Bitmap): List<OcrLine> = withContext(Dispatchers.IO) {
        val image = InputImage.fromBitmap(bitmap, 0)
        toOcrLines(recognizer.process(image).await(), image.height, image.width)
    }

    private fun toOcrLines(result: Text, imageHeight: Int, imageWidth: Int = 0): List<OcrLine> {
        val hImg = imageHeight.coerceAtLeast(1).toFloat()
        val wImg = when {
            imageWidth > 0 -> imageWidth.toFloat()
            else -> result.textBlocks
                .mapNotNull { it.boundingBox?.right }
                .maxOrNull()
                ?.toFloat()
                ?.coerceAtLeast(1f)
                ?: 1f
        }
        return result.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                val text = line.text?.trim().orEmpty()
                if (text.isEmpty()) return@mapNotNull null
                val height = (box.bottom - box.top).coerceAtLeast(1)
                val width = (box.right - box.left).coerceAtLeast(1)
                OcrLine(
                    text = text,
                    height = height,
                    width = width,
                    centerXNorm = ((box.left + box.right) / 2f) / wImg,
                    centerYNorm = ((box.top + box.bottom) / 2f) / hImg,
                    topNorm = box.top / hImg,
                    bottomNorm = box.bottom / hImg
                )
            }
        }
    }

    fun loadBitmap(uri: Uri): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = false
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }
}
