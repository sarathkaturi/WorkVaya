package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.window.Dialog
import com.example.data.model.AppStrings
import com.example.data.model.VerificationStatus
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*

/**
 * Clean Customer-only Profile Screen.
 * Contains ONLY: photo, name, contact, location, saved items, activity summary,
 * "Become a Service Provider" application, Settings, Help & Support, and Sign Out.
 */
@Composable
fun ProfileScreen(
  viewModel: AuthViewModel,
  onOpenSettings: () -> Unit = {},
  onOpenNotifications: () -> Unit = {},
  onLogout: () -> Unit
) {
  val user by viewModel.currentUser.collectAsState()
  val digitalIdAvailable by viewModel.isDigitalIdAvailable.collectAsState()
  val activeUser = user ?: return
  val strings = AppStrings.forLanguage(activeUser.language)
  val jobs by WorkvayaRepository.jobs.collectAsState()
  val savedJobIds by WorkvayaRepository.savedJobIds.collectAsState()
  val applications by WorkvayaRepository.applications.collectAsState()
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val supportTickets by WorkvayaRepository.supportTickets.collectAsState()
  val contactPrivacy by WorkvayaRepository.contactPrivacy.collectAsState()
  var showMobileContact by remember { mutableStateOf(false) }

  var showLocationDialog by remember { mutableStateOf(false) }
  var showSavedDialog by remember { mutableStateOf(false) }
  var showDigitalId by remember { mutableStateOf(false) }
  var showPartnerApp by remember { mutableStateOf(false) }
  var showSupport by remember { mutableStateOf(false) }
  var bannerMsg by remember { mutableStateOf("") }

  if (showDigitalId && digitalIdAvailable) {
    DigitalIdDialog(user = activeUser, onDismiss = { showDigitalId = false })
  }

  val savedJobs = remember(jobs, savedJobIds) { jobs.filter { savedJobIds.contains(it.id) } }
  val myBookingsCount = remember(bookings, activeUser.id) {
    bookings.count { it.customerId == activeUser.id }
  }

  if (showLocationDialog) {
    LocationAndRadiusDialog(
      initialLocation = activeUser.location,
      isProviderMode = false,
      onSaveCustomerLocation = { loc, _ -> viewModel.updateLocation(loc) },
      onDismiss = { showLocationDialog = false }
    )
  }

  if (showSavedDialog) {
    Dialog(onDismissRequest = { showSavedDialog = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Saved Items (${savedJobs.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = { showSavedDialog = false }) { Icon(Icons.Filled.Close, contentDescription = "Close") }
          }
          if (savedJobs.isEmpty()) {
            EmptyStateView(
              icon = Icons.Filled.BookmarkBorder,
              title = "No saved items yet",
              message = "Bookmark jobs from Explore to view them here."
            )
          } else {
            LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              items(savedJobs, key = { it.id }) { job ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(job.title, style = MaterialTheme.typography.titleSmall)
                      Text("${job.employerName} • ${job.salaryText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { WorkvayaRepository.toggleSaveJob(job.id) }) {
                      Icon(Icons.Filled.BookmarkRemove, contentDescription = "Remove saved")
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showPartnerApp) {
    val hasPhoto = com.example.data.media.WorkvayaMediaManager.hasUploadedProfilePhoto(activeUser.id)
    val missing = activeUser.missingWorkerRequirements(hasPhoto)
    var businessName by remember { mutableStateOf(activeUser.companyName) }
    var category by remember { mutableStateOf(activeUser.businessCategory) }
    var experience by remember { mutableStateOf(activeUser.experienceSummary) }
    AlertDialog(
      onDismissRequest = { showPartnerApp = false },
      title = { Text("Activate Worker Mode") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            if (missing.isEmpty()) {
              "All worker requirements are satisfied. Worker mode activates automatically — no manual approval needed."
            } else {
              "Complete the following requirements to activate worker mode automatically:\n• ${missing.joinToString("\n• ")}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business / Provider Name (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
          OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Service Category (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
          OutlinedTextField(value = experience, onValueChange = { experience = it }, label = { Text("Experience Summary (Optional)") }, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(
          enabled = missing.isEmpty(),
          onClick = {
            viewModel.applyAsPartner(businessName.trim(), category.trim(), experience.trim())
            showPartnerApp = false
            bannerMsg = "Worker mode activated."
          }
        ) { Text("Activate Now") }
      },
      dismissButton = { TextButton(onClick = { showPartnerApp = false }) { Text("Close") } }
    )
  }

  if (showSupport) {
    var subject by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showSupport = false },
      title = { Text("Help & Support") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
          OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("How can we help?") })
        }
      },
      confirmButton = {
        Button(
          enabled = subject.isNotBlank() && msg.isNotBlank(),
          onClick = {
            WorkvayaRepository.createSupportTicket(subject.trim(), msg.trim())
            showSupport = false
            bannerMsg = "Support ticket submitted."
          }
        ) { Text("Send") }
      },
      dismissButton = { TextButton(onClick = { showSupport = false }) { Text("Cancel") } }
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
      // Clean light profile header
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
                onPhotoChanged = { newPath -> WorkvayaRepository.updateProfilePhoto(activeUser.id, newPath) }
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(activeUser.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (activeUser.email.isNotBlank()) {
                  Text(activeUser.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (activeUser.phone.isNotBlank()) {
                  Text("+91 ${activeUser.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                  if (activeUser.location.isSet) activeUser.location.shortLabel() else "Location not set",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary
                )
              }
            }
          }
        }
      }

      if (bannerMsg.isNotEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
          ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text(bannerMsg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
              IconButton(onClick = { bannerMsg = "" }) { Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp)) }
            }
          }
        }
      }

      // My Activity Summary
      item {
        WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
          ) {
            ActivityStat("Applications", "${applications.size}")
            ActivityStat("Bookings", "$myBookingsCount")
            ActivityStat("Saved", "${savedJobs.size}")
          }
        }
      }

      // Become a Service Provider (Automatic eligibility — no manual admin approval)
      item {
        val attachments by com.example.data.media.WorkvayaMediaManager.attachments.collectAsState()
        val hasPhoto = remember(attachments, activeUser.id) {
          com.example.data.media.WorkvayaMediaManager.hasUploadedProfilePhoto(activeUser.id)
        }
        val missing = activeUser.missingWorkerRequirements(hasPhoto)
        WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column(modifier = Modifier.weight(1f)) {
                Text("Offer Local Services", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                  if (missing.isEmpty()) {
                    "Your profile meets all worker requirements. Switch to Worker mode anytime."
                  } else {
                    "Complete: ${missing.joinToString(", ")} to activate worker mode automatically."
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            OutlinedButton(
              onClick = { showPartnerApp = true },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("apply_partner_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text(if (missing.isEmpty()) "Activate Worker Mode" else "Complete Worker Setup")
            }
          }
        }
      }

      // Menu
      item {
        WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Column(modifier = Modifier.padding(vertical = 4.dp)) {
            if (digitalIdAvailable) {
              ProfileMenuRow(Icons.Filled.Badge, "View Digital ID", "${activeUser.workVayaId} • Scannable QR & badges", Modifier.testTag("customer_digital_id_row")) {
                showDigitalId = true
              }
            }
            ProfileMenuRow(
              Icons.Filled.PhoneAndroid,
              "Mobile & Contact Privacy",
              if (contactPrivacy.phone.isNotBlank()) "${formatIndianPhoneDisplay(contactPrivacy.phone)} • Booking ${if (contactPrivacy.bookingContactConsent) "ON" else "OFF"}" else "Add +91 mobile number & contact consent",
              Modifier.testTag("customer_mobile_contact_row")
            ) {
              showMobileContact = true
            }
            com.example.ui.common.DirectPaymentHistory()
            ProfileMenuRow(Icons.Filled.LocationOn, "Location", if (activeUser.location.isSet) activeUser.location.shortLabel() else "Select your location") {
              showLocationDialog = true
            }
            ProfileMenuRow(Icons.Filled.Bookmark, "Saved Items", "${savedJobs.size} saved job(s)") {
              showSavedDialog = true
            }
            ProfileMenuRow(Icons.Filled.Notifications, "Notifications", "View updates and receipts") {
              onOpenNotifications()
            }
            ProfileMenuRow(Icons.Filled.Settings, "Settings", "Account, language, privacy & low data mode", Modifier.testTag("profile_settings_row")) {
              onOpenSettings()
            }
            ProfileMenuRow(Icons.Filled.SupportAgent, "Help & Support", "${supportTickets.size} ticket(s) submitted") {
              showSupport = true
            }
          }
        }
      }

      item {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
            shape = RoundedCornerShape(14.dp)
          ) {
            Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.signOut, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
  if (showMobileContact) {
    MobileContactDialog(
      user = activeUser,
      isWorkerCapable = activeUser.roles.any { it.name == "WORKER_PROVIDER" },
      onDismiss = { showMobileContact = false }
    )
  }
}

@Composable
private fun ActivityStat(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun ProfileMenuRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Surface(onClick = onClick, color = Color.Transparent, modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
