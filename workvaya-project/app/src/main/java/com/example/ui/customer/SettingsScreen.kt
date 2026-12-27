package com.example.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.LanguageSelectorDialog
import com.example.ui.common.LocationAndRadiusDialog
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.formatIndianPhoneDisplay
import kotlinx.coroutines.launch

/**
 * Dedicated WORKVAYA Settings screen organized into:
 * Account | Preferences | Privacy | Support
 */
@Composable
fun SettingsScreen(
  authViewModel: AuthViewModel,
  onBack: () -> Unit,
  onOpenNotifications: () -> Unit,
  onLogout: () -> Unit
) {
  BackHandler(onBack = onBack)

  val user by authViewModel.currentUser.collectAsState()
  val activeUser = user ?: return

  var showEditProfile by remember { mutableStateOf(false) }
  var showLocation by remember { mutableStateOf(false) }
  var showSecurity by remember { mutableStateOf(false) }
  var showLanguage by remember { mutableStateOf(false) }
  var showPrivacy by remember { mutableStateOf(false) }
  var showSupport by remember { mutableStateOf(false) }
  var showAbout by remember { mutableStateOf(false) }
  var feedback by remember { mutableStateOf("") }

  if (showLanguage) {
    LanguageSelectorDialog(
      selectedLanguage = activeUser.language,
      onSelect = { authViewModel.updateLanguage(it) },
      onDismiss = { showLanguage = false }
    )
  }

  if (showLocation) {
    LocationAndRadiusDialog(
      initialLocation = activeUser.location,
      isProviderMode = false,
      onSaveCustomerLocation = { updated, _ -> authViewModel.updateLocation(updated) },
      onDismiss = { showLocation = false }
    )
  }

  if (showEditProfile) {
    var name by remember { mutableStateOf(activeUser.name) }
    var phone by remember { mutableStateOf(activeUser.phone) }
    var headline by remember { mutableStateOf(activeUser.headline) }
    var bio by remember { mutableStateOf(activeUser.bio) }
    AlertDialog(
      onDismissRequest = { showEditProfile = false },
      title = { Text("Edit Profile") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
          OutlinedTextField(value = phone, onValueChange = { phone = it.filter { c -> c.isDigit() }.take(10) }, label = { Text("Mobile Number") }, singleLine = true)
          OutlinedTextField(value = headline, onValueChange = { headline = it }, label = { Text("Headline") }, singleLine = true)
          OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") })
        }
      },
      confirmButton = {
        Button(onClick = {
          authViewModel.updateProfileDetails(name, phone, headline, bio)
          showEditProfile = false
          feedback = "Profile updated."
        }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showEditProfile = false }) { Text("Cancel") } }
    )
  }

  if (showSecurity) {
    Dialog(onDismissRequest = { showSecurity = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Account Security", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text("Email: ${activeUser.email.ifBlank { "Not set" }}", style = MaterialTheme.typography.bodyMedium)
          Text("Mobile: ${if (activeUser.phone.isNotBlank()) formatIndianPhoneDisplay(activeUser.phone) else "Not set"}", style = MaterialTheme.typography.bodyMedium)
          Text("Session protection is enforced server-side. Signing out clears your active session on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showSecurity = false }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Close") }
            Button(
              onClick = {
                showSecurity = false
                onLogout()
              },
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Sign Out") }
          }
        }
      }
    }
  }

  if (showPrivacy) {
    val scope = rememberCoroutineScope()
    AlertDialog(
      onDismissRequest = { showPrivacy = false },
      title = { Text("Privacy Settings") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            "Verification documents, service evidence photos, and private contact details are separated from public profiles and restricted to authorized participants only.",
            style = MaterialTheme.typography.bodyMedium
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text("Allow public QR profile sharing", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(
              checked = activeUser.customerPublicOptIn,
              onCheckedChange = { optIn ->
                scope.launch { WorkvayaRepository.updateDigitalIdPrivacy(optIn) }
              }
            )
          }
        }
      },
      confirmButton = { Button(onClick = { showPrivacy = false }) { Text("Got it") } }
    )
  }

  if (showSupport) {
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showSupport = false },
      title = { Text("Help & Support") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
          OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Describe your issue") })
        }
      },
      confirmButton = {
        Button(
          enabled = subject.isNotBlank() && message.isNotBlank(),
          onClick = {
            WorkvayaRepository.createSupportTicket(subject.trim(), message.trim())
            showSupport = false
            feedback = "Support request submitted."
          }
        ) { Text("Submit") }
      },
      dismissButton = { TextButton(onClick = { showSupport = false }) { Text("Cancel") } }
    )
  }

  if (showAbout) {
    AlertDialog(
      onDismissRequest = { showAbout = false },
      title = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          com.example.ui.common.WorkvayaBrandMark(size = 96, onGradient = true)
          Text("About WORKVAYA", fontWeight = FontWeight.Bold)
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("WORKVAYA — Connect • Work • Earn • Grow", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
          Text("Connecting communities with local jobs, trusted services, and verified providers.", style = MaterialTheme.typography.bodySmall)
          Text("Maps powered by MapLibre & OpenStreetMap (© OpenStreetMap contributors).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      },
      confirmButton = { Button(onClick = { showAbout = false }) { Text("Close") } }
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 2.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxWidth().weight(1f).widthIn(max = 720.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      if (feedback.isNotBlank()) {
        item {
          Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(feedback, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
              IconButton(onClick = { feedback = "" }) { Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp)) }
            }
          }
        }
      }

      item {
        SettingsGroupHeader("Account")
        WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
          Column {
            SettingsRow(Icons.Filled.Person, "Edit Profile", "Name, mobile, headline & bio") { showEditProfile = true }
            SettingsRow(Icons.Filled.LocationOn, "Location", if (activeUser.location.isSet) activeUser.location.shortLabel() else "Select location") { showLocation = true }
            SettingsRow(Icons.Filled.Security, "Account Security", "Session protection & credentials") { showSecurity = true }
          }
        }
      }

      item {
        SettingsGroupHeader("Preferences")
        WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
          Column {
            SettingsRow(Icons.Filled.Language, "Language", "${activeUser.language.nativeName} (${activeUser.language.displayName})") { showLanguage = true }
            SettingsRow(Icons.Filled.Notifications, "Notifications", "View recent updates & receipts") { onOpenNotifications() }
            SettingsSwitchRow(
              icon = Icons.Filled.DataSaverOn,
              title = "Low Data Mode",
              subtitle = "Use lighter lists on slow mobile connections",
              checked = activeUser.ruralModeEnabled,
              onCheckedChange = { WorkvayaRepository.toggleRuralMode() }
            )
          }
        }
      }

      item {
        SettingsGroupHeader("Privacy")
        WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
          Column {
            SettingsSwitchRow(
              icon = Icons.Filled.Visibility,
              title = "Profile Visibility",
              subtitle = if (activeUser.isPublicProfile) "Visible to community & employers" else "Private profile",
              checked = activeUser.isPublicProfile,
              onCheckedChange = { WorkvayaRepository.toggleProfileVisibility() }
            )
            SettingsRow(Icons.Filled.PrivacyTip, "Privacy Settings", "How private media & data are protected") { showPrivacy = true }
          }
        }
      }

      item {
        SettingsGroupHeader("Support")
        WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
          Column {
            SettingsRow(Icons.Filled.SupportAgent, "Help & Support", "Submit a support request") { showSupport = true }
            SettingsRow(Icons.Filled.Info, "About WORKVAYA", "App info & OpenStreetMap attribution") { showAbout = true }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsGroupHeader(title: String) {
  Text(
    title,
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
  )
}

@Composable
private fun SettingsRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit
) {
  Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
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

@Composable
private fun SettingsSwitchRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
