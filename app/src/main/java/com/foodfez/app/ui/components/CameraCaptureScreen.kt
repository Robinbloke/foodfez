package com.foodfez.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.foodfez.app.data.ImageOrientation
import com.foodfez.app.data.ImageRotationMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

/**
 * In-app camera with a confirm step (Retry / OK) that includes a rotate control.
 * Replaces the system camera app so orientation can be fixed before OCR.
 */
@Composable
fun CameraCaptureHost(
    visible: Boolean,
    rotationMode: ImageRotationMode,
    onPhotoAccepted: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            CameraCaptureScreen(
                rotationMode = rotationMode,
                onPhotoAccepted = onPhotoAccepted,
                onCancel = onDismiss
            )
        }
    }
}

@Composable
fun CameraCaptureScreen(
    rotationMode: ImageRotationMode,
    onPhotoAccepted: (Uri) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var reviewUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (!granted) {
            Toast.makeText(context, "Camera permission is required", Toast.LENGTH_LONG).show()
            onCancel()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun prepareReview(rawUri: Uri) {
        scope.launch {
            busy = true
            status = "Preparing picture…"
            runCatching {
                val oriented = withContext(Dispatchers.IO) {
                    ImageOrientation.applyCaptureMode(context, rawUri, rotationMode)
                }
                reviewUri = oriented
                status = null
            }.onFailure {
                status = "Could not prepare picture: ${it.message}"
                Toast.makeText(context, status, Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }

    fun rotateReview() {
        val uri = reviewUri ?: return
        scope.launch {
            busy = true
            status = "Rotating…"
            runCatching {
                reviewUri = withContext(Dispatchers.IO) {
                    ImageOrientation.rotateClockwise90(context, uri)
                }
                status = null
            }.onFailure {
                status = "Could not rotate: ${it.message}"
                Toast.makeText(context, status, Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
            }
            Text(
                if (reviewUri == null) "Take picture" else "Confirm picture",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
        }

        when {
            !hasPermission -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Waiting for camera permission…")
                }
            }
            reviewUri != null -> {
                CameraConfirmPane(
                    imageUri = reviewUri!!,
                    busy = busy,
                    status = status,
                    onRotate = { rotateReview() },
                    onRetry = {
                        reviewUri = null
                        status = null
                    },
                    onOk = {
                        val uri = reviewUri ?: return@CameraConfirmPane
                        onPhotoAccepted(uri)
                    }
                )
            }
            else -> {
                CameraLivePreview(
                    busy = busy,
                    status = status,
                    onCaptured = { prepareReview(it) },
                    onError = { msg ->
                        status = msg
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                )
            }
        }
    }
}

@Composable
private fun CameraConfirmPane(
    imageUri: Uri,
    busy: Boolean,
    status: String?,
    onRotate: () -> Unit,
    onRetry: () -> Unit,
    onOk: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = imageUri,
                contentDescription = "Captured picture",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            if (busy) {
                CircularProgressIndicator()
            }
        }

        if (status != null) {
            Text(status, style = MaterialTheme.typography.bodyMedium)
        }

        TextButton(
            onClick = onRotate,
            enabled = !busy,
            modifier = Modifier.align(Alignment.End)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.RotateRight,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("Rotate 90°", style = MaterialTheme.typography.titleMedium)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onRetry,
                enabled = !busy,
                modifier = Modifier.weight(1f)
            ) {
                Text("Retry")
            }
            Button(
                onClick = onOk,
                enabled = !busy,
                modifier = Modifier.weight(1f)
            ) {
                Text("OK")
            }
        }
    }
}

@Composable
private fun CameraLivePreview(
    busy: Boolean,
    status: String?,
    onCaptured: (Uri) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val imageCapture = remember { ImageCapture.Builder().build() }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var binding by remember { mutableStateOf(false) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            runCatching {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also { previewUseCase ->
                    previewUseCase.setSurfaceProvider(previewView.surfaceProvider)
                }
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
                binding = true
            }.onFailure {
                onError("Could not start camera: ${it.message}")
            }
        }, mainExecutor)
        onDispose {
            cameraProvider?.unbindAll()
            cameraExecutor.shutdown()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
            if (!binding || busy) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
        if (status != null) {
            Text(
                status,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            Button(
                onClick = {
                    if (busy || !binding) return@Button
                    val dir = File(context.cacheDir, "camera").also { it.mkdirs() }
                    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
                    val output = ImageCapture.OutputFileOptions.Builder(file).build()
                    imageCapture.takePicture(
                        output,
                        cameraExecutor,
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                val uri = outputFileResults.savedUri
                                    ?: FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                ContextCompat.getMainExecutor(context).execute {
                                    onCaptured(uri)
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                ContextCompat.getMainExecutor(context).execute {
                                    onError("Capture failed: ${exception.message}")
                                }
                            }
                        }
                    )
                },
                enabled = binding && !busy,
                modifier = Modifier.height(56.dp)
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Capture")
            }
        }
    }
}
