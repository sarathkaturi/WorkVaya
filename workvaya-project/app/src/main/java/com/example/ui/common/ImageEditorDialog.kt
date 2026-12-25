package com.example.ui.common

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.media.WorkvayaMediaManager
import com.example.ui.theme.WorkvayaBurgundy
import com.example.ui.theme.WorkvayaHeaderGradient
import com.example.ui.theme.WorkvayaRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Real-bitmap in-app Crop, Rotate & Preview dialog shared across all camera and gallery flows.
 * Applies exact rotation degrees and square/original crop before saving to private app storage.
 */
@Composable
fun ImageEditorDialog(
  sourceUri: Uri,
  title: String = "Preview & Adjust Photo",
  defaultCropSquare: Boolean = false,
  circularPreviewMask: Boolean = false,
  onRetake: (() -> Unit)? = null,
  onConfirm: (rotationDegrees: Int, cropSquare: Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  var rotation by remember(sourceUri) { mutableIntStateOf(0) }
  var cropSquare by remember(sourceUri) { mutableStateOf(defaultCropSquare) }
  var baseBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
  var loadError by remember(sourceUri) { mutableStateOf(false) }

  LaunchedEffect(sourceUri) {
    val decoded = withContext(Dispatchers.IO) {
      WorkvayaMediaManager.decodePreviewBitmap(context, sourceUri, maxDim = 960)
    }
    if (decoded == null) {
      loadError = true
    } else {
      baseBitmap = decoded
    }
  }

  val previewBitmap = remember(baseBitmap, rotation, cropSquare) {
    baseBitmap?.let {
      runCatching { WorkvayaMediaManager.transformBitmap(it, rotation, cropSquare) }.getOrNull()
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(WorkvayaHeaderGradient)
            .padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Crop, rotate, or retake before saving", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close editor", tint = Color.White)
          }
        }

        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(280.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(WorkvayaBurgundy.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center
          ) {
            when {
              loadError -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(40.dp))
                  Text("Could not preview this photo.", style = MaterialTheme.typography.bodySmall, color = Color.White)
                }
              }
              previewBitmap == null -> {
                CircularProgressIndicator(color = Color.White)
              }
              else -> {
                val imgModifier = if (circularPreviewMask) {
                  Modifier
                    .size(230.dp)
                    .clip(CircleShape)
                    .border(3.dp, Color.White, CircleShape)
                } else {
                  Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(12.dp))
                }
                Image(
                  bitmap = previewBitmap.asImageBitmap(),
                  contentDescription = "Edited photograph preview",
                  contentScale = if (cropSquare || circularPreviewMask) ContentScale.Crop else ContentScale.Fit,
                  modifier = imgModifier
                )
              }
            }
          }

          // Rotate & Crop Controls
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = { rotation = (rotation + 270) % 360 },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("photo_rotate_left_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Left", maxLines = 1)
            }
            OutlinedButton(
              onClick = { rotation = (rotation + 90) % 360 },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("photo_rotate_right_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Right", maxLines = 1)
            }
            FilterChip(
              selected = cropSquare,
              onClick = { cropSquare = !cropSquare },
              label = { Text(if (cropSquare) "1:1" else "Full", maxLines = 1) },
              leadingIcon = { Icon(Icons.Filled.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
              modifier = Modifier
                .height(48.dp)
                .testTag("photo_crop_toggle_button")
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (onRetake != null) {
              OutlinedButton(
                onClick = onRetake,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp),
                shape = RoundedCornerShape(14.dp)
              ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retake")
              }
            } else {
              OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp),
                shape = RoundedCornerShape(14.dp)
              ) {
                Text("Cancel")
              }
            }
            Button(
              onClick = { onConfirm(rotation, cropSquare) },
              enabled = previewBitmap != null && !loadError,
              colors = ButtonDefaults.buttonColors(containerColor = WorkvayaRed),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("photo_editor_confirm_button"),
              shape = RoundedCornerShape(14.dp)
            ) {
              Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Use Photo", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}
