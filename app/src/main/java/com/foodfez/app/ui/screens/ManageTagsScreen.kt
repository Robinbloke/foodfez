package com.foodfez.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.foodfez.app.data.RecipeRepository
import com.foodfez.app.data.TagUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageTagsScreen(
    repository: RecipeRepository,
    onBack: () -> Unit
) {
    val tags by repository.commonTags.collectAsState()
    var draft by remember { mutableStateOf("") }
    var editing by remember(tags) { mutableStateOf(TagUtils.normalizeTags(tags)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Common tags") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "These tags are suggested from OCR and used as list filters.",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("New tag") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = {
                        val value = TagUtils.normalizeTag(draft)
                        if (value.isNotEmpty() && editing.none { it.equals(value, ignoreCase = true) }) {
                            editing = TagUtils.normalizeTags(editing + value)
                            draft = ""
                        }
                    }
                ) { Text("Add") }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(editing, key = { it.lowercase() }) { tag ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tag, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            editing = editing.filterNot { it.equals(tag, ignoreCase = true) }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove $tag")
                        }
                    }
                }
            }
            Button(
                onClick = {
                    repository.saveCommonTags(editing)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save tags")
            }
        }
    }
}
