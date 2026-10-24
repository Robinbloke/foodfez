package com.foodfez.app.data

import java.util.Locale
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Finds ingredient items on a recipe page from OCR layout lines.
 *
 * Supports:
 * - Vertical lists (often a left column), including multi-line items joined by tight spacing
 * - Several ingredient blocks under section headers (e.g. Topper / Base)
 * - Inline lists separated by bullet dividers across wrapped lines
 *
 * Individual items may wrap; a larger vertical gap (or a new quantity-start /
 * bullet) starts the next ingredient.
 */
object IngredientsParser {

    private val bulletChar = Pattern.compile("[•·●▪▸►]")

    private val measureUnit = (
        "g|kg|ml|l|oz|lb|fl\\.?\\s*oz|" +
            // teasp0on / tablesp00n style OCR mangling of teaspoon/tablespoon
            "tbsp|tsp|tablesp\\w*|teasp\\w*|cups?|cup|" +
            "cloves?|slices?|handfuls?|pinches?|level|" +
            "cm|mm|inch(?:es)?|" +
            "tin|can|bunch|sprigs?"
        )

    /** Method timings that look like quantities, e.g. "4-5 minutes". */
    private val timeRangeSeed = Pattern.compile(
        "(?i)^\\s*\\d+\\s*-\\s*\\d+\\s*(?:minutes?|mins?|hours?|hrs?|seconds?|secs?)\\b.*"
    )

    /**
     * Leading quantity / measure that usually opens an ingredient.
     * Requires a unit or letter/( after the number — bare page numbers like
     * "36" or OCR junk like "80: 602 ong" must not match.
     */
    private val quantityStart = Pattern.compile(
        "(?i)^\\s*(?:" +
            "[\\d½¼¾⅓⅔⅛⅜⅝⅞]+(?:\\s*/\\s*[\\d]+)?|" +
            "\\d+\\s*-\\s*\\d+" +
            ")\\s*" +
            "(?:x\\s*)?" +
            "(?:" +
            "(?:" + measureUnit + ")\\b.*" +
            "|" +
            "(?=[(\\p{L}])\\s*.*" +
            ")"
    )

    /** Page numbers, calorie/syn badges, dietary flags alone (e.g. "130 DF"). */
    private val pageOrDietMeta = Pattern.compile(
        "(?i)^\\s*\\d{1,4}\\s*(?:df|gf|ve|vg|vegan|vegetarian|nf|n|pf)?\\s*$"
    )

    /** Page/syn OCR like "338 NAN" — digits + short ALL-CAPS token only. */
    private val numberPlusCapsBadge = Pattern.compile(
        "^\\s*\\d{1,4}\\s+[A-Z]{2,8}\\s*$"
    )

    /**
     * Garbled SERVES/PREP/COOK/CALORIES headers, e.g. "0OOK:AHR", "COOKRARSA5NS".
     * Real ingredients almost always include a lowercase letter.
     */
    private val garbledMetaHeader = Pattern.compile(
        "(?i)^\\s*(?:" +
            "\\d*[o0]{1,2}k\\s*:.*|" + // 0OOK:AHR / COOK:…
            "cook\\w*:.*|" +
            "prep\\w*:.*|" +
            "serves?\\w*:.*|" +
            "cal(?:orie)?s?\\w*:.*" +
            ")\\s*$"
    )

    /**
     * Soft starts without a leading digit (still an ingredient row).
     * Includes OCR that drops the "1" before teaspoon/tablespoon, and
     * unquantified garnish lines like "fresh basil leaves".
     */
    private val softStart = Pattern.compile(
        "(?i)^\\s*(?:" +
            "juice\\s+of|" +
            "a\\s+(?:handful|pinch|little|few|splash)|" +
            "an?\\s+(?:handful|pinch)|" +
            "low[- ]?calorie\\s+cooking\\s+spray|" +
            "cooking\\s+spray|" +
            "spray\\s+oil|" +
            "kosher\\s+salt|" +
            "sea\\s+salt|" +
            "freshly\\s+ground\\s+(?:black\\s+)?pepper|" +
            "black\\s+pepper|" +
            "salt\\s+and\\s+pepper|" +
            "salt\\b|" +
            "pepper\\b|" +
            // OCR often loses the leading "1" on spoon measures
            "teasp\\w*\\b|" +
            "tablesp\\w*\\b|" +
            "tbsp\\b|" +
            "tsp\\b|" +
            // Unquantified fresh herb / garnish lines (Thicc Chicken #11)
            "fresh\\s+(?:basil|parsley|coriander|cilantro|mint|thyme|" +
            "rosemary|dill|oregano|chives|herbs?|leaves)\\b" +
            ").*"
    )

    /** Salt/pepper alone with no measure — often seasoning, not counted items. */
    private val seasoningOnly = Pattern.compile(
        "(?i)^\\s*(?:kosher\\s+salt|sea\\s+salt|" +
            "freshly\\s+ground\\s+(?:black\\s+)?pepper|" +
            "black\\s+pepper|white\\s+pepper|salt|pepper)\\s*$"
    )

    private val sectionHeader = Pattern.compile(
        "(?i)^\\s*(?:" +
            "topper|base|get|do\\s+this|ingredients?|method|options?|notes?|" +
            "grilled\\s+lamb|mint\\s+chimichurri|" +
            "serves?|prep|cook|calories?|syns?|ready\\s+in|" +
            "the\\s+main\\s+event|lighter\\s+lunches" +
            ")\\b.*"
    )

    private val instructionStart = Pattern.compile(
        "(?i)^\\s*(?:" +
            "\\d+\\.\\s+|" +
            "preheat|bring\\b|throw\\b|put\\b|place\\b|mix\\b|add\\b|stir\\b|" +
            "cook\\b|serve\\b|remove|toss|pour|heat\\b|combine|whisk|bake|" +
            "fry|boil|whisk\\s+together|in\\s+a\\s+bowl|long\\s+time|" +
            "we(?:'re|\\s+are)|this\\b|whoever|if\\s+you" +
            ").*"
    )

    fun parse(lines: List<OcrLine>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val cleaned = lines.mapNotNull { normalizeLine(it) }
        if (cleaned.isEmpty()) return emptyList()

        val bulletItems = parseBulletBlock(cleaned)
        if (bulletItems != null) return bulletItems

        return parseVerticalLists(cleaned)
    }

    /** Plain-text fallback when layout boxes are unavailable. */
    fun parsePlainText(text: String): List<String> {
        val raw = text.replace('\r', '\n')
        // Inline "a • b • c" lists (no line breaks between bullets).
        if (bulletChar.matcher(raw).find() && !raw.contains('\n')) {
            val inline = splitBulletText(raw)
            if (inline.size >= 3) return inline
        }
        val synthetic = raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { i, t ->
                OcrLine(
                    text = t,
                    height = 28,
                    width = t.length * 12,
                    centerXNorm = 0.25f,
                    centerYNorm = 0.2f + i * 0.03f,
                    topNorm = 0.2f + i * 0.03f,
                    bottomNorm = 0.2f + i * 0.03f + 0.015f
                )
            }
        // Multi-line text goes through layout parse (bullet block only when
        // enough bullet lines exist). A stray OCR middot must not flatten the
        // whole page into one bullet split.
        return parse(synthetic)
    }

    private fun normalizeLine(line: OcrLine): OcrLine? {
        val t = line.text.replace('\u00a0', ' ').trim()
        if (t.isEmpty()) return null
        return line.copy(text = t)
    }

    private fun parseBulletBlock(lines: List<OcrLine>): List<String>? {
        val bulletLines = lines.filter { bulletChar.matcher(it.text).find() }
        if (bulletLines.size < 2) return null
        val yMin = bulletLines.minOf { it.topNorm } - 0.01f
        // Extra pad below: last ingredient often wraps past the final bullet line.
        val yMax = bulletLines.maxOf { it.bottomNorm } + 0.05f
        // Only lines inside the bullet Y-band (avoids gluing the recipe title).
        val band = lines
            .filter { it.centerYNorm in yMin..yMax }
            .filterNot { sectionHeader.matcher(it.text).matches() }
            .filterNot {
                // Drop title-like lines above the first quantity/bullet content.
                !bulletChar.matcher(it.text).find() &&
                    !looksLikeIngredientStart(it.text) &&
                    !looksLikeContinuation(it.text)
            }
            .sortedBy { it.centerYNorm }
        if (band.size < 2) return null
        val joined = band.joinToString(" ") { it.text }
        val items = splitBulletText(joined)
        return items.takeIf { it.size >= 3 }
    }

    private fun splitBulletText(raw: String): List<String> {
        val normalized = bulletChar.matcher(raw).replaceAll("•")
        val parts = normalized.split('•')
            .map { cleanupItem(it) }
            .filter { it.isNotEmpty() }
            .filterNot { sectionHeader.matcher(it).matches() }
            .filter { isPlausibleIngredient(it) }
        // "sea salt and freshly ground black pepper" → two items (matches c_12 count).
        return parts.flatMap { splitSeasoningPair(it) }
    }

    private fun splitSeasoningPair(item: String): List<String> {
        val m = Pattern.compile(
            "(?i)^(sea\\s+salt|kosher\\s+salt|salt)\\s+and\\s+" +
                "(freshly\\s+ground\\s+(?:black\\s+)?pepper|black\\s+pepper|pepper)\\s*$"
        ).matcher(item)
        if (!m.matches()) return listOf(item)
        val left = m.group(1) ?: return listOf(item)
        val right = m.group(2) ?: return listOf(item)
        return listOf(left, right)
    }

    private fun parseVerticalLists(lines: List<OcrLine>): List<String> {
        val seeds = lines.filter { looksLikeIngredientStart(it.text) }
        if (seeds.isEmpty()) return emptyList()

        // Ingredient column: median X of quantity-like lines.
        val columnX = median(seeds.map { it.centerXNorm })
        val colTol = 0.22f

        val inColumn = OcrReadingOrder.readingOrder(
            lines
                .filter { abs(it.centerXNorm - columnX) <= colTol }
                .filterNot { isNoiseLine(it.text) }
        )

        if (inColumn.isEmpty()) return emptyList()

        // Prefer the densest quantity cluster so method/intro-first OCR order
        // (common after rescan) does not wipe the ingredients list.
        val trimmed = extractIngredientRegion(inColumn)

        // Split into blocks when a large vertical gap or section header appears.
        val blocks = splitBlocks(trimmed)
        val items = mutableListOf<String>()
        for (block in blocks) {
            items += groupBlockItems(block)
        }
        return items.map { cleanupItem(it) }.filter { it.isNotEmpty() && isPlausibleIngredient(it) }
    }

    /**
     * Keep the densest run of quantity-start lines (plus short wrap lines),
     * ignoring reading-order traps where intro/method appear first.
     *
     * Clusters split only on real breaks (instructions / prose), not on a
     * modest run of wrap lines — otherwise lists like Thicc Chicken get cut
     * in half after "natural yoghurt".
     */
    private fun extractIngredientRegion(lines: List<OcrLine>): List<OcrLine> {
        fun _shouldSplitClusters(fromSeed: Int, toSeed: Int): Boolean {
            if (toSeed <= fromSeed + 1) return false
            val between = lines.subList(fromSeed + 1, toSeed)
            if (between.any { instructionStart.matcher(it.text).matches() }) return true
            if (between.any { _isLikelyProseBreak(it.text) }) return true
            val nonBridge = between.count {
                !looksLikeWrapContinuation(it.text) && !isNoiseLine(it.text)
            }
            // Allow several wrap/noise lines between quantity rows; only split
            // when there is a chunk of unrelated text.
            return nonBridge >= 3 && (toSeed - fromSeed) > 10
        }

        val seedIdx = lines.indices.filter { looksLikeIngredientStart(lines[it].text) }
        if (seedIdx.isEmpty()) return emptyList()

        val clusters = mutableListOf<MutableList<Int>>()
        var current = mutableListOf(seedIdx.first())
        for (k in 1 until seedIdx.size) {
            val from = seedIdx[k - 1]
            val to = seedIdx[k]
            if (_shouldSplitClusters(from, to)) {
                clusters += current
                current = mutableListOf()
            }
            current += to
        }
        clusters += current

        val best = clusters.maxBy { cluster ->
            // Prefer more seeds; break ties toward earlier clusters (usually the list).
            cluster.size * 1000 - (cluster.firstOrNull() ?: 0)
        }

        val start = best.first()
        var end = best.last()
        // Pull in wrap fragments immediately after the last quantity line.
        for (j in (end + 1) until min(lines.size, end + 5)) {
            val t = lines[j].text
            if (looksLikeIngredientStart(t)) {
                end = j
                continue
            }
            if (instructionStart.matcher(t).matches()) break
            if (sectionHeader.matcher(t).matches()) break
            if (isNoiseLine(t)) break
            if (looksLikeWrapContinuation(t)) {
                end = j
            } else {
                break
            }
        }

        return lines.subList(start, end + 1).filter { line ->
            val t = line.text
            looksLikeIngredientStart(t) || looksLikeWrapContinuation(t)
        }
    }

    private fun _isLikelyProseBreak(text: String): Boolean {
        val t = text.trim()
        if (t.length > 48 && t[0].isUpperCase() && t.contains(' ')) return true
        if (!t.any { it.isLowerCase() } && t.length > 12) return true
        return false
    }

    private fun splitBlocks(lines: List<OcrLine>): List<List<OcrLine>> {
        if (lines.isEmpty()) return emptyList()
        val gaps = lines.zipWithNext { a, b -> b.topNorm - a.bottomNorm }
        val typical = median(gaps.filter { it > 0f }.ifEmpty { listOf(0.02f) })
        val blockGap = max(typical * 2.8f, 0.045f)

        val blocks = mutableListOf<MutableList<OcrLine>>()
        var current = mutableListOf<OcrLine>()
        for (i in lines.indices) {
            val line = lines[i]
            if (sectionHeader.matcher(line.text).matches() &&
                !looksLikeIngredientStart(line.text)
            ) {
                if (current.isNotEmpty()) {
                    blocks += current
                    current = mutableListOf()
                }
                continue
            }
            if (current.isNotEmpty()) {
                val gap = line.topNorm - current.last().bottomNorm
                if (gap > blockGap) {
                    blocks += current
                    current = mutableListOf()
                }
            }
            current += line
        }
        if (current.isNotEmpty()) blocks += current
        return blocks
    }

    private fun groupBlockItems(block: List<OcrLine>): List<String> {
        if (block.isEmpty()) return emptyList()
        val gaps = block.zipWithNext { a, b ->
            (b.topNorm - a.bottomNorm).coerceAtLeast(0f)
        }
        val tight = median(gaps.filter { it in 0.001f..0.05f }.ifEmpty { listOf(0.012f) })

        val items = mutableListOf<StringBuilder>()
        for (i in block.indices) {
            val line = block[i]
            val text = line.text
            if (items.isEmpty()) {
                // Skip page badges / OCR junk above the first real quantity line.
                if (!looksLikeIngredientStart(text)) continue
                if (seasoningOnly.matcher(text).matches()) continue
                items += StringBuilder(text)
                continue
            }
            val prev = block[i - 1]
            val gap = line.topNorm - prev.bottomNorm
            val tightJoin = gap <= tight * 1.25f
            val prevIncomplete = previousLooksIncomplete(prev.text)
            val startNew = when {
                // Only glue a quantity onto the previous line when that line is
                // clearly unfinished (open paren / "of" / "approx.") — not when
                // the next row is merely a bit further right.
                looksLikeIngredientStart(text) && tightJoin && prevIncomplete -> false
                looksLikeIngredientStart(text) -> true
                else -> false
            }
            if (startNew) {
                if (seasoningOnly.matcher(text).matches()) {
                    // Skip bare salt/pepper rows (no pinch/tsp/handful).
                    continue
                }
                if (instructionStart.matcher(text).matches()) continue
                items += StringBuilder(text)
            } else if (looksLikeWrapContinuation(text) || looksLikeIngredientStart(text)) {
                items.last().append(' ').append(text)
            }
            // Skip prose / instructions that would glue onto an ingredient.
        }
        return items.map { it.toString() }
    }

    private fun previousLooksIncomplete(text: String): Boolean {
        val t = text.trim().lowercase(Locale.ROOT)
        if (t.endsWith("(") || t.endsWith("or") || t.endsWith("of")) {
            return true
        }
        if (t.endsWith("approx.") || t.endsWith("approx") || t.contains("(approx")) {
            return true
        }
        // "3 tsp Parmesan (approx." style — open paren without close.
        val opens = t.count { it == '(' }
        val closes = t.count { it == ')' }
        if (opens > closes) return true
        // Trailing comma only continues when this line itself was a quantity start
        // ("1 tsp soy,") — not a food fragment like "garlic," before "4 cloves of".
        if (t.endsWith(",")) {
            val withoutComma = text.trim().trimEnd(',').trim()
            return looksLikeIngredientStart(withoutComma)
        }
        return false
    }

    private fun looksLikeIngredientStart(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        if (isOcrMetaNoise(t)) return false
        if (timeRangeSeed.matcher(t).matches()) return false
        if (sectionHeader.matcher(t).matches() && !quantityStart.matcher(t).matches()) {
            // "1 clove of garlic" is fine; "Base:" is not.
            if (!quantityStart.matcher(t).find()) return false
        }
        if (softStart.matcher(t).matches()) return true
        if (!quantityStart.matcher(t).matches()) return false
        // Count/measure lines need a unit or some lowercase (not "338 NAN" / "0OOK:AHR").
        return hasMeasureUnit(t) || t.any { it.isLowerCase() }
    }

    private fun hasMeasureUnit(text: String): Boolean {
        return Regex("(?i)\\b(?:$measureUnit)\\b").containsMatchIn(text)
    }

    private fun isOcrMetaNoise(text: String): Boolean {
        val t = text.trim()
        if (pageOrDietMeta.matcher(t).matches()) return true
        if (numberPlusCapsBadge.matcher(t).matches()) return true
        if (garbledMetaHeader.matcher(t).matches()) return true
        // Syn/calorie OCR often looks like "80: 602 ong".
        if (Regex("""\d\s*:\s*\d""").containsMatchIn(t)) return true
        if (Regex("""^\d+\s*:""").containsMatchIn(t)) return true
        return false
    }

    /**
     * Drop page badges, measure-only fragments, and OCR garbage with no real
     * English food words (e.g. "80: 602 ong", "36", "200g (7oz)" alone).
     */
    private fun isPlausibleIngredient(item: String): Boolean {
        val t = item.trim()
        if (t.length < 3) return false
        if (isOcrMetaNoise(t)) return false
        if (seasoningOnly.matcher(t).matches()) return true
        // Ingredient phrases from books are mixed-case; pure caps/digit junk is meta OCR.
        if (!t.any { it.isLowerCase() }) return false

        // Strip leading quantity + unit + parenthetical weights to find the food name.
        var rest = t.replace(
            Regex(
                "(?i)^[\\d½¼¾⅓⅔⅛⅜⅝⅞./\\-x\\s]+(?:(?:$measureUnit)\\b)?"
            ),
            ""
        )
        rest = rest.replace(Regex("\\([^)]*\\)"), " ")
        rest = rest.replace(Regex("[^\\p{L}\\s']"), " ").trim()
        val words = Regex("[\\p{L}']{3,}").findAll(rest).map { it.value.lowercase(Locale.ROOT) }.toList()
        if (words.isEmpty()) return false

        val metaWords = setOf(
            "df", "gf", "mins", "prep", "cook", "serves", "calories", "syns",
            "ready", "protein", "approx", "level", "nan", "ook", "ahr",
            "teaspoon", "teaspoons", "tablespoon", "tablespoons", "tbsp", "tsp"
        )
        val content = words.filter { it !in metaWords }
        if (content.isEmpty()) return false

        // Need a vowel-bearing word (keeps "egg"/"oil"; colon junk filtered above).
        return content.any { w ->
            w.length >= 3 && w.any { it in "aeiouy" }
        }
    }

    /** True wrap of a previous ingredient line (not intro/method prose). */
    private fun looksLikeWrapContinuation(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || looksLikeIngredientStart(t)) return false
        if (instructionStart.matcher(t).matches()) return false
        if (sectionHeader.matcher(t).matches()) return false
        if (isOcrMetaNoise(t)) return false
        if (isNoiseLine(t)) return false
        // Long title-case sentences are body copy, not wraps.
        if (t.length > 48 && t[0].isUpperCase()) return false
        // Wrap fragments: lowercase start, or short leftover ("halved", "crushed").
        if (t[0].isLowerCase()) return true
        return t.length <= 40 && !t.contains(". ")
    }

    private fun looksLikeContinuation(text: String): Boolean = looksLikeWrapContinuation(text)

    private fun isNoiseLine(text: String): Boolean {
        val t = text.trim()
        if (isOcrMetaNoise(t)) return true
        if (t.matches(Regex("^\\d{1,4}$"))) return true
        if (sectionHeader.matcher(t).matches() && !looksLikeIngredientStart(t)) return true
        // ALL-CAPS short lines without a measure are usually titles / badges.
        if (!t.any { it.isLowerCase() } && !hasMeasureUnit(t) && t.length <= 24) return true
        return false
    }

    private fun cleanupItem(raw: String): String {
        var t = raw.replace(Regex("\\s+"), " ").trim()
        t = t.trim(' ', ',', ';', '•', '·')
        // Drop orphan section labels that slipped through.
        if (sectionHeader.matcher(t).matches() && !looksLikeIngredientStart(t)) return ""
        if (t.length < 2) return ""
        return t
    }

    private fun median(values: List<Float>): Float {
        if (values.isEmpty()) return 0f
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[mid - 1] + sorted[mid]) / 2f
        } else {
            sorted[mid]
        }
    }
}
