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

    fun textContainsTag(text: String, tag: String): Boolean {
        val needle = tag.trim()
        if (needle.isEmpty()) return false
        return Regex(
            """\b${Regex.escape(needle)}\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(text)
    }

    private val timeTagPattern = Regex("""(?i)^(\d{1,3})\s*mins?$""")

    /** Minutes from a tag like "60 Mins", or null if not a time tag. */
    fun minutesFromTag(tag: String): Int? {
        return timeTagPattern.matchEntire(tag.trim())?.groupValues?.get(1)?.toIntOrNull()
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

    val TIME_FILTER_OPTIONS = listOf(30, 60, 90, 120, 150, 180)
}
