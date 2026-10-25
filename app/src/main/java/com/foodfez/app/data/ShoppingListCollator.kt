package com.foodfez.app.data

import java.util.Locale
import kotlin.math.abs

/**
 * Merges ingredient lines from several recipes into a shopping list,
 * combining matching items (e.g. two "1 chicken breast" → "2 chicken breasts").
 */
object ShoppingListCollator {

    data class Item(
        /** Stable id for checkbox persistence. */
        val key: String,
        val label: String
    )

    private data class Parsed(
        val quantity: Double,
        val unit: String,
        val nameKey: String,
        val nameDisplay: String
    )

    private val leadingQty = Regex(
        """(?i)^\s*(""" +
            """\d+(?:[./]\d+)?|""" +
            """[½¼¾⅓⅔⅛⅜⅝⅞]""" +
            """)\s*"""
    )

    private val unitToken = Regex(
        """(?i)^(g|kg|ml|l|oz|lb|fl\.?\s*oz|tbsp|tsp|tablespoons?|teaspoons?|""" +
            """cups?|cloves?|slices?|handfuls?|pinches?|cm|mm|inches?|tin|can|bunch|sprigs?)\b\s*"""
    )

    fun collate(ingredientLines: List<String>): List<Item> {
        if (ingredientLines.isEmpty()) return emptyList()
        val buckets = linkedMapOf<String, MutableList<Parsed>>()
        for (raw in ingredientLines) {
            val parsed = parse(raw) ?: continue
            val key = mergeKey(parsed)
            buckets.getOrPut(key) { mutableListOf() }.add(parsed)
        }
        return buckets.map { (key, parts) ->
            val totalQty = parts.sumOf { it.quantity }
            val unit = parts.first().unit
            val nameDisplay = parts.first().nameDisplay
            Item(key = key, label = format(totalQty, unit, nameDisplay))
        }
    }

    fun collateRecipes(recipes: List<Recipe>): List<Item> {
        val lines = recipes.flatMap { it.ingredientLines() }
        return collate(lines)
    }

    private fun mergeKey(p: Parsed): String =
        "${p.unit}|${p.nameKey}"

    private fun parse(raw: String): Parsed? {
        var rest = raw.replace('\u00a0', ' ').trim()
        if (rest.isEmpty()) return null

        var qty = 1.0
        val qtyMatch = leadingQty.find(rest)
        if (qtyMatch != null) {
            qty = parseQuantity(qtyMatch.groupValues[1]) ?: 1.0
            rest = rest.substring(qtyMatch.range.last + 1).trim()
        }

        var unit = ""
        val unitMatch = unitToken.find(rest)
        if (unitMatch != null) {
            unit = normalizeUnit(unitMatch.groupValues[1])
            rest = rest.substring(unitMatch.range.last + 1).trim()
        }

        // Drop leading "of " after "4 cloves of garlic"
        if (rest.startsWith("of ", ignoreCase = true)) {
            rest = rest.substring(3).trim()
        }

        rest = rest.trim(',', ' ', ';')
        if (rest.isEmpty()) return null

        val nameKey = singularize(normalizeName(rest))
        if (nameKey.isEmpty()) return null
        return Parsed(
            quantity = qty,
            unit = unit,
            nameKey = nameKey,
            nameDisplay = rest
        )
    }

    private fun parseQuantity(token: String): Double? {
        val t = token.trim()
        return when (t) {
            "½" -> 0.5
            "¼" -> 0.25
            "¾" -> 0.75
            "⅓" -> 1.0 / 3.0
            "⅔" -> 2.0 / 3.0
            "⅛" -> 0.125
            "⅜" -> 0.375
            "⅝" -> 0.625
            "⅞" -> 0.875
            else -> {
                if (t.contains('/')) {
                    val parts = t.split('/', limit = 2)
                    val a = parts[0].toDoubleOrNull() ?: return null
                    val b = parts.getOrNull(1)?.toDoubleOrNull() ?: return null
                    if (b == 0.0) null else a / b
                } else {
                    t.toDoubleOrNull()
                }
            }
        }
    }

    private fun normalizeUnit(unit: String): String {
        val u = unit.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
        return when {
            u.startsWith("fl") -> "fl oz"
            u.startsWith("tablespoon") || u == "tbsp" -> "tbsp"
            u.startsWith("teaspoon") || u == "tsp" -> "tsp"
            u.startsWith("cup") -> "cup"
            u.startsWith("clove") -> "clove"
            u.startsWith("slice") -> "slice"
            u.startsWith("handful") -> "handful"
            u.startsWith("pinch") -> "pinch"
            u.startsWith("inch") -> "inch"
            u.startsWith("sprig") -> "sprig"
            else -> u
        }
    }

    private fun normalizeName(name: String): String =
        name.lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun singularize(name: String): String {
        val n = name.trim()
        if (n.length < 3) return n
        return when {
            n.endsWith("ies") && n.length > 4 -> n.dropLast(3) + "y"
            n.endsWith("oes") && n.length > 4 -> n.dropLast(2) // tomatoes → tomato
            n.endsWith("ches") || n.endsWith("shes") || n.endsWith("xes") -> n.dropLast(2)
            n.endsWith("sses") -> n.dropLast(2)
            n.endsWith("s") && !n.endsWith("ss") && !n.endsWith("us") && !n.endsWith("is") ->
                n.dropLast(1)
            else -> n
        }
    }

    private fun pluralize(name: String): String {
        val n = name.trim()
        if (n.isEmpty()) return n
        val lower = n.lowercase(Locale.ROOT)
        if (lower.endsWith("s") && !lower.endsWith("ss") && !lower.endsWith("us")) {
            return n // already plural-ish
        }
        return when {
            lower.endsWith("y") && lower.length > 1 &&
                lower[lower.length - 2] !in "aeiou" -> n.dropLast(1) + "ies"
            lower.endsWith("o") || lower.endsWith("ch") || lower.endsWith("sh") ||
                lower.endsWith("x") || lower.endsWith("z") || lower.endsWith("s") -> n + "es"
            else -> n + "s"
        }
    }

    private fun format(qty: Double, unit: String, nameDisplay: String): String {
        val qtyText = formatQty(qty)
        val name = if (qty > 1.0 + 1e-6 && unit.isEmpty()) {
            pluralizeLastWord(nameDisplay)
        } else {
            nameDisplay
        }
        return when {
            unit.isNotEmpty() && qtyText.isNotEmpty() -> {
                val glued = unit in setOf("g", "kg", "ml", "l", "oz", "lb")
                val unitPart = if (glued) unit else " $unit"
                "$qtyText$unitPart $nameDisplay".replace(Regex("\\s+"), " ").trim()
            }
            qtyText.isNotEmpty() -> "$qtyText $name".trim()
            else -> nameDisplay
        }
    }

    private fun pluralizeLastWord(phrase: String): String {
        val parts = phrase.trim().split(Regex("\\s+"))
        if (parts.isEmpty()) return phrase
        val last = parts.last().trimEnd(',', ';')
        val trailing = parts.last().removePrefix(last)
        return (parts.dropLast(1) + (pluralize(last) + trailing)).joinToString(" ")
    }

    private fun formatQty(qty: Double): String {
        if (abs(qty - qty.toLong().toDouble()) < 1e-6) {
            return qty.toLong().toString()
        }
        // Common fractions
        val fractions = listOf(
            0.25 to "¼", 0.5 to "½", 0.75 to "¾",
            1.0 / 3.0 to "⅓", 2.0 / 3.0 to "⅔"
        )
        for ((v, s) in fractions) {
            if (abs(qty - v) < 0.02) return s
        }
        val whole = qty.toLong()
        val frac = qty - whole
        for ((v, s) in fractions) {
            if (abs(frac - v) < 0.02) {
                return if (whole > 0) "$whole$s" else s
            }
        }
        return String.format(Locale.US, "%.1f", qty).trimEnd('0').trimEnd('.')
    }
}
