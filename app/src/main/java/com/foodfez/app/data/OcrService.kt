package com.foodfez.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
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
        recognizeText(bitmap)
    }

    suspend fun extractLines(uri: Uri): List<OcrLine> = withContext(Dispatchers.IO) {
        // Load via bitmap so height/width are always known (needed for title scoring).
        recognizeLines(loadBitmap(uri))
    }

    suspend fun extractLines(bitmap: Bitmap): List<OcrLine> = withContext(Dispatchers.IO) {
        recognizeLines(bitmap)
    }

    /**
     * Page number from margin bands. Upright full-page OCR plus left/right
     * 20% side bands re-OCR'd at -90° and 270° for sideways spine text.
     */
    suspend fun detectPageNumber(uri: Uri): String = detectPageNumber(loadBitmap(uri))

    suspend fun detectPageNumber(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val upright = recognizeLines(bitmap)
        val sidePass = mutableListOf<OcrLine>()
        val marginPx = (bitmap.width * PageNumberParser.MARGIN)
            .toInt()
            .coerceIn(1, bitmap.width / 2)
        val bands = listOf(
            PageNumberParser.Side.LEFT to cropBand(bitmap, 0, marginPx),
            PageNumberParser.Side.RIGHT to cropBand(
                bitmap,
                (bitmap.width - marginPx).coerceAtLeast(0),
                bitmap.width
            )
        )
        // -90 and 270 are equivalent clockwise; also try 90 for the opposite spine.
        val rotations = floatArrayOf(-90f, 270f, 90f)
        for ((side, band) in bands) {
            val seen = HashSet<Int>()
            for (degrees in rotations) {
                val key = ((degrees % 360f) + 360f).toInt() % 360
                if (!seen.add(key)) continue
                val rotated = rotateBitmap(band, degrees)
                val lines = recognizeLines(rotated)
                sidePass += PageNumberParser.asSidePassLines(lines, side)
            }
        }
        PageNumberParser.parseWithSidePasses(upright, sidePass)
    }

    private suspend fun recognizeText(bitmap: Bitmap): String {
        val image = InputImage.fromBitmap(bitmap, 0)
        return recognizer.process(image).await().text.orEmpty()
    }

    private suspend fun recognizeLines(bitmap: Bitmap): List<OcrLine> {
        val image = InputImage.fromBitmap(bitmap, 0)
        return toOcrLines(recognizer.process(image).await(), image.height, image.width)
    }

    private fun cropBand(bitmap: Bitmap, left: Int, right: Int): Bitmap {
        val l = left.coerceIn(0, bitmap.width - 1)
        val r = right.coerceIn(l + 1, bitmap.width)
        return Bitmap.createBitmap(bitmap, l, 0, r - l, bitmap.height)
    }

    private fun rotateBitmap(src: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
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
                val text = line.text.trim()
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
