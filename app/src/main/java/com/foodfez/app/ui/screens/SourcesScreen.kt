package com.foodfez.app.ui.screens

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.foodfez.app.data.ImageOrientation
import com.foodfez.app.data.OcrService
import com.foodfez.app.data.RecipeParser
import com.foodfez.app.data.RecipeRepository
import com.foodfez.app.data.SourceEntry
import com.foodfez.app.data.TitleDisplay
import com.foodfez.app.data.TitleDisplayStyle
import com.foodfez.app.ui.components.RotatableImagePreview
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(
    repository: RecipeRepository,
    ocrService: OcrService,
    onBack: () -> Unit,
    onSelectSource: (String) -> Unit
) {
    val sources by repository.sources.collectAsState()
    val recipes by repository.recipes.collectAsState()
    val titleStyle by repository.titleDisplayStyle.collectAsState()
    var editing by remember { mutableStateOf<SourceEntry?>(null) }
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sources") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add source")
            }
        }
    ) { padding ->
        if (sources.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No sources yet.\nTap + to add one with a picture.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 12.dp,
                    top = 12.dp,
                    end = 12.dp,
                    bottom = 54.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sources, key = { it.id }) { source ->
                    val count = recipes.count {
                        it.source.equals(source.name, ignoreCase = true)
                    }
                    SourceRow(
                        source = source,
                        imageFile = repository.sourceImageFile(source),
                        recipeCount = count,
                        titleStyle = titleStyle,
                        onSelect = { onSelectSource(source.name) },
                        onEdit = { editing = source }
                    )
                }
            }
        }
    }

    if (adding) {
        AddSourceDialog(
            repository = repository,
            ocrService = ocrService,
            onDismiss = { adding = false },
            onSaved = { adding = false }
        )
    }

    editing?.let { source ->
        EditSourceDialog(
            source = source,
            repository = repository,
            onDismiss = { editing = null },
            onSaved = { editing = null }
        )
    }
}

@Composable
private fun SourceRow(
    source: SourceEntry,
    imageFile: java.io.File?,
    recipeCount: Int,
    titleStyle: TitleDisplayStyle,
    onSelect: () -> Unit,
    onEdit: () -> Unit
) {
    val displayName = TitleDisplay.format(source.name, titleStyle)
    Card(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (imageFile != null) {
                AsyncImage(
                    model = imageFile,
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (recipeCount == 1) "1 recipe" else "$recipeCount recipes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Settings, contentDescription = "Edit source")
            }
        }
    }
}

@Composable
private fun AddSourceDialog(
    repository: RecipeRepository,
    ocrService: OcrService,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rotationMode by repository.imageRotationMode.collectAsState()
    var name by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var readingTitle by remember { mutableStateOf(false) }

    fun guessNameFromPicture(uri: Uri) {
        scope.launch {
            readingTitle = true
            runCatching {
                val lines = ocrService.extractLines(uri)
                RecipeParser.parseSourceName(lines)
            }.onSuccess { guessed ->
                if (guessed.isNotBlank()) name = guessed
            }.onFailure {
                Toast.makeText(
                    context,
                    "Could not read title: ${it.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
            readingTitle = false
        }
    }

    fun rotatePicture() {
        val uri = imageUri ?: return
        scope.launch {
            readingTitle = true
            runCatching {
                val rotated = withContext(Dispatchers.IO) {
                    ImageOrientation.rotateClockwise90(context, uri)
                }
                imageUri = rotated
                guessNameFromPicture(rotated)
            }.onFailure {
                readingTitle = false
                Toast.makeText(context, "Could not rotate: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageUri = uri
            guessNameFromPicture(uri)
        }
    }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            scope.launch {
                runCatching {
                    val oriented = withContext(Dispatchers.IO) {
                        ImageOrientation.applyCaptureMode(context, uri, rotationMode)
                    }
                    imageUri = oriented
                    guessNameFromPicture(oriented)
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

    fun launchCamera() {
        runCatching {
            val uri = createSourceCameraUri(context)
            cameraUri = uri
            takePicture.launch(uri)
        }.onFailure {
            Toast.makeText(context, "Camera error: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add source") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    supportingText = {
                        if (readingTitle) {
                            Text("Reading title from picture…")
                        } else {
                            Text("Add a picture to guess the name from the cover.")
                        }
                    }
                )
                Text("Picture", style = MaterialTheme.typography.titleSmall)
                SourcePicturePreview(
                    preview = imageUri,
                    onRotate = if (imageUri != null) ({ rotatePicture() }) else null,
                    rotateEnabled = !readingTitle
                )
                if (readingTitle) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Reading title…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !readingTitle
                    ) {
                        Text(if (imageUri == null) "Add picture" else "Change")
                    }
                    OutlinedButton(onClick = { launchCamera() }, enabled = !readingTitle) {
                        Text("Camera")
                    }
                    if (imageUri != null) {
                        TextButton(
                            onClick = { imageUri = null },
                            enabled = !readingTitle
                        ) { Text("Remove") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !readingTitle,
                onClick = {
                    val trimmed = name.trim()
                    val uri = imageUri
                    when {
                        trimmed.isEmpty() -> {
                            Toast.makeText(context, "Enter a source name", Toast.LENGTH_SHORT).show()
                        }
                        uri == null -> {
                            Toast.makeText(context, "Add a picture", Toast.LENGTH_SHORT).show()
                        }
                        repository.findSourceByName(trimmed) != null -> {
                            Toast.makeText(
                                context,
                                "A source named \"$trimmed\" already exists",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        else -> {
                            runCatching {
                                repository.ensureSource(trimmed, uri)
                            }.onSuccess {
                                onSaved()
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    it.message ?: "Save failed",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditSourceDialog(
    source: SourceEntry,
    repository: RecipeRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recipes by repository.recipes.collectAsState()
    val rotationMode by repository.imageRotationMode.collectAsState()
    var name by remember(source.id) { mutableStateOf(source.name) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var clearImage by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var rotating by remember { mutableStateOf(false) }

    val isEmpty = remember(source.name, recipes) {
        recipes.none { it.source.equals(source.name, ignoreCase = true) }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageUri = uri
            clearImage = false
        }
    }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            scope.launch {
                runCatching {
                    val oriented = withContext(Dispatchers.IO) {
                        ImageOrientation.applyCaptureMode(context, uri, rotationMode)
                    }
                    imageUri = oriented
                    clearImage = false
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

    fun launchCamera() {
        runCatching {
            val uri = createSourceCameraUri(context)
            cameraUri = uri
            takePicture.launch(uri)
        }.onFailure {
            Toast.makeText(context, "Camera error: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun rotatePicture() {
        val current = imageUri
        if (current != null) {
            scope.launch {
                rotating = true
                runCatching {
                    imageUri = withContext(Dispatchers.IO) {
                        ImageOrientation.rotateClockwise90(context, current)
                    }
                    clearImage = false
                }.onFailure {
                    Toast.makeText(context, "Could not rotate: ${it.message}", Toast.LENGTH_LONG).show()
                }
                rotating = false
            }
            return
        }
        // Rotate existing on-disk source image into a new cache URI.
        val file = repository.sourceImageFile(source) ?: return
        if (!file.exists()) return
        scope.launch {
            rotating = true
            runCatching {
                imageUri = withContext(Dispatchers.IO) {
                    ImageOrientation.rotateClockwise90(context, file)
                }
                clearImage = false
            }.onFailure {
                Toast.makeText(context, "Could not rotate: ${it.message}", Toast.LENGTH_LONG).show()
            }
            rotating = false
        }
    }

    val previewModel: Any? = when {
        imageUri != null -> imageUri
        !clearImage -> repository.sourceImageFile(source)
        else -> null
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete source?") },
            text = {
                Text("This deletes the source and its picture from the catalog.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        runCatching {
                            repository.deleteSource(source.id)
                        }.onSuccess {
                            confirmDelete = false
                            onSaved()
                        }.onFailure {
                            confirmDelete = false
                            Toast.makeText(
                                context,
                                it.message ?: "Delete failed",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                ) { Text("Delete source") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit source") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text("Picture", style = MaterialTheme.typography.titleSmall)
                SourcePicturePreview(
                    preview = previewModel,
                    onRotate = if (previewModel != null) ({ rotatePicture() }) else null,
                    rotateEnabled = !rotating
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Text(if (previewModel == null) "Add picture" else "Change")
                    }
                    OutlinedButton(onClick = { launchCamera() }) {
                        Text("Camera")
                    }
                    if (previewModel != null) {
                        TextButton(
                            onClick = {
                                imageUri = null
                                clearImage = true
                            }
                        ) { Text("Remove") }
                    }
                }
                if (isEmpty) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("Delete source", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    runCatching {
                        repository.updateSource(
                            sourceId = source.id,
                            newName = name,
                            imageUri = imageUri,
                            clearImage = clearImage
                        )
                    }.onSuccess {
                        onSaved()
                    }.onFailure {
                        Toast.makeText(context, it.message ?: "Save failed", Toast.LENGTH_LONG).show()
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SourcePicturePreview(
    preview: Any?,
    onRotate: (() -> Unit)? = null,
    rotateEnabled: Boolean = true
) {
    if (preview != null) {
        if (onRotate != null) {
            RotatableImagePreview(
                model = preview,
                contentDescription = "Source picture",
                onRotate = onRotate,
                rotateEnabled = rotateEnabled,
                height = 140.dp,
                contentScale = ContentScale.Crop
            )
        } else {
            AsyncImage(
                model = preview,
                contentDescription = "Source picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
        }
    }
}

private fun createSourceCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").also { it.mkdirs() }
    val file = File(dir, "source_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
