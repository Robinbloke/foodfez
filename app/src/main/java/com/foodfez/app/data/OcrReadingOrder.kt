package com.foodfez.app.data

import kotlin.math.abs

/**
 * Rebuilds a single [fullText] string from laid-out OCR lines.
 *
 * Cookbook pages are often two columns (ingredients left, method right).
 * ML Kit's flat `.text` interleaves wrapped lines across columns and breaks
 * the ingredients list. Reading each column top-to-bottom, left-to-right,
 * keeps ingredient blocks intact for [IngredientsParser].
 */
object OcrReadingOrder {

    fun toFullText(lines: List<OcrLine>): String {
        if (lines.isEmpty()) return ""
        val cleaned = lines.mapNotNull { line ->
            val t = line.text.replace('\u00a0', ' ').trim()
            if (t.isEmpty()) null else line.copy(text = t)
        }
        if (cleaned.isEmpty()) return ""

        val columns = splitColumns(cleaned)
        return columns.joinToString("\n\n") { col ->
            col.sortedWith(compareBy({ it.centerYNorm }, { it.centerXNorm }))
                .joinToString("\n") { it.text }
        }
    }

    /**
     * Split into vertical columns when there is a clear X gap; otherwise one column.
     * Columns are returned left-to-right.
     */
    fun splitColumns(lines: List<OcrLine>): List<List<OcrLine>> {
        if (lines.size < 4) return listOf(lines)

        val sortedX = lines.map { it.centerXNorm }.sorted()
        var bestIdx = -1
        var bestScore = 0f
        for (i in 0 until sortedX.lastIndex) {
            val gap = sortedX[i + 1] - sortedX[i]
            if (gap < 0.12f) continue
            val mid = (sortedX[i] + sortedX[i + 1]) / 2f
            // Prefer gutters near the page centre (typical two-column split).
            val centered = 1f - abs(mid - 0.5f).coerceIn(0f, 1f)
            val score = gap * (0.5f + 0.5f * centered)
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }
        if (bestIdx < 0) return listOf(lines)

        val cut = (sortedX[bestIdx] + sortedX[bestIdx + 1]) / 2f
        val left = lines.filter { it.centerXNorm < cut }
        val right = lines.filter { it.centerXNorm >= cut }
        if (left.isEmpty() || right.isEmpty()) return listOf(lines)

        // Ignore a tiny margin cluster mistaken for a column.
        val minShare = (lines.size * 0.12f).toInt().coerceAtLeast(2)
        if (left.size < minShare || right.size < minShare) {
            return listOf(lines)
        }

        return listOf(left, right)
    }
}
