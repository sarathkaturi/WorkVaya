package com.example.ui.common

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.data.media.MediaPurpose
import com.example.data.repository.WorkvayaRepository
import java.io.File

/**
 * Backwards-compatible wrapper around WorkvayaMediaPicker for Incident Reports, Returns, and Disputes.
 * Now automatically includes Android Photo Picker (Gallery), Crop/Rotate, Multi-photo support,
 * Upload Progress, Retry, and Private Evidence access control.
 */
@Composable
fun IncidentPhotoCapture(
  capturedUri: Uri?,
  onPhotoCaptured: (Uri?) -> Unit,
  modifier: Modifier = Modifier,
  title: String = "Incident Evidence Photo",
  entityRef: String = "evidence_${title.hashCode()}",
  purpose: MediaPurpose = MediaPurpose.INCIDENT_REPORT,
  maxPhotos: Int = 4
) {
  val ownerId = WorkvayaRepository.currentUser.value?.id ?: "u_1"
  WorkvayaMediaPicker(
    ownerUserId = ownerId,
    entityRef = entityRef,
    purpose = purpose,
    title = title,
    subtitle = "Private evidence — never shown on public profiles.",
    maxPhotos = maxPhotos,
    allowMultiple = maxPhotos > 1,
    showPrivacyBadge = true,
    modifier = modifier,
    onAttachmentsChanged = { list ->
      val first = list.firstOrNull()
      if (first != null) {
        onPhotoCaptured(Uri.fromFile(File(first.localPath)))
      } else if (capturedUri != null) {
        onPhotoCaptured(null)
      }
    }
  )
}
