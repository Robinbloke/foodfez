package com.foodfez.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.foodfez.app.data.TagGroup
import com.foodfez.app.data.TagGroups
import com.foodfez.app.data.TagUtils
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageTagsScreen(
    repository: RecipeRepository,
    onBack: () -> Unit
) {
    val savedTags by repository.commonTags.collectAsState()
    val savedGroups by repository.tagGroups.collectAsState()
    var tags by remember(savedTags) { mutableStateOf(TagUtils.normalizeTags(savedTags)) }
    var groups by remember(savedGroups) { mutableStateOf(TagGroups.normalize(savedGroups)) }
    var draftTag by remember { mutableStateOf("") }
    var draftGroup by remember { mutableStateOf("") }
    var assignGroupId by remember { mutableStateOf<String?>(groups.firstOrNull()?.id) }
    var confirmDiscard by remember { mutableStateOf(false) }

    val ungrouped = remember(tags, groups) { TagGroups.ungrouped(tags, groups) }
    val dirty = remember(tags, groups, savedTags, savedGroups) {
        TagUtils.normalizeTags(tags) != TagUtils.normalizeTags(savedTags) ||
            TagGroups.normalize(groups) != TagGroups.normalize(savedGroups)
    }

    fun requestBack() {
        if (dirty) confirmDiscard = true else onBack()
    }

    BackHandler { requestBack() }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Are you sure?") },
            text = { Text("Changes will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscard = false
                        onBack()
                    }
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Manage tags") },
                navigationIcon = {
                    IconButton(onClick = { requestBack() }) {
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Groups organise filter chips (e.g. Meat → Chicken, Beef). " +
                    "Recipes still store the leaf tags.",
                style = MaterialTheme.typography.bodyMedium
            )

            Text("Groups", style = MaterialTheme.typography.titleSmall)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftGroup,
                    onValueChange = { draftGroup = it },
                    label = { Text("New group") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = {
                        val name = TagUtils.normalizeTag(draftGroup)
                        if (name.isEmpty()) return@Button
                        if (groups.any { it.name.equals(name, ignoreCase = true) }) return@Button
                        val id = UUID.randomUUID().toString()
                        groups = TagGroups.normalize(groups + TagGroup(id = id, name = name))
                        assignGroupId = id
                        draftGroup = ""
                    }
                ) { Text("Add") }
            }

            groups.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            group.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { assignGroupId = group.id }
                        ) {
                            Text(if (assignGroupId == group.id) "Adding here" else "Add tags here")
                        }
                        IconButton(
                            onClick = {
                                groups = groups.filterNot { it.id == group.id }
                                if (assignGroupId == group.id) {
                                    assignGroupId = groups.firstOrNull()?.id
                                }
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete ${group.name}")
                        }
                    }
                    if (group.tags.isEmpty()) {
                        Text(
                            "No tags yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        group.tags.forEach { tag ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tag, modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = {
                                        groups = groups.map {
                                            if (it.id != group.id) it
                                            else it.copy(
                                                tags = it.tags.filterNot {
                                                    t -> t.equals(tag, ignoreCase = true)
                                                }
                                            )
                                        }
                                    }
                                ) { Text("Ungroup") }
                            }
                        }
                    }
                }
            }

            Text("Tags", style = MaterialTheme.typography.titleSmall)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftTag,
                    onValueChange = { draftTag = it },
                    label = { Text("New tag") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = {
                        val value = TagUtils.normalizeTag(draftTag)
                        if (value.isEmpty()) return@Button
                        if (tags.none { it.equals(value, ignoreCase = true) }) {
                            tags = TagUtils.normalizeTags(tags + value)
                        }
                        val targetId = assignGroupId
                        if (targetId != null) {
                            groups = groups.map { group ->
                                if (group.id != targetId) group
                                else group.copy(
                                    tags = TagUtils.normalizeTags(group.tags + value)
                                )
                            }
                        }
                        draftTag = ""
                    }
                ) { Text("Add") }
            }

            if (ungrouped.isNotEmpty()) {
                Text(
                    "Ungrouped",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ungrouped.forEach { tag ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tag, modifier = Modifier.weight(1f))
                        val target = groups.find { it.id == assignGroupId }
                        if (target != null) {
                            OutlinedButton(
                                onClick = {
                                    groups = groups.map { group ->
                                        if (group.id != target.id) group
                                        else group.copy(
                                            tags = TagUtils.normalizeTags(group.tags + tag)
                                        )
                                    }
                                }
                            ) { Text("→ ${target.name}") }
                        }
                        IconButton(
                            onClick = {
                                tags = tags.filterNot { it.equals(tag, ignoreCase = true) }
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove $tag")
                        }
                    }
                }
            }

            Button(
                onClick = {
                    repository.saveCommonTags(tags)
                    repository.saveTagGroups(groups)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save")
            }
        }
    }
}
