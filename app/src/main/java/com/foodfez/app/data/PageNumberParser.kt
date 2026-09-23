package com.foodfez.app.data

import java.util.regex.Pattern

/**
 * Finds a cookbook page number from OCR lines with layout.
 *
 * Searches the header, footer, and left/right outer 20% bands for a number
 * that stands alone (or leads a margin line such as "232 | brand" /
 * "111 • Section").
 */
object PageNumberParser {

    const val MARGIN = 0.20f

    private val alone = Pattern.compile("^\\s*(\\d{1,4})\\s*$")
    private val leadingSep = Pattern.compile(
        "^\\s*(\\d{1,4})\\s*[|•·\\-–—]\\s*\\S+"
    )
    private val leadingWords = Pattern.compile(
        "^\\s*(\\d{1,4})\\s+[A-Za-z\\u00C0-\\u024F]"
    )

    fun parse(lines: List<OcrLine>): String {
        val best = candidates(lines).maxByOrNull { score(it) } ?: return ""
        return best.number
    }

    /**
     * Combine upright full-page OCR with side-band rotation passes.
     * [sidePassLines] should already be tagged into side/corner zones
     * (see [asSidePassLines]).
     */
    fun parseWithSidePasses(
        upright: List<OcrLine>,
        sidePassLines: List<OcrLine>
    ): String {
        val all = candidates(upright) + candidates(sidePassLines).map {
            it.copy(fromSideRotation = true)
        }
        if (all.isEmpty()) return ""
        return all.maxBy { score(it) }.number
    }

    /**
     * Relocate OCR lines from a rotated left/right margin crop into the
     * original page's side band so zone scoring still applies.
     */
    fun asSidePassLines(lines: List<OcrLine>, side: Side): List<OcrLine> {
        val x = when (side) {
            Side.LEFT -> 0.08f
            Side.RIGHT -> 0.92f
        }
        return lines.map { line ->
            // Keep relative vertical order from the rotated crop as a y hint.
            val y = line.centerYNorm.coerceIn(0.05f, 0.95f)
            line.copy(
                centerXNorm = x,
                centerYNorm = y,
                topNorm = (y - 0.02f).coerceAtLeast(0f),
                bottomNorm = (y + 0.02f).coerceAtMost(1f)
            )
        }
    }

    enum class Side { LEFT, RIGHT }

    private data class Extracted(val number: String, val kind: Kind)
    private enum class Kind { ALONE, SEP, LEAD }
    private enum class Zone {
        HEADER, FOOTER, LEFT, RIGHT, CORNER_FOOTER, CORNER_HEADER
    }

    private data class Candidate(
        val number: String,
        val kind: Kind,
        val zone: Zone,
        val line: OcrLine,
        val fromSideRotation: Boolean = false
    )

    private fun candidates(lines: List<OcrLine>): List<Candidate> {
        return lines.mapNotNull { line ->
            val extracted = extractNumber(line.text) ?: return@mapNotNull null
            val zone = zoneOf(line) ?: return@mapNotNull null
            Candidate(
                number = extracted.number,
                kind = extracted.kind,
                zone = zone,
                line = line
            )
        }
    }

    private fun extractNumber(raw: String): Extracted? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        alone.matcher(text).let { m ->
            if (m.matches()) return Extracted(checkNotNull(m.group(1)), Kind.ALONE)
        }
        leadingSep.matcher(text).let { m ->
            if (m.find()) return Extracted(checkNotNull(m.group(1)), Kind.SEP)
        }
        leadingWords.matcher(text).let { m ->
            if (m.find()) return Extracted(checkNotNull(m.group(1)), Kind.LEAD)
        }
        return null
    }

    private fun zoneOf(line: OcrLine): Zone? {
        val inHeader = line.topNorm <= MARGIN || line.centerYNorm <= MARGIN
        val inFooter = line.bottomNorm >= 1f - MARGIN || line.centerYNorm >= 1f - MARGIN
        val inLeft = line.centerXNorm <= MARGIN
        val inRight = line.centerXNorm >= 1f - MARGIN
        if (!inHeader && !inFooter && !inLeft && !inRight) return null
        return when {
            inFooter && (inLeft || inRight) -> Zone.CORNER_FOOTER
            inHeader && (inLeft || inRight) -> Zone.CORNER_HEADER
            inFooter -> Zone.FOOTER
            inHeader -> Zone.HEADER
            inLeft -> Zone.LEFT
            else -> Zone.RIGHT
        }
    }

    private fun score(c: Candidate): Float {
        var s = 0f
        s += when (c.kind) {
            Kind.ALONE -> 40f
            Kind.SEP -> 36f
            Kind.LEAD -> 22f
        }
        s += when (c.zone) {
            Zone.CORNER_FOOTER -> 45f
            Zone.FOOTER -> 30f
            Zone.CORNER_HEADER -> 28f
            Zone.HEADER -> 16f
            Zone.LEFT, Zone.RIGHT -> 14f
        }
        s += when (c.number.length) {
            2, 3 -> 18f
            4 -> 10f
            1 -> -22f
            else -> 0f
        }
        if (c.line.centerYNorm >= 0.88f) s += 12f
        if (c.line.centerYNorm >= 0.94f) s += 8f
        if (c.fromSideRotation) s += 10f
        if (c.number.length == 1 && c.line.height < 12) s -= 15f
        return s
    }
}
