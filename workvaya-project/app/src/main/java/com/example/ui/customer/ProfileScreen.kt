package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*
import com.example.ui.theme.WorkvayaGoldBright
import com.example.ui.theme.WorkvayaNavy
import com.example.ui.theme.WorkvayaNavyElevated

@Composable
fun ProfileScreen(
  viewModel: AuthViewModel,
  onLogout: () -> Unit
) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return
  val strings = AppStrings.forLanguage(activeUser.language)
  val earnings by WorkvayaRepository.earnings.collectAsState()
  val emailPrefs by WorkvayaRepository.emailPreferences.collectAsState()
  val supportTickets by WorkvayaRepository.supportTickets.collectAsState()

  var showDigitalId by remember { mutableStateOf(false) }
  var showRoleSwitcher by remember { mutableStateOf(false) }
  var showLangDialog by remember { mutableStateOf(false) }
  var showLocationDialog by remember { mutableStateOf(false) }
  var showAddSkill by remember { mutableStateOf(false) }
  var showAddCert by remember { mutableStateOf(false) }
  var showSupport by remember { mutableStateOf(false) }
  var showEmailPrefs by remember { mutableStateOf(false) }
  var showSecurityDialog by remember { mutableStateOf(false) }
  var showPublicPreview by remember { mutableStateOf(false) }

  if (showDigitalId) DigitalIdDialog(user = activeUser, onDismiss = { showDigitalId = false })
  if (showRoleSwitcher) {
    RoleSwitcherDialog(
      user = activeUser,
      onSwitchRole = { viewModel.switchRole(it) },
      onAddRole = { viewModel.addRole(it) },
      onSignOut = onLogout,
      onDismiss = { showRoleSwitcher = false }
    )
  }
  if (showLangDialog) LanguageSelectorDialog(activeUser.language, { viewModel.updateLanguage(it) }, { showLangDialog = false })
  if (showLocationDialog) LocationPickerDialog(activeUser.location, { viewModel.updateLocation(it) }, { showLocationDialog = false })

  if (showAddSkill) {
    var sName by remember { mutableStateOf("") }
    var sCat by remember { mutableStateOf("Technical") }
    var sLevel by remember { mutableStateOf("Intermediate") }
    AlertDialog(
      onDismissRequest = { showAddSkill = false },
      title = { Text("Add Skill to Passport") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("Skill name") })
          OutlinedTextField(value = sCat, onValueChange = { sCat = it }, label = { Text("Category") })
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Beginner", "Intermediate", "Expert").forEach { lvl ->
              FilterChip(selected = sLevel == lvl, onClick = { sLevel = lvl }, label = { Text(lvl) })
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          WorkvayaRepository.addSkill(sName, sCat, sLevel)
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
          OutlinedTextField(value = issuer, onValueChange = { issuer = it }, label = { Text("Issuer (e.g. NCVT / Skill India)") })
        }
      },
      confirmButton = {
        Button(onClick = {
          WorkvayaRepository.addCertificate(title, issuer, "2026")
          showAddCert = false
        }) { Text("Add") }
      },
      dismissButton = { TextButton(onClick = { showAddCert = false }) { Text("Cancel") } }
    )
  }

  if (showSupport) {
    var subject by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showSupport = false },
      title = { Text("Help & Support Ticket") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") })
          OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("Describe your issue") })
        }
      },
      confirmButton = {
        Button(onClick = {
          if (subject.isNotBlank() && msg.isNotBlank()) {
            WorkvayaRepository.createSupportTicket(subject, msg)
            showSupport = false
          }
        }) { Text("Submit") }
      },
      dismissButton = { TextButton(onClick = { showSupport = false }) { Text("Cancel") } }
    )
  }

  if (showEmailPrefs) {
    Dialog(onDismissRequest = { showEmailPrefs = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Email Preference Centre", style = MaterialTheme.typography.titleLarge)
          Text("Essential security & transaction alerts remain active for compliance.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          PrefSwitchRow("Booking updates", emailPrefs.bookingEmails) { WorkvayaRepository.updateEmailPreferences(emailPrefs.copy(bookingEmails = it)) }
          PrefSwitchRow("Payment receipts", emailPrefs.paymentEmails) { WorkvayaRepository.updateEmailPreferences(emailPrefs.copy(paymentEmails = it)) }
          PrefSwitchRow("Service notifications", emailPrefs.serviceUpdates) { WorkvayaRepository.updateEmailPreferences(emailPrefs.copy(serviceUpdates = it)) }
          PrefSwitchRow("Promotional offers", emailPrefs.promotionalEmails) { WorkvayaRepository.updateEmailPreferences(emailPrefs.copy(promotionalEmails = it)) }
          PrefSwitchRow("Newsletters", emailPrefs.newsletterEmails) { WorkvayaRepository.updateEmailPreferences(emailPrefs.copy(newsletterEmails = it)) }
          Button(onClick = { showEmailPrefs = false }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Save Preferences") }
        }
      }
    }
  }

  if (showSecurityDialog) {
    Dialog(onDismissRequest = { showSecurityDialog = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Account Security & Sessions", style = MaterialTheme.typography.titleLarge)
          Text("One verified WORKVAYA identity across all roles.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          StatusPill("Email: ${activeUser.email}", icon = Icons.Filled.Email)
          StatusPill("Mobile: +91 ${activeUser.phone}", icon = Icons.Filled.PhoneAndroid)
          StatusPill("Current session: Android app (Active)", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Filled.VerifiedUser)
          Text("To link Google or deactivate your account in production, server-side re-authentication is required.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showSecurityDialog = false }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Close") }
            Button(
              onClick = { showSecurityDialog = false; onLogout() },
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Sign Out") }
          }
        }
      }
    }
  }

  if (showPublicPreview) {
    Dialog(onDismissRequest = { showPublicPreview = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Public Profile Preview", style = MaterialTheme.typography.titleLarge)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WorkvayaAvatar(userId = activeUser.id, displayName = activeUser.name, size = 50.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(activeUser.name, style = MaterialTheme.typography.titleMedium)
              Text("${activeUser.headline} • ${activeUser.location.cityOrVillage}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RatingBadge(rating = activeUser.rating, count = activeUser.completedJobsCount)
            StatusPill(activeUser.availabilityStatus.label)
          }
          Text("Skills: ${activeUser.skills.joinToString(", ") { it.name }}", style = MaterialTheme.typography.bodySmall)
          Text("Private evidence, verification documents, and contact numbers never appear on your public profile.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Button(onClick = { showPublicPreview = false }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Done") }
        }
      }
    }
  }

  val totalSettled = earnings.filter { it.status == "SETTLED" }.sumOf { it.netPayout }
  val totalPending = earnings.filter { it.status == "PENDING" }.sumOf { it.netPayout }

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Digital Identity Header
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
          .background(com.example.ui.theme.WorkvayaHeaderGradient)
          .statusBarsPadding()
          .padding(20.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            WorkvayaAvatar(
              userId = activeUser.id,
              displayName = activeUser.name,
              size = 64.dp,
              onGradientSurface = true,
              editable = true,
              onPhotoChanged = { newPath -> WorkvayaRepository.updateProfilePhoto(activeUser.id, newPath) }
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(activeUser.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
              Text(activeUser.workVayaId, style = MaterialTheme.typography.labelMedium, color = WorkvayaGoldBright)
              Text(activeUser.headline, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            }
            IconButton(onClick = { showDigitalId = true }, modifier = Modifier.testTag("open_digital_id")) {
              Icon(Icons.Filled.QrCode2, contentDescription = strings.digitalId, tint = Color.White)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VerifiedBadge(if (activeUser.idVerificationStatus == VerificationStatus.VERIFIED) "ID Verified" else "Review Pending")
            StatusPill("${activeUser.profileCompletionPercent}% Complete", Color.White.copy(alpha = 0.16f), Color.White)
            StatusPill("★ ${activeUser.rating}", Color.White.copy(alpha = 0.16f), Color.White)
          }
          WorkvayaWhitePillButton(
            text = "VIEW DIGITAL ID CARD",
            onClick = { showDigitalId = true },
            outlined = false,
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }

    // Real-Time Availability Engine
    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Real-Time Availability", style = MaterialTheme.typography.titleMedium)
            StatusPill(
              activeUser.availabilityStatus.label,
              if (activeUser.availabilityStatus == AvailabilityStatus.AVAILABLE_NOW) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
              if (activeUser.availabilityStatus == AvailabilityStatus.AVAILABLE_NOW) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AvailabilityStatus.entries.size) { idx ->
              val st = AvailabilityStatus.entries[idx]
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

    // Earnings & Payment Summary
    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Earnings & Payment Records", style = MaterialTheme.typography.titleMedium)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.weight(1f)) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text("Settled Net", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text("₹${String.format("%.0f", totalSettled)}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
              }
            }
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.weight(1f)) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text("Pending Payout", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text("₹${String.format("%.0f", totalPending)}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
              }
            }
          }
          Text("Processed through authorized payment partner • No unlicensed escrow.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }

    // Skill Passport
    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader("Skill Passport (${activeUser.skills.size})", "+ Add", { showAddSkill = true })
          activeUser.skills.forEach { sk ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(sk.name, style = MaterialTheme.typography.titleSmall)
                Text("${sk.category} • ${sk.level} • ${sk.endorsements} endorsements", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (sk.isVerified) VerifiedBadge("Verified") else StatusPill(sk.level)
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
          SectionHeader("Certificates (${activeUser.certificates.size})", "+ Add", { showAddCert = true })
          activeUser.certificates.forEach { cert ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(cert.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("${cert.issuer} • ${cert.year}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }

    // Proof of Work & Portfolio Media
    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Proof of Work (${activeUser.completedJobsCount} Completed)", style = MaterialTheme.typography.titleMedium)
          activeUser.portfolio.forEach { pf ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(pf.title, style = MaterialTheme.typography.titleSmall)
                Text(pf.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text(pf.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          WorkvayaMediaPicker(
            ownerUserId = activeUser.id,
            entityRef = "portfolio:${activeUser.id}",
            purpose = com.example.data.media.MediaPurpose.PORTFOLIO_ITEM,
            title = "Portfolio & Work Sample Photos",
            subtitle = "Add real project photos from Camera or Gallery",
            maxPhotos = 6,
            allowMultiple = true
          )
          WorkvayaMediaPicker(
            ownerUserId = activeUser.id,
            entityRef = "verification:${activeUser.id}",
            purpose = com.example.data.media.MediaPurpose.VERIFICATION_DOC,
            title = "Verification Documents (Private)",
            subtitle = "ID or license photos stay strictly restricted — never public.",
            maxPhotos = 2,
            allowMultiple = true
          )
        }
      }
    }

    // Account, Privacy & Preferences Menu
    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
          ProfileActionRow(Icons.Filled.SwapHoriz, strings.switchRole, "Active: ${activeUser.activeRole.displayName} (${activeUser.roles.size} roles)") { showRoleSwitcher = true }
          ProfileActionRow(Icons.Filled.Language, "Language (Instant / RTL)", "${activeUser.language.nativeName} (${activeUser.language.displayName})") { showLangDialog = true }
          ProfileActionRow(Icons.Filled.LocationOn, "Location", activeUser.location.shortLabel()) { showLocationDialog = true }
          ProfileActionRow(
            Icons.Filled.DataSaverOn,
            "Rural-Friendly / Low-Data Mode",
            if (activeUser.ruralModeEnabled) "ON • Lightweight cards & retry mode" else "OFF • Standard mode"
          ) { WorkvayaRepository.toggleRuralMode() }
          ProfileActionRow(
            Icons.Filled.Radar,
            "Opportunity Radar Alerts",
            "Frequency: ${activeUser.radarFrequency.label}"
          ) {
            val all = RadarFrequency.entries
            val next = all[(all.indexOf(activeUser.radarFrequency) + 1) % all.size]
            WorkvayaRepository.updateRadarFrequency(next)
          }
          ProfileActionRow(Icons.Filled.MarkEmailRead, "Email Preference Centre", "Manage transactional & marketing emails") { showEmailPrefs = true }
          ProfileActionRow(Icons.Filled.Security, "Account Security & Sessions", "Manage login methods & active sessions") { showSecurityDialog = true }
          ProfileActionRow(Icons.Filled.Preview, "Public Profile Preview", "See what employers & customers view") { showPublicPreview = true }
          ProfileActionRow(Icons.Filled.Visibility, "Profile Visibility", if (activeUser.isPublicProfile) "Public to verified employers" else "Private") { WorkvayaRepository.toggleProfileVisibility() }
          ProfileActionRow(Icons.Filled.SupportAgent, "Help & Support Centre", "${supportTickets.size} ticket(s) logged") { showSupport = true }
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

@Composable
private fun ProfileActionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit
) {
  Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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

@Composable
private fun PrefSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Switch(checked = checked, onCheckedChange = onChange)
  }
}
