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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.FilterChip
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
import com.foodfez.app.data.ParsedRecipe
import com.foodfez.app.data.RecipeParser
import com.foodfez.app.data.RecipeRepository
import com.foodfez.app.data.TagUtils
import com.foodfez.app.ui.components.CookingMethodDropdown
import com.foodfez.app.ui.components.CookingTimeDropdown
import com.foodfez.app.ui.components.RotatableImagePreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecipeScreen(
    repository: RecipeRepository,
    ocrService: OcrService,
    onAddBySource: () -> Unit = {},
    onDone: (String?) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val commonTags by repository.commonTags.collectAsState()
    val rotationMode by repository.imageRotationMode.collectAsState()

    var previewUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf("Choose a recipe picture, take one with the camera, or paste from the clipboard.")
    }
    var name by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var fullText by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf(setOf<String>()) }
    var autoTags by remember { mutableStateOf(listOf<String>()) }
    var parsedReady by remember { mutableStateOf(false) }
    var foodPicUri by remember { mutableStateOf<Uri?>(null) }

    fun applyParsed(parsed: ParsedRecipe, text: String) {
        name = parsed.name
        if (parsed.source.isNotBlank()) source = parsed.source
        reference = parsed.reference
        fullText = text
        autoTags = TagUtils.normalizeTags(parsed.tags)
        selectedTags = autoTags.toSet()
        parsedReady = true
        status = "Review the extracted details, then save."
    }

    fun processUri(uri: Uri) {
        scope.launch {
            busy = true
            status = "Reading text from picture…"
            runCatching {
                val lines = ocrService.extractLines(uri)
                val text = lines.joinToString("\n") { it.text }.ifBlank {
                    ocrService.extractText(uri)
                }
                val page = ocrService.detectPageNumber(uri)
                val parsed = RecipeParser.parse(text, lines, commonTags, source, page)
                previewUri = uri
                previewBitmap = null
                applyParsed(parsed, text)
            }.onFailure {
                status = "Could not read that image: ${it.message}"
            }
            busy = false
        }
    }

    fun processBitmap(bitmap: Bitmap, applyCaptureOrientation: Boolean = false) {
        scope.launch {
            busy = true
            status = "Reading text from picture…"
            runCatching {
                val oriented = if (applyCaptureOrientation) {
                    ImageOrientation.applyCaptureMode(bitmap, rotationMode)
                } else {
                    bitmap
                }
                val lines = ocrService.extractLines(oriented)
                val text = lines.joinToString("\n") { it.text }.ifBlank {
                    ocrService.extractText(oriented)
                }
                val page = ocrService.detectPageNumber(oriented)
                val parsed = RecipeParser.parse(text, lines, commonTags, source, page)
                previewBitmap = oriented
                previewUri = null
                applyParsed(parsed, text)
            }.onFailure {
                status = "Could not read image: ${it.message}"
            }
            busy = false
        }
    }

    fun rotatePreview() {
        scope.launch {
            busy = true
            status = "Rotating picture…"
            runCatching {
                when {
                    previewUri != null -> {
                        val rotated = withContext(Dispatchers.IO) {
                            ImageOrientation.rotateClockwise90(context, previewUri!!)
                        }
                        processUri(rotated)
                    }
                    previewBitmap != null -> {
                        val rotated = withContext(Dispatchers.IO) {
                            ImageOrientation.rotateClockwise90(previewBitmap!!)
                        }
                        processBitmap(rotated, applyCaptureOrientation = false)
                    }
                }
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

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) processUri(uri)
    }

    val legacyPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) processUri(uri)
    }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            scope.launch {
                status = "Preparing picture…"
                runCatching {
                    val oriented = withContext(Dispatchers.IO) {
                        ImageOrientation.applyCaptureMode(context, uri, rotationMode)
                    }
                    processUri(oriented)
                }.onFailure {
                    status = "Could not prepare picture: ${it.message}"
                }
            }
        } else if (!success) {
            status = "Camera capture cancelled."
        }
    }

    val foodPicPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) foodPicUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add recipe") },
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

            OutlinedButton(
                onClick = onAddBySource,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Add by new source")
            }

            Button(
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Choose picture")
            }

            OutlinedButton(
                onClick = { legacyPicker.launch("image/*") },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Browse files")
            }

            OutlinedButton(
                onClick = {
                    runCatching {
                        val uri = createCameraImageUri(context)
                        cameraUri = uri
                        takePicture.launch(uri)
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "Could not open camera: ${it.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Add by camera")
            }

            OutlinedButton(
                onClick = {
                    val bitmap = readClipboardImage(context)
                    if (bitmap == null) {
                        Toast.makeText(context, "No image found on the clipboard", Toast.LENGTH_SHORT).show()
                    } else {
                        processBitmap(bitmap, applyCaptureOrientation = true)
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Paste from clipboard")
            }

            if (busy) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            val model = previewUri ?: previewBitmap
            if (model != null) {
                RotatableImagePreview(
                    model = model,
                    contentDescription = "Recipe picture",
                    onRotate = { rotatePreview() },
                    rotateEnabled = !busy,
                    height = 220.dp,
                    contentScale = ContentScale.Fit
                )
            }

            if (parsedReady) {
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Source (book, blog, or free text)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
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
                Text(
                    "Optional photo of the dish — stored in food-pic and shown in the list.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            foodPicPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !busy
                    ) {
                        Text(if (foodPicUri == null) "Add food picture" else "Change food picture")
                    }
                    if (foodPicUri != null) {
                        TextButton(onClick = { foodPicUri = null }, enabled = !busy) {
                            Text("Remove")
                        }
                    }
                }

                Text("Tags", style = MaterialTheme.typography.titleSmall)
                FlowTagPicker(
                    allTags = TagUtils.normalizeTags(
                        CookingMethods.withoutMethodTags(
                            TagUtils.withoutTimeTags(commonTags + selectedTags)
                        )
                    ),
                    selected = selectedTags,
                    onToggle = { tag ->
                        val normalized = TagUtils.normalizeTag(tag)
                        if (TagUtils.isTimeTag(normalized) || CookingMethods.isMethodTag(normalized)) {
                            return@FlowTagPicker
                        }
                        selectedTags = if (TagUtils.containsTag(selectedTags, normalized)) {
                            selectedTags.filterNot { it.equals(normalized, ignoreCase = true) }.toSet()
                        } else {
                            TagUtils.normalizeTags(selectedTags + normalized).toSet()
                        }
                    }
                )
                OutlinedTextField(
                    value = fullText,
                    onValueChange = { fullText = it },
                    label = { Text("Full text") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            runCatching {
                                val parsed = ParsedRecipe(
                                    name = name.trim().ifBlank { "Untitled recipe" },
                                    source = source.trim(),
                                    reference = reference.trim(),
                                    fullText = fullText,
                                    tags = autoTags
                                )
                                val selected = TagUtils.normalizeTags(selectedTags)
                                val recipe = when {
                                    previewUri != null ->
                                        repository.importFromUri(
                                            previewUri!!, fullText, parsed, selected, foodPicUri
                                        )
                                    previewBitmap != null ->
                                        repository.importFromBitmap(
                                            previewBitmap!!, fullText, parsed, selected, foodPicUri
                                        )
                                    else -> error("No image selected")
                                }
                                onDone(recipe.id)
                            }.onFailure {
                                status = "Save failed: ${it.message}"
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save recipe")
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "Storage: ${repository.storagePathDescription()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FlowTagPicker(
    allTags: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        allTags.chunked(3).forEach { rowTags ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowTags.forEach { tag ->
                    FilterChip(
                        selected = selected.any { it.equals(tag, ignoreCase = true) },
                        onClick = { onToggle(tag) },
                        label = { Text(tag) }
                    )
                }
            }
        }
    }
}

private fun createCameraImageUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").also { it.mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
}

private fun readClipboardImage(context: Context): Bitmap? {
    val clipboard = ContextCompat.getSystemService(context, ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    val item = clip.getItemAt(0)
    val uri = item.uri
    if (uri != null) {
        return runCatching {
            OcrService(context).loadBitmap(uri)
        }.getOrNull()
    }
    return null
}
