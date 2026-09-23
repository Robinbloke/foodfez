package com.foodfez.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.foodfez.app.data.CookingMethods
import com.foodfez.app.data.Recipe
import com.foodfez.app.data.RecipeRepository
import com.foodfez.app.data.TagUtils
import com.foodfez.app.ui.components.CookingMethodDropdown
import com.foodfez.app.ui.components.CookingTimeDropdown

data class EditRecipeResult(
    val name: String,
    val source: String,
    val reference: String,
    val selectedTags: List<String>,
    val foodPicUri: Uri?,
    val clearFoodPic: Boolean
)

@Composable
fun EditRecipeMetaDialog(
    recipe: Recipe,
    repository: RecipeRepository,
    commonTags: List<String>,
    onDismiss: () -> Unit,
    onSave: (EditRecipeResult) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember(recipe.id) { mutableStateOf(recipe.name) }
    var source by remember(recipe.id, recipe.updatedAt) { mutableStateOf(recipe.source) }
    var reference by remember(recipe.id, recipe.updatedAt) { mutableStateOf(recipe.reference) }
    var selectedTags by remember(recipe.id, recipe.updatedAt) {
        mutableStateOf(recipe.effectiveTags().toSet())
    }
    var draftTag by remember { mutableStateOf("") }
    var foodPicUri by remember { mutableStateOf<Uri?>(null) }
    var clearFoodPic by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val existingFoodPic = repository.foodPicFileFor(recipe)
    val allTags = TagUtils.normalizeTags(
        CookingMethods.withoutMethodTags(
            TagUtils.withoutTimeTags(commonTags + recipe.tags + recipe.customTags + selectedTags)
        )
    )

    val foodPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            foodPicUri = uri
            clearFoodPic = false
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete recipe?") },
            text = {
                Text("This removes the recipe, page picture, food picture, and metadata.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    }
                ) { Text("Delete recipe") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit recipe") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Source (book, blog, or free text)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Page number") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                CookingTimeDropdown(
                    selectedMinutes = TagUtils.recipeMinutes(selectedTags),
                    onSelected = { minutes ->
                        selectedTags = TagUtils.withCookingTimeMinutes(selectedTags, minutes).toSet()
                    }
                )
                CookingMethodDropdown(
                    selectedMethod = CookingMethods.methodFromTags(selectedTags),
                    onSelected = { method ->
                        selectedTags = CookingMethods.withCookingMethod(selectedTags, method).toSet()
                    }
                )

                Text("Food picture (list thumbnail)", style = MaterialTheme.typography.titleSmall)
                val previewModel = when {
                    foodPicUri != null -> foodPicUri
                    !clearFoodPic -> existingFoodPic
                    else -> null
                }
                if (previewModel != null) {
                    AsyncImage(
                        model = previewModel,
                        contentDescription = "Food picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            foodPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) { Text(if (previewModel == null) "Add picture" else "Change picture") }
                    if (previewModel != null) {
                        TextButton(
                            onClick = {
                                foodPicUri = null
                                clearFoodPic = true
                            }
                        ) { Text("Remove") }
                    }
                }

                Text("Tags", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Changes are stored as custom tags so a rescan keeps them.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                allTags.chunked(3).forEach { rowTags ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowTags.forEach { tag ->
                            FilterChip(
                                selected = TagUtils.containsTag(selectedTags, tag),
                                onClick = {
                                    selectedTags = if (TagUtils.containsTag(selectedTags, tag)) {
                                        selectedTags.filterNot {
                                            it.equals(tag, ignoreCase = true)
                                        }.toSet()
                                    } else {
                                        TagUtils.normalizeTags(selectedTags + tag).toSet()
                                    }
                                },
                                label = { Text(tag) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftTag,
                        onValueChange = { draftTag = it },
                        label = { Text("Add tag") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    TextButton(
                        onClick = {
                            val value = TagUtils.normalizeTag(draftTag)
                            if (value.isNotEmpty() &&
                                !TagUtils.isTimeTag(value) &&
                                !CookingMethods.isMethodTag(value)
                            ) {
                                selectedTags = TagUtils.normalizeTags(selectedTags + value).toSet()
                                draftTag = ""
                            }
                        }
                    ) { Text("Add") }
                }

                TextButton(onClick = { confirmDelete = true }) {
                    Text("Delete recipe", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        EditRecipeResult(
                            name = name,
                            source = source,
                            reference = reference,
                            selectedTags = selectedTags.toList(),
                            foodPicUri = foodPicUri,
                            clearFoodPic = clearFoodPic
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
