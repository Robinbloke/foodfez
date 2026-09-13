package com.foodfez.app.data

data class SourceEntry(
    val id: String,
    val name: String,
    val imageFileName: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

data class SourcesConfig(
    val sources: List<SourceEntry> = emptyList()
)
