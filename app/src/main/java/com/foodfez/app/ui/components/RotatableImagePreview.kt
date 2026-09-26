package com.foodfez.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/** Image preview with a 90° clockwise rotate control. */
@Composable
fun RotatableImagePreview(
    model: Any?,
    contentDescription: String,
    onRotate: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
    contentScale: ContentScale = ContentScale.Fit,
    rotateEnabled: Boolean = true
) {
    if (model == null) return
    Box(modifier = modifier.fillMaxWidth()) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        )
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            IconButton(onClick = onRotate, enabled = rotateEnabled) {
                Icon(
                    Icons.AutoMirrored.Filled.RotateRight,
                    contentDescription = "Rotate 90 degrees clockwise"
                )
            }
        }
    }
}
