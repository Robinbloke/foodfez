package com.foodfez.app.data

import java.util.Locale

enum class TitleDisplayStyle(val id: String, val label: String) {
    AS_ENTERED("as_entered", "As entered"),
    TITLE_CASE("title_case", "Title case"),
    UPPER_CASE("upper_case", "Upper case");

    companion object {
        fun fromId(id: String?): TitleDisplayStyle =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: AS_ENTERED
    }
}

data class AppOptionsConfig(
    val titleDisplayStyle: String = TitleDisplayStyle.AS_ENTERED.id,
    val favouritesToTop: Boolean = false,
    val imageRotationMode: String = ImageRotationMode.ALWAYS_PORTRAIT.id
)

object TitleDisplay {
    fun format(text: String, style: TitleDisplayStyle): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return text
        return when (style) {
            TitleDisplayStyle.AS_ENTERED -> text
            TitleDisplayStyle.TITLE_CASE -> titleCase(trimmed)
            TitleDisplayStyle.UPPER_CASE -> trimmed.uppercase(Locale.getDefault())
        }
    }

    private fun titleCase(text: String): String {
        return text.split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ") { word ->
                word.lowercase(Locale.getDefault()).replaceFirstChar { ch ->
                    ch.titlecase(Locale.getDefault())
                }
            }
    }
}
