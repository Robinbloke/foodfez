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
            orderColumn(col).joinToString("\n") { it.text }
        }
    }

    /** Leftmost column lines in reading order — usually the ingredients list. */
    fun ingredientColumnLines(lines: List<OcrLine>): List<OcrLine> {
        val cleaned = lines.mapNotNull { line ->
            val t = line.text.replace('\u00a0', ' ').trim()
            if (t.isEmpty()) null else line.copy(text = t)
        }
        if (cleaned.isEmpty()) return emptyList()
        return orderColumn(splitColumns(cleaned).first())
    }

    /**
     * Top-to-bottom, and left-to-right within a visually overlapping row.
     * ML Kit often emits wrap fragments out of order (e.g. "garlic," before
     * "4 cloves of" on the same baseline).
     */
    fun readingOrder(lines: List<OcrLine>): List<OcrLine> = orderColumn(lines)

    private fun orderColumn(col: List<OcrLine>): List<OcrLine> {
        if (col.isEmpty()) return col
        val byTop = col.sortedWith(compareBy({ it.topNorm }, { it.centerXNorm }))
        val rows = mutableListOf<MutableList<OcrLine>>()
        for (line in byTop) {
            val row = rows.lastOrNull()
            if (row != null && overlapsRow(row, line)) {
                row += line
            } else {
                rows += mutableListOf(line)
            }
        }
        return rows.flatMap { row -> row.sortedBy { it.centerXNorm } }
    }

    private fun overlapsRow(row: List<OcrLine>, line: OcrLine): Boolean {
        val rowTop = row.minOf { it.topNorm }
        val rowBottom = row.maxOf { it.bottomNorm }
        val overlap = minOf(rowBottom, line.bottomNorm) - maxOf(rowTop, line.topNorm)
        if (overlap <= 0f) return false
        val lineH = (line.bottomNorm - line.topNorm).coerceAtLeast(0.004f)
        val rowH = row.map { (it.bottomNorm - it.topNorm).coerceAtLeast(0.004f) }.average().toFloat()
        return overlap > minOf(lineH, rowH) * 0.35f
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
