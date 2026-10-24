package com.foodfez.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.foodfez.app.R
import com.foodfez.app.data.CookingMethods
import com.foodfez.app.data.IngredientsParser
import com.foodfez.app.data.Recipe
import com.foodfez.app.data.RecipeRepository
import com.foodfez.app.data.TagUtils
import com.foodfez.app.data.TitleDisplay
import com.foodfez.app.ui.components.CookingMethodDropdown
import com.foodfez.app.ui.components.CookingTimeDropdown
import kotlinx.coroutines.launch

private enum class RecipeViewMode { Image, Details, Edit }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeDetailScreen(
    recipeId: String,
    repository: RecipeRepository,
    onBack: () -> Unit
) {
    val recipes by repository.recipes.collectAsState()
    val commonTags by repository.commonTags.collectAsState()
    val titleStyle by repository.titleDisplayStyle.collectAsState()
    val recipe = recipes.find { it.id == recipeId }
    val scope = rememberCoroutineScope()

    if (recipe == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Recipe") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Text("Recipe not found", modifier = Modifier.padding(padding).padding(16.dp))
        }
        return
    }

    var viewMode by remember { mutableStateOf(RecipeViewMode.Details) }
    val imageScale = remember(recipe.id) { mutableFloatStateOf(1f) }
    val imageOffset = remember(recipe.id) { mutableStateOf(Offset.Zero) }
    var name by remember(recipe.id, recipe.updatedAt) { mutableStateOf(recipe.name) }
    var source by remember(recipe.id, recipe.updatedAt) { mutableStateOf(recipe.source) }
    var reference by remember(recipe.id, recipe.updatedAt) { mutableStateOf(recipe.reference) }
    var fullText by remember(recipe.id, recipe.updatedAt) { mutableStateOf(recipe.fullText) }
    var selectedTags by remember(recipe.id, recipe.updatedAt) {
        mutableStateOf(recipe.effectiveTags().toSet())
    }
    var draftTag by remember { mutableStateOf("") }
    var foodPicUri by remember { mutableStateOf<Uri?>(null) }
    var clearFoodPic by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSaveChanges by remember { mutableStateOf(false) }

    val foodPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            foodPicUri = uri
            clearFoodPic = false
        }
    }

    val foodPreview = when {
        foodPicUri != null -> foodPicUri
        !clearFoodPic -> repository.foodPicFileFor(recipe)
        else -> null
    }
    val detailsFoodIcon = repository.foodPicFileFor(recipe)
        ?: repository.listImageFileFor(recipe)

    val editDirty = remember(
        name,
        source,
        reference,
        fullText,
        selectedTags,
        foodPicUri,
        clearFoodPic,
        recipe
    ) {
        name != recipe.name ||
            source != recipe.source ||
            reference != recipe.reference ||
            fullText != recipe.fullText ||
            TagUtils.normalizeTags(selectedTags) !=
            TagUtils.normalizeTags(recipe.effectiveTags()) ||
            foodPicUri != null ||
            clearFoodPic
    }

    fun discardEditChanges() {
        name = recipe.name
        source = recipe.source
        reference = recipe.reference
        fullText = recipe.fullText
        selectedTags = recipe.effectiveTags().toSet()
        draftTag = ""
        foodPicUri = null
        clearFoodPic = false
        viewMode = RecipeViewMode.Details
    }

    fun saveEditChanges(onDone: () -> Unit = { viewMode = RecipeViewMode.Details }) {
        scope.launch {
            repository.updateRecipe(
                recipe.withSelectedTags(selectedTags).copy(
                    name = name.trim().ifBlank { "Untitled recipe" },
                    source = source.trim(),
                    reference = reference.trim(),
                    fullText = fullText
                )
            )
            repository.ensureCommonTags(selectedTags)
            when {
                clearFoodPic -> repository.clearFoodPic(recipe.id)
                foodPicUri != null -> repository.setFoodPic(recipe.id, foodPicUri!!)
            }
            foodPicUri = null
            clearFoodPic = false
            onDone()
        }
    }

    fun leaveEdit() {
        if (editDirty) {
            confirmSaveChanges = true
        } else {
            viewMode = RecipeViewMode.Details
        }
    }

    fun requestBack() {
        if (viewMode == RecipeViewMode.Edit) {
            leaveEdit()
        } else {
            onBack()
        }
    }

    BackHandler { requestBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        TitleDisplay.format(name.ifBlank { "Recipe" }, titleStyle)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { requestBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (viewMode != RecipeViewMode.Edit) {
                        IconButton(
                            onClick = {
                                viewMode = if (viewMode == RecipeViewMode.Image) {
                                    RecipeViewMode.Details
                                } else {
                                    RecipeViewMode.Image
                                }
                            }
                        ) {
                            if (viewMode == RecipeViewMode.Image) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Article,
                                    contentDescription = "Show recipe details"
                                )
                            } else {
                                Icon(
                                    Icons.Default.Image,
                                    contentDescription = "Show recipe image"
                                )
                            }
                        }
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete recipe")
                    }
                }
            )
        }
    ) { padding ->
        when (viewMode) {
            RecipeViewMode.Image -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    ZoomableRecipeImage(
                        recipe = recipe,
                        imageFile = repository.imageFileFor(recipe),
                        scale = imageScale,
                        offset = imageOffset,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = { viewMode = RecipeViewMode.Edit },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Edit recipe",
                            tint = Color.White
                        )
                    }
                }
            }
            RecipeViewMode.Details -> {
                RecipeDetailsPane(
                    foodIcon = detailsFoodIcon,
                    recipeName = TitleDisplay.format(recipe.name, titleStyle),
                    tags = recipe.effectiveTags(),
                    recipeText = recipe.fullText,
                    storedIngredients = recipe.ingredients,
                    onEdit = { viewMode = RecipeViewMode.Edit },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                )
            }
            RecipeViewMode.Edit -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Food picture (list thumbnail)", style = MaterialTheme.typography.titleSmall)
                    if (foodPreview != null) {
                        AsyncImage(
                            model = foodPreview,
                            contentDescription = "Food picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                foodPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Text(if (foodPreview == null) "Add food picture" else "Change food picture")
                        }
                        if (foodPreview != null) {
                            TextButton(
                                onClick = {
                                    foodPicUri = null
                                    clearFoodPic = true
                                }
                            ) { Text("Remove") }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        modifier = Modifier.fillMaxWidth()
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
                    Text("Tags", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Edits are stored in custom tags so rescans keep them.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val allTags = TagUtils.normalizeTags(
                        CookingMethods.withoutMethodTags(
                            TagUtils.withoutTimeTags(
                                commonTags + recipe.tags + recipe.customTags + selectedTags
                            )
                        )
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
                    if (recipe.customTags.isNotEmpty()) {
                        Text(
                            "Custom tags: ${recipe.customTags.joinToString(", ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    OutlinedTextField(
                        value = fullText,
                        onValueChange = { fullText = it },
                        label = { Text("Full text") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                    )
                    Button(
                        onClick = { saveEditChanges() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save changes")
                    }

                    OutlinedButton(
                        onClick = {
                            if (editDirty) {
                                confirmSaveChanges = true
                            } else {
                                viewMode = RecipeViewMode.Details
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }

    if (confirmSaveChanges) {
        AlertDialog(
            onDismissRequest = { confirmSaveChanges = false },
            title = { Text("Save changes?") },
            text = { Text("You have unsaved edits to this recipe.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSaveChanges = false
                        saveEditChanges()
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            confirmSaveChanges = false
                            discardEditChanges()
                        }
                    ) { Text("Discard") }
                    TextButton(onClick = { confirmSaveChanges = false }) {
                        Text("Keep editing")
                    }
                }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete recipe?") },
            text = {
                Text("This deletes the recipe item, page picture, food picture, and metadata.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.deleteRecipe(recipe)
                        confirmDelete = false
                        onBack()
                    }
                ) { Text("Delete recipe") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RecipeDetailsPane(
    foodIcon: java.io.File,
    recipeName: String,
    tags: List<String>,
    recipeText: String,
    storedIngredients: List<String> = emptyList(),
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ingredients = remember(recipeText, storedIngredients) {
        if (storedIngredients.isNotEmpty()) {
            storedIngredients
        } else {
            IngredientsParser.parsePlainText(recipeText)
        }
    }
    val method = CookingMethods.methodFromTags(tags)
    val methodForIcon = method ?: CookingMethods.NONE
    val minutes = TagUtils.recipeMinutes(tags)
    val timeLabel = minutes?.let { TagUtils.formatCookingTimeLabel(it) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = recipeName.ifBlank { "Recipe" },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (foodIcon.exists()) {
            AsyncImage(
                model = foodIcon,
                contentDescription = recipeName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Restaurant,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(cookingMethodIconRes(methodForIcon)),
                contentDescription = CookingMethods.displayLabel(methodForIcon),
                modifier = Modifier.size(28.dp),
                colorFilter = ColorFilter.tint(
                    MaterialTheme.colorScheme.secondary,
                    blendMode = BlendMode.SrcIn
                )
            )
            val metaParts = buildList {
                if (timeLabel != null) add(timeLabel)
                if (method != null) add(CookingMethods.displayLabel(method))
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        if (ingredients.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Ingredients",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ingredients.forEach { item ->
                    Text(
                        text = "• $item",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(12.dp)
                )
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Text(
                text = recipeText.ifBlank { "No recipe text yet." },
                style = MaterialTheme.typography.bodyLarge,
                color = if (recipeText.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }

        IconButton(
            onClick = onEdit,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Icon(Icons.Default.Settings, contentDescription = "Edit recipe")
        }
    }
}

private fun cookingMethodIconRes(method: String): Int {
    return when (CookingMethods.compact(method)) {
        "airfryer" -> R.drawable.method_air_fryer
        "fryingpan", "frypan" -> R.drawable.method_frying_pan
        "grill", "grilling" -> R.drawable.method_grill
        "microwave" -> R.drawable.method_microwave
        "oven" -> R.drawable.method_oven
        "pressurecooker", "instantpot" -> R.drawable.method_pressure_cooker
        "saucepan" -> R.drawable.method_saucepan
        "slowcooker", "crockpot" -> R.drawable.method_slow_cooker
        "steaming", "steam", "steamed" -> R.drawable.method_steaming
        "none", "other" -> R.drawable.method_none
        else -> R.drawable.method_any
    }
}

@Composable
private fun ZoomableRecipeImage(
    recipe: Recipe,
    imageFile: java.io.File,
    scale: MutableFloatState,
    offset: MutableState<Offset>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale.floatValue * zoom).coerceIn(1f, 6f)
                    scale.floatValue = newScale
                    offset.value = if (newScale == 1f) {
                        Offset.Zero
                    } else {
                        offset.value + pan
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        scale.floatValue = 1f
                        offset.value = Offset.Zero
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageFile,
            contentDescription = recipe.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale.floatValue,
                    scaleY = scale.floatValue,
                    translationX = offset.value.x,
                    translationY = offset.value.y
                )
        )
        Text(
            text = "Pinch to zoom · double-tap to reset",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )
    }
}
