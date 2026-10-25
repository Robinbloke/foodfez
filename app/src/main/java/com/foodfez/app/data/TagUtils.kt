package com.foodfez.app.data

import java.util.Locale

object TagUtils {

    fun normalizeTag(raw: String): String {
        return raw.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ") { word ->
                word.lowercase(Locale.getDefault()).replaceFirstChar { ch ->
                    ch.titlecase(Locale.getDefault())
                }
            }
    }

    fun normalizeTags(tags: Iterable<String>): List<String> {
        val result = LinkedHashMap<String, String>()
        for (raw in tags) {
            val normalized = normalizeTag(raw)
            if (normalized.isEmpty()) continue
            val key = normalized.lowercase(Locale.getDefault())
            result.putIfAbsent(key, normalized)
        }
        return result.values.toList()
    }

    fun containsTag(tags: Iterable<String>, tag: String): Boolean {
        return tags.any { it.equals(tag, ignoreCase = true) }
    }

    /**
     * True when [tag] appears as a whole word in [text].
     * Ignores matches that are immediately followed by "stock"
     * (e.g. "chicken stock" does not count as Chicken).
     */
    fun textContainsTag(text: String, tag: String): Boolean {
        val needle = tag.trim()
        if (needle.isEmpty()) return false
        return Regex(
            """\b${Regex.escape(needle)}\b(?!\s+stock\b)""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(text)
    }

    /**
     * Cooking time buckets:
     * 15 min steps to 1h, 30 min steps to 3h, then whole hours to 6h.
     */
    val COOKING_TIME_OPTIONS = listOf(
        15, 30, 45, 60,
        90, 120, 150, 180,
        240, 300, 360
    )

    /** Same options used by the list max-time filter. */
    val TIME_FILTER_OPTIONS = COOKING_TIME_OPTIONS

    private val minsTagPattern = Regex("""(?i)^(\d{1,3})\s*mins?$""")
    private val hoursTagPattern = Regex("""(?i)^(\d{1,2})\s*hours?$""")

    /** Display label for a cooking-time value in minutes. */
    fun formatCookingTimeLabel(minutes: Int): String {
        return if (minutes >= 240 && minutes % 60 == 0) {
            val hours = minutes / 60
            if (hours == 1) "1 Hour" else "$hours Hours"
        } else {
            "$minutes Mins"
        }
    }

    /** Canonical time tag, e.g. "45 Mins" or "4 Hours". */
    fun formatTimeTag(minutes: Int): String = normalizeTag(formatCookingTimeLabel(minutes))

    /** Round up raw minutes to the next cooking-time bucket (capped at 6 hours). */
    fun snapCookingMinutes(rawMinutes: Int): Int {
        if (rawMinutes <= 0) return COOKING_TIME_OPTIONS.first()
        return COOKING_TIME_OPTIONS.firstOrNull { it >= rawMinutes }
            ?: COOKING_TIME_OPTIONS.last()
    }

    /** Minutes from a tag like "60 Mins" or "4 Hours", or null if not a time tag. */
    fun minutesFromTag(tag: String): Int? {
        val trimmed = tag.trim()
        minsTagPattern.matchEntire(trimmed)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        hoursTagPattern.matchEntire(trimmed)?.groupValues?.get(1)?.toIntOrNull()?.let { hours ->
            return hours * 60
        }
        return null
    }

    fun isTimeTag(tag: String): Boolean = minutesFromTag(tag) != null

    fun withoutTimeTags(tags: Iterable<String>): List<String> {
        return tags.filterNot { isTimeTag(it) }
    }

    /** Replace any cooking-time tag with [minutes], or drop time tags when null. */
    fun withCookingTimeMinutes(tags: Iterable<String>, minutes: Int?): List<String> {
        val rest = withoutTimeTags(tags)
        return if (minutes == null) {
            normalizeTags(rest)
        } else {
            normalizeTags(listOf(formatTimeTag(minutes)) + rest)
        }
    }

    /** Smallest time-tag minutes on a recipe, or null if none. */
    fun recipeMinutes(tags: Iterable<String>): Int? {
        return tags.mapNotNull { minutesFromTag(it) }.minOrNull()
    }

    /** Time tags first (shortest first), then remaining tags in order. */
    fun withTimeTagsFirst(tags: Iterable<String>): List<String> {
        val list = tags.toList()
        val time = list.filter { minutesFromTag(it) != null }
            .sortedBy { minutesFromTag(it) }
        val rest = list.filter { minutesFromTag(it) == null }
        return time + rest
    }
}
