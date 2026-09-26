package com.foodfez.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.foodfez.app.data.CookingMethods
import com.foodfez.app.data.ImageOrientation
import com.foodfez.app.data.OcrService
import com.foodfez.app.data.RecipeParser
import com.foodfez.app.data.RecipeRepository
import com.foodfez.app.data.TagUtils
import com.foodfez.app.data.TitleDisplay
import com.foodfez.app.ui.components.CookingMethodDropdown
import com.foodfez.app.ui.components.RotatableImagePreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class SourceAddStep {
    SourcePhoto,
    ConfirmSource,
    RecipePage,
    FoodPic
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBySourceScreen(
    repository: RecipeRepository,
    ocrService: OcrService,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    existingSourceId: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val commonTags by repository.commonTags.collectAsState()
    val titleStyle by repository.titleDisplayStyle.collectAsState()
    val rotationMode by repository.imageRotationMode.collectAsState()
    val preset = remember(existingSourceId) {
        existingSourceId?.let { repository.getSource(it) }
    }

    var step by remember(existingSourceId) {
        mutableStateOf(
            if (preset != null) SourceAddStep.RecipePage else SourceAddStep.SourcePhoto
        )
    }
    var sourceName by remember(existingSourceId) { mutableStateOf(preset?.name.orEmpty()) }
    var sourceId by remember(existingSourceId) { mutableStateOf(preset?.id) }
    var status by remember(existingSourceId) {
        mutableStateOf(
            if (preset != null) {
                "Add a recipe page for this source."
            } else {
                "Scan a source picture (book cover, blog title page, etc.)."
            }
        )
    }
    var busy by remember { mutableStateOf(false) }
    var pairIndex by remember { mutableIntStateOf(1) }
    var addedCount by remember { mutableIntStateOf(0) }

    var recipeUri by remember { mutableStateOf<Uri?>(null) }
    var recipeText by remember { mutableStateOf("") }
    var recipeName by remember { mutableStateOf("") }
    var recipePage by remember { mutableStateOf("") }
    var recipeTags by remember { mutableStateOf(listOf<String>()) }
    var foodPicUri by remember { mutableStateOf<Uri?>(null) }
    var sourceCoverUri by remember { mutableStateOf<Uri?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraTarget by remember { mutableStateOf("source") }

    val sources by repository.sources.collectAsState()
    LaunchedEffect(existingSourceId, sources) {
        if (existingSourceId == null) return@LaunchedEffect
        val entry = sources.find { it.id == existingSourceId } ?: return@LaunchedEffect
        if (sourceId == null || sourceName.isBlank()) {
            sourceId = entry.id
            sourceName = entry.name
            if (step == SourceAddStep.SourcePhoto) {
                step = SourceAddStep.RecipePage
                status = "Add a recipe page for this source."
            }
        }
    }

    fun readClipboardImage(): Bitmap? {
        val clipboard = ContextCompat.getSystemService(context, ClipboardManager::class.java) ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        val uri = clip.getItemAt(0).uri ?: return null
        return runCatching { ocrService.loadBitmap(uri) }.getOrNull()
    }

    fun processSource(uri: Uri) {
        scope.launch {
            busy = true
            status = "Reading source…"
            runCatching {
                val lines = ocrService.extractLines(uri)
                // Persist cover immediately so backup always has the file.
                val guessed = RecipeParser.parseSourceName(lines).ifBlank { "Source" }
                val entry = repository.ensureSource(guessed, uri)
                sourceId = entry.id
                sourceName = entry.name
                sourceCoverUri = uri
                step = SourceAddStep.ConfirmSource
                status = "Confirm the source name, then add recipe pages."
            }.onFailure {
                status = "Could not read source: ${it.message}"
            }
            busy = false
        }
    }

    fun processSourceBitmap(bitmap: Bitmap, applyCaptureOrientation: Boolean = false) {
        scope.launch {
            busy = true
            status = "Reading source…"
            runCatching {
                val oriented = if (applyCaptureOrientation) {
                    ImageOrientation.applyCaptureMode(bitmap, rotationMode)
                } else {
                    bitmap
                }
                val lines = ocrService.extractLines(oriented)
                val uri = withContext(Dispatchers.IO) {
                    ImageOrientation.writeCacheJpeg(context, oriented)
                }
                val guessed = RecipeParser.parseSourceName(lines).ifBlank { "Source" }
                val entry = repository.ensureSource(guessed, uri)
                sourceId = entry.id
                sourceName = entry.name
                sourceCoverUri = uri
                step = SourceAddStep.ConfirmSource
                status = "Confirm the source name, then add recipe pages."
            }.onFailure {
                status = "Could not read source: ${it.message}"
            }
            busy = false
        }
    }

    fun processRecipe(uri: Uri) {
        scope.launch {
            busy = true
            status = "Reading recipe page…"
            runCatching {
                val lines = ocrService.extractLines(uri)
                val text = lines.joinToString("\n") { it.text }.ifBlank {
                    ocrService.extractText(uri)
                }
                val page = ocrService.detectPageNumber(uri)
                val parsed = RecipeParser.parse(text, lines, commonTags, sourceName, page)
                recipeUri = uri
                recipeText = text
                recipeName = parsed.name
                recipePage = parsed.reference
                recipeTags = TagUtils.normalizeTags(parsed.tags)
                foodPicUri = null
                step = SourceAddStep.FoodPic
                status = "Add a food picture for this recipe, or skip it."
            }.onFailure {
                status = "Could not read recipe page: ${it.message}"
            }
            busy = false
        }
    }

    fun rotateRecipePage() {
        val uri = recipeUri ?: return
        scope.launch {
            busy = true
            status = "Rotating recipe page…"
            runCatching {
                val rotated = withContext(Dispatchers.IO) {
                    ImageOrientation.rotateClockwise90(context, uri)
                }
                processRecipe(rotated)
            }.onFailure {
                status = "Could not rotate: ${it.message}"
                busy = false
            }
        }
    }

    fun rotateFoodPic() {
        val uri = foodPicUri ?: return
        scope.launch {
            busy = true
            runCatching {
                foodPicUri = withContext(Dispatchers.IO) {
                    ImageOrientation.rotateClockwise90(context, uri)
                }
            }.onFailure {
                Toast.makeText(context, "Could not rotate: ${it.message}", Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }

    fun rotateSourceCover() {
        val uri = sourceCoverUri ?: return
        scope.launch {
            busy = true
            status = "Rotating source picture…"
            runCatching {
                val rotated = withContext(Dispatchers.IO) {
                    ImageOrientation.rotateClockwise90(context, uri)
                }
                sourceCoverUri = rotated
                val id = sourceId
                if (id != null) {
                    repository.updateSource(id, sourceName, imageUri = rotated)
                }
                val lines = ocrService.extractLines(rotated)
                val guessed = RecipeParser.parseSourceName(lines)
                if (guessed.isNotBlank()) sourceName = guessed
                status = "Confirm the source name, then add recipe pages."
            }.onFailure {
                status = "Could not rotate: ${it.message}"
            }
            busy = false
        }
    }

    fun saveCurrentPair(withFood: Boolean) {
        val pageUri = recipeUri ?: return
        scope.launch {
            busy = true
            status = "Saving recipe…"
            runCatching {
                val parsed = com.foodfez.app.data.ParsedRecipe(
                    name = recipeName.trim().ifBlank { "Untitled recipe" },
                    source = sourceName.trim(),
                    reference = recipePage.trim(),
                    fullText = recipeText,
                    tags = recipeTags
                )
                repository.importFromUri(
                    uri = pageUri,
                    ocrText = recipeText,
                    parsed = parsed,
                    selectedTags = recipeTags,
                    foodPicUri = if (withFood) foodPicUri else null
                )
                addedCount++
                pairIndex++
                recipeUri = null
                foodPicUri = null
                recipeText = ""
                recipeName = ""
                recipePage = ""
                recipeTags = emptyList()
                step = SourceAddStep.RecipePage
                status = "Saved. Next recipe page (#$pairIndex), or finish."
            }.onFailure {
                status = "Save failed: ${it.message}"
            }
            busy = false
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        when (step) {
            SourceAddStep.SourcePhoto -> processSource(uri)
            SourceAddStep.RecipePage -> processRecipe(uri)
            SourceAddStep.FoodPic -> {
                foodPicUri = uri
                status = "Food picture ready — save this pair."
            }
            else -> Unit
        }
    }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (!success || uri == null) {
            status = "Camera capture cancelled."
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            status = "Preparing picture…"
            runCatching {
                val oriented = withContext(Dispatchers.IO) {
                    ImageOrientation.applyCaptureMode(context, uri, rotationMode)
                }
                when (cameraTarget) {
                    "source" -> processSource(oriented)
                    "recipe" -> processRecipe(oriented)
                    "food" -> {
                        foodPicUri = oriented
                        status = "Food picture ready — save this pair."
                    }
                }
            }.onFailure {
                status = "Could not prepare picture: ${it.message}"
            }
        }
    }

    fun launchCamera(target: String) {
        runCatching {
            cameraTarget = target
            val uri = createCameraUri(context)
            cameraUri = uri
            takePicture.launch(uri)
        }.onFailure {
            Toast.makeText(context, "Camera error: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun launchPicker() {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existingSourceId != null) "Add to source" else "Add by new source"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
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
            Text(status, style = MaterialTheme.typography.bodyMedium)
            if (sourceName.isNotBlank() && step != SourceAddStep.SourcePhoto) {
                Text(
                    "Source: ${TitleDisplay.format(sourceName, titleStyle)} · added $addedCount",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            when (step) {
                SourceAddStep.SourcePhoto -> {
                    ImageSourceButtons(
                        enabled = !busy,
                        onPick = { launchPicker() },
                        onCamera = { launchCamera("source") },
                        onPaste = {
                            val bmp = readClipboardImage()
                            if (bmp == null) {
                                Toast.makeText(context, "No image on clipboard", Toast.LENGTH_SHORT).show()
                            } else {
                                processSourceBitmap(bmp, applyCaptureOrientation = true)
                            }
                        }
                    )
                }

                SourceAddStep.ConfirmSource -> {
                    if (sourceCoverUri != null) {
                        RotatableImagePreview(
                            model = sourceCoverUri,
                            contentDescription = "Source picture",
                            onRotate = { rotateSourceCover() },
                            rotateEnabled = !busy,
                            height = 180.dp,
                            contentScale = ContentScale.Fit
                        )
                    }
                    OutlinedTextField(
                        value = sourceName,
                        onValueChange = { sourceName = it },
                        label = { Text("Source name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (sourceName.isBlank()) {
                                Toast.makeText(context, "Enter a source name", Toast.LENGTH_SHORT).show()
                            } else {
                                runCatching {
                                    val id = sourceId
                                    if (id != null) {
                                        repository.updateSource(
                                            id,
                                            sourceName,
                                            imageUri = sourceCoverUri
                                        )
                                    } else {
                                        repository.ensureSource(sourceName, sourceCoverUri)
                                    }
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "Could not save source: ${it.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    return@Button
                                }
                                step = SourceAddStep.RecipePage
                                status = "Scan recipe page #$pairIndex (or skip / finish)."
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy
                    ) { Text("Continue to recipes") }
                }

                SourceAddStep.RecipePage -> {
                    Text("Recipe page #$pairIndex", style = MaterialTheme.typography.titleMedium)
                    ImageSourceButtons(
                        enabled = !busy,
                        onPick = { launchPicker() },
                        onCamera = { launchCamera("recipe") },
                        onPaste = {
                            val bmp = readClipboardImage()
                            if (bmp == null) {
                                Toast.makeText(context, "No image on clipboard", Toast.LENGTH_SHORT).show()
                            } else {
                                scope.launch {
                                    status = "Preparing picture…"
                                    runCatching {
                                        val oriented = ImageOrientation.applyCaptureMode(bmp, rotationMode)
                                        val uri = withContext(Dispatchers.IO) {
                                            ImageOrientation.writeCacheJpeg(context, oriented)
                                        }
                                        processRecipe(uri)
                                    }.onFailure {
                                        status = "Could not prepare picture: ${it.message}"
                                    }
                                }
                            }
                        }
                    )
                    OutlinedButton(
                        onClick = {
                            pairIndex++
                            status = "Skipped. Next recipe page (#$pairIndex)."
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Skip this page") }
                    Button(
                        onClick = onDone,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (addedCount == 0) "Finish" else "Finish ($addedCount saved)") }
                }

                SourceAddStep.FoodPic -> {
                    Text(recipeName, style = MaterialTheme.typography.titleMedium)
                    if (recipePage.isNotBlank()) {
                        Text("Page $recipePage", style = MaterialTheme.typography.bodySmall)
                    }
                    recipeUri?.let { uri ->
                        RotatableImagePreview(
                            model = uri,
                            contentDescription = "Recipe page",
                            onRotate = { rotateRecipePage() },
                            rotateEnabled = !busy,
                            height = 160.dp,
                            contentScale = ContentScale.Fit
                        )
                    }
                    OutlinedTextField(
                        value = recipeName,
                        onValueChange = { recipeName = it },
                        label = { Text("Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recipePage,
                        onValueChange = { recipePage = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Page number") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    CookingMethodDropdown(
                        selectedMethod = CookingMethods.methodFromTags(recipeTags),
                        onSelected = { method ->
                            recipeTags = CookingMethods.withCookingMethod(recipeTags, method)
                        }
                    )
                    Text("Food picture", style = MaterialTheme.typography.titleSmall)
                    if (foodPicUri != null) {
                        RotatableImagePreview(
                            model = foodPicUri,
                            contentDescription = "Food picture",
                            onRotate = { rotateFoodPic() },
                            rotateEnabled = !busy,
                            height = 140.dp,
                            contentScale = ContentScale.Crop
                        )
                    }
                    ImageSourceButtons(
                        enabled = !busy,
                        onPick = { launchPicker() },
                        onCamera = { launchCamera("food") },
                        onPaste = {
                            val bmp = readClipboardImage()
                            if (bmp == null) {
                                Toast.makeText(context, "No image on clipboard", Toast.LENGTH_SHORT).show()
                            } else {
                                scope.launch {
                                    runCatching {
                                        val oriented = ImageOrientation.applyCaptureMode(bmp, rotationMode)
                                        foodPicUri = withContext(Dispatchers.IO) {
                                            ImageOrientation.writeCacheJpeg(context, oriented)
                                        }
                                        status = "Food picture ready — save this pair."
                                    }.onFailure {
                                        Toast.makeText(
                                            context,
                                            "Could not prepare picture: ${it.message}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        }
                    )
                    Button(
                        onClick = { saveCurrentPair(withFood = foodPicUri != null) },
                        enabled = !busy && recipeUri != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (foodPicUri != null) "Save recipe + food pic" else "Save recipe (no food pic)")
                    }
                    OutlinedButton(
                        onClick = { saveCurrentPair(withFood = false) },
                        enabled = !busy && recipeUri != null,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Skip food picture and save") }
                    OutlinedButton(
                        onClick = {
                            recipeUri = null
                            foodPicUri = null
                            step = SourceAddStep.RecipePage
                            status = "Discarded pair. Scan recipe page #$pairIndex."
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Discard this pair") }
                }
            }
        }
    }
}

@Composable
private fun ImageSourceButtons(
    enabled: Boolean,
    onPick: () -> Unit,
    onCamera: () -> Unit,
    onPaste: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onPick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("Choose picture")
        }
        OutlinedButton(onClick = onCamera, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("Camera")
        }
        OutlinedButton(onClick = onPaste, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("Paste from clipboard")
        }
    }
}

private fun createCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").also { it.mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
