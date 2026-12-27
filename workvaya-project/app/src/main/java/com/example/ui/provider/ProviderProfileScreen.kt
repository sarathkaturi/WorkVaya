package com.example.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaPurpose
import com.example.data.model.AvailabilityStatus
import com.example.data.model.VerificationStatus
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*

/**
 * Dedicated Service Provider Profile:
 * photo, name & profession, real verification status, skills & certs,
 * work experience, portfolio, MapLibre service areas, availability,
 * Digital ID, Settings, Sign Out.
 */
@Composable
fun ProviderProfileScreen(
  viewModel: AuthViewModel,
  onOpenSettings: () -> Unit = {},
  onLogout: () -> Unit
) {
  val user by viewModel.currentUser.collectAsState()
  val digitalIdAvailable by viewModel.isDigitalIdAvailable.collectAsState()
  val activeUser = user ?: return

  var showDigitalId by remember { mutableStateOf(false) }
  var showServiceArea by remember { mutableStateOf(false) }
  var showAddSkill by remember { mutableStateOf(false) }
  var showAddCert by remember { mutableStateOf(false) }
  var showMobileContact by remember { mutableStateOf(false) }
  val contactPrivacy by WorkvayaRepository.contactPrivacy.collectAsState()

  if (showDigitalId && digitalIdAvailable) DigitalIdDialog(user = activeUser, onDismiss = { showDigitalId = false })
  if (showServiceArea) {
    LocationAndRadiusDialog(
      initialLocation = activeUser.location,
      initialRadiusKm = activeUser.serviceAreas.firstOrNull()?.radiusKm ?: 10,
      isProviderMode = true,
      existingServiceAreas = activeUser.serviceAreas,
      onSaveCustomerLocation = { updated, _ -> viewModel.updateLocation(updated) },
      onAddServiceArea = { viewModel.addServiceArea(it) },
      onRemoveServiceArea = { viewModel.removeServiceArea(it) },
      onDismiss = { showServiceArea = false }
    )
  }

  if (showAddSkill) {
    var sName by remember { mutableStateOf("") }
    var sCat by remember { mutableStateOf("Service") }
    AlertDialog(
      onDismissRequest = { showAddSkill = false },
      title = { Text("Add Skill") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("Skill name") })
          OutlinedTextField(value = sCat, onValueChange = { sCat = it }, label = { Text("Category") })
        }
      },
      confirmButton = {
        Button(onClick = {
          if (sName.isNotBlank()) WorkvayaRepository.addSkill(sName, sCat, "Intermediate")
          showAddSkill = false
        }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showAddSkill = false }) { Text("Cancel") } }
    )
  }

  if (showAddCert) {
    var title by remember { mutableStateOf("") }
    var issuer by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddCert = false },
      title = { Text("Add Certificate") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Certificate title") })
          OutlinedTextField(value = issuer, onValueChange = { issuer = it }, label = { Text("Issuer") })
        }
      },
      confirmButton = {
        Button(onClick = {
          if (title.isNotBlank()) WorkvayaRepository.addCertificate(title, issuer, "2026")
          showAddCert = false
        }) { Text("Add") }
      },
      dismissButton = { TextButton(onClick = { showAddCert = false }) { Text("Cancel") } }
    )
  }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Clean light header
      item {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 2.dp,
          shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
              WorkvayaAvatar(
                userId = activeUser.id,
                displayName = activeUser.name,
                size = 64.dp,
                editable = true,
                onPhotoChanged = { path -> WorkvayaRepository.updateProfilePhoto(activeUser.id, path) }
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(activeUser.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                  activeUser.companyName.ifBlank { activeUser.headline.ifBlank { "Service Provider" } },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  when (activeUser.businessVerificationStatus) {
                    VerificationStatus.VERIFIED -> VerifiedBadge("Verified Partner")
                    VerificationStatus.PENDING -> StatusPill("Verification Pending")
                    VerificationStatus.REJECTED -> StatusPill("Action Needed", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                    VerificationStatus.NOT_STARTED -> StatusPill("Identity: Not Verified")
                  }
                  if (activeUser.rating > 0.0) RatingBadge(rating = activeUser.rating)
                }
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (digitalIdAvailable) {
                OutlinedButton(
                  onClick = { showDigitalId = true },
                  modifier = Modifier.weight(1f).height(48.dp).testTag("provider_digital_id_btn"),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Digital ID")
                }
              }
              OutlinedButton(
                onClick = { showServiceArea = true },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Service Area")
              }
            }
          }
        }
      }

      // Worker eligibility guidance
      item {
        val attachments by com.example.data.media.WorkvayaMediaManager.attachments.collectAsState()
        val remoteUrls by com.example.data.media.WorkvayaMediaManager.remoteProfilePhotoUrls.collectAsState()
        val hasPublicPhoto = remember(attachments, remoteUrls, activeUser.id) {
          com.example.data.media.WorkvayaMediaManager.hasUploadedProfilePhoto(activeUser.id)
        }
        val missing = activeUser.missingWorkerRequirements(hasPublicPhoto)
        if (missing.isNotEmpty()) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
              Text(
                "To activate worker services, complete: ${missing.joinToString(", ")}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
              )
            }
          }
        }
      }

      // Availability
      item {
        WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Availability", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(AvailabilityStatus.providerOptions) { st ->
                FilterChip(
                  selected = activeUser.availabilityStatus == st,
                  onClick = { WorkvayaRepository.updateAvailabilityStatus(st) },
                  label = { Text(st.label) },
                  modifier = Modifier.heightIn(min = 48.dp)
                )
              }
            }
          }
        }
      }

      // Skills, Certificates & Experience
      item {
        WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Skills (${activeUser.skills.size})", "+ Add", { showAddSkill = true })
            if (activeUser.skills.isEmpty()) {
              Text("No skills added yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
              activeUser.skills.forEach { sk ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(sk.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                  StatusPill(sk.level)
                }
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SectionHeader("Certificates (${activeUser.certificates.size})", "+ Add", { showAddCert = true })
            if (activeUser.certificates.isEmpty()) {
              Text("No certificates uploaded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
              activeUser.certificates.forEach { c ->
                Text("${c.title} • ${c.issuer} (${c.year})", style = MaterialTheme.typography.bodySmall)
              }
            }
            if (activeUser.experienceSummary.isNotBlank()) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
              Text("Work Experience", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(activeUser.experienceSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }

      // Settings & Sign Out
      item {
        WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Surface(onClick = { showMobileContact = true }, color = Color.Transparent, modifier = Modifier.fillMaxWidth().testTag("provider_mobile_contact_row")) {
              Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                  Text("Mobile & Contact Privacy", style = MaterialTheme.typography.titleSmall)
                  Text(
                    if (contactPrivacy.phone.isNotBlank()) "${formatIndianPhoneDisplay(contactPrivacy.phone)} • Booking ${if (contactPrivacy.bookingContactConsent) "ON" else "OFF"}" else "Add +91 mobile number & contact consent",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Surface(onClick = onOpenSettings, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                  Text("Settings", style = MaterialTheme.typography.titleSmall)
                  Text("Account, language, privacy & support", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }

      item {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("provider_sign_out_button"),
            shape = RoundedCornerShape(14.dp)
          ) {
            Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sign Out", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
  if (showMobileContact) {
    MobileContactDialog(
      user = activeUser,
      isWorkerCapable = true,
      onDismiss = { showMobileContact = false }
    )
  }
}
