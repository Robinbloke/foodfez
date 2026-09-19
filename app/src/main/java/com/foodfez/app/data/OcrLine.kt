package com.foodfez.app.data

/**
 * One OCR text line with layout metrics from ML Kit (or test fixtures).
 * Coordinates are in image pixels; [centerYNorm] / [centerXNorm] are 0..1.
 */
data class OcrLine(
    val text: String,
    val height: Int,
    val width: Int,
    val centerXNorm: Float,
    val centerYNorm: Float,
    val topNorm: Float = centerYNorm,
    val bottomNorm: Float = centerYNorm
)
