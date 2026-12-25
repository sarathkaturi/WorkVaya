package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.RoleSwitcherDialog
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.theme.WorkvayaGoldBright
import com.example.ui.theme.WorkvayaNavy
import com.example.ui.theme.WorkvayaNavyElevated

@Composable
fun AdminOverviewScreen(viewModel: AuthViewModel, onLogout: () -> Unit = {}) {
  val user by viewModel.currentUser.collectAsState()
  val users by WorkvayaRepository.users.collectAsState()
  val jobs by WorkvayaRepository.jobs.collectAsState()
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val reports by WorkvayaRepository.reports.collectAsState()
  val emailLogs by WorkvayaRepository.emailLogs.collectAsState()
  val earnings by WorkvayaRepository.earnings.collectAsState()

  var showRoleSwitcher by remember { mutableStateOf(false) }

  user?.let { activeUser ->
    if (showRoleSwitcher) {
      RoleSwitcherDialog(
        user = activeUser,
        onSwitchRole = { viewModel.switchRole(it) },
        onAddRole = { viewModel.addRole(it) },
        onSignOut = onLogout,
        onDismiss = { showRoleSwitcher = false }
      )
    }
  }

  val pendingVerifications = users.count { it.idVerificationStatus == VerificationStatus.PENDING || it.businessVerificationStatus == VerificationStatus.PENDING }
  val openReports = reports.count { it.status == "OPEN" }
  val failedEmails = emailLogs.count { it.status == "FAILED" }
  val totalRevenue = earnings.sumOf { it.commission }

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(
            brush = com.example.ui.theme.WorkvayaHeaderGradient,
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
          )
          .statusBarsPadding()
          .padding(20.dp)
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
          user?.let { activeUser ->
            com.example.ui.common.WorkvayaAvatar(
              userId = activeUser.id,
              displayName = activeUser.name,
              size = 48.dp,
              onGradientSurface = true,
              editable = true,
              onPhotoChanged = { path -> WorkvayaRepository.updateProfilePhoto(activeUser.id, path) }
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("WORKVAYA ADMIN", style = MaterialTheme.typography.labelLarge, color = WorkvayaGoldBright)
            Text("Operations & Trust Center", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text("Role-based governance • Audit logged", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
          }
          IconButton(onClick = { showRoleSwitcher = true }) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = "Switch Role", tint = Color.White)
          }
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        KpiTile("Total Users", "${users.size}", "${users.count { it.isVerified }} verified", Modifier.weight(1f))
        KpiTile("Active Jobs", "${jobs.count { it.status == "PUBLISHED" }}", "${bookings.size} bookings", Modifier.weight(1f))
      }
    }
    item {
      Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        KpiTile("Pending Reviews", "$pendingVerifications", "ID & business", Modifier.weight(1f))
        KpiTile("Commission", "₹${String.format("%.0f", totalRevenue)}", "10% platform fee", Modifier.weight(1f))
      }
    }

    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Attention Queue", style = MaterialTheme.typography.titleMedium)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Open safety reports / disputes", style = MaterialTheme.typography.bodyMedium)
            StatusPill("$openReports open")
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Failed / bounced email deliveries", style = MaterialTheme.typography.bodyMedium)
            StatusPill(
              "$failedEmails failed",
              if (failedEmails > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
              if (failedEmails > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Unified identity check", style = MaterialTheme.typography.bodyMedium)
            StatusPill("Active", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
          }
        }
      }
    }

    item {
      val mediaItems by com.example.data.media.WorkvayaMediaManager.attachments.collectAsState()
      val privateCount = mediaItems.count { !it.visibility.isPublicSafe }
      val retryCount = mediaItems.count { it.uploadState == com.example.data.media.MediaUploadState.FAILED_RETRYABLE }
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Media & Privacy Governance", style = MaterialTheme.typography.titleMedium)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Managed photographs & evidence", style = MaterialTheme.typography.bodyMedium)
            StatusPill("${mediaItems.size} total")
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Private / restricted assets (isolated)", style = MaterialTheme.typography.bodyMedium)
            StatusPill("$privateCount protected")
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Pending retry uploads", style = MaterialTheme.typography.bodyMedium)
            StatusPill(
              "$retryCount pending",
              if (retryCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
              if (retryCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
            )
          }
        }
      }
    }

    item {
      val featureFlags by com.example.data.model.SuperAppOperations.featureFlags.collectAsState()
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Feature Flags & Controlled Rollouts", style = MaterialTheme.typography.titleMedium)
          featureFlags.forEach { flag ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
              Column(modifier = Modifier.weight(1f)) {
                Text(flag.label, style = MaterialTheme.typography.titleSmall)
                Text(flag.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Switch(
                checked = flag.enabled,
                onCheckedChange = { com.example.data.model.SuperAppOperations.toggleFeatureFlag(flag.key) }
              )
            }
          }
        }
      }
    }

    item {
      val fraudAlerts by com.example.data.model.SuperAppOperations.fraudAlerts.collectAsState()
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Fraud Prevention Signals", style = MaterialTheme.typography.titleMedium)
          fraudAlerts.forEach { alert ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(alert.title, style = MaterialTheme.typography.titleSmall)
                  StatusPill(if (alert.resolved) "Resolved" else alert.severity)
                }
                Text(alert.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (!alert.resolved) {
                TextButton(onClick = { com.example.data.model.SuperAppOperations.resolveFraudAlert(alert.id) }) {
                  Text("Review")
                }
              }
            }
          }
        }
      }
    }

    item {
      val auditLogs by com.example.data.model.SuperAppOperations.auditLogs.collectAsState()
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Recent Audit Trail", style = MaterialTheme.typography.titleMedium)
          auditLogs.take(5).forEach { log ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${log.actor}: ${log.action}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
              Text(log.timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }

    item {
      val notices by com.example.data.model.AdvancedPlatformEngine.statusNotices.collectAsState()
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Platform Status & Emergency Suspension", style = MaterialTheme.typography.titleMedium)
          notices.forEach { sn ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
              Column(modifier = Modifier.weight(1f)) {
                Text(sn.categoryName, style = MaterialTheme.typography.titleSmall)
                Text(sn.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              TextButton(onClick = { com.example.data.model.AdvancedPlatformEngine.toggleEmergencySuspension(sn.categoryId) }) {
                Text(if (sn.health == com.example.data.model.ServiceHealth.SUSPENDED) "Restore" else "Pause")
              }
            }
          }
        }
      }
    }

    item {
      val chargebacks by com.example.data.model.AdvancedPlatformEngine.chargebacks.collectAsState()
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Chargebacks & Partial Refunds", style = MaterialTheme.typography.titleMedium)
          chargebacks.forEach { cb ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${cb.transactionId} • ₹${cb.amount.toInt()}", style = MaterialTheme.typography.titleSmall)
                Text("${cb.reason} (${cb.status.replace("_", " ")})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (cb.status == "OPEN") {
                TextButton(onClick = { com.example.data.model.AdvancedPlatformEngine.approvePartialRefund(cb.id) }) {
                  Text("Approve")
                }
              }
            }
          }
        }
      }
    }

    item {
      val rules by com.example.data.model.ConfigurableRulesEngine.businessRules.collectAsState()
      val reconciliations by com.example.data.model.ConfigurableRulesEngine.reconciliations.collectAsState()
      val backupInfo by com.example.data.model.ConfigurableRulesEngine.backupHealth.collectAsState()
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Business Rules, Reconciliation & Continuity", style = MaterialTheme.typography.titleMedium)
          rules.take(3).forEach { r ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${r.label} (v${r.version})", style = MaterialTheme.typography.titleSmall)
                Text("${r.categoryScope} • ${r.value}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              TextButton(onClick = { com.example.data.model.ConfigurableRulesEngine.toggleRuleActive(r.key) }) {
                Text(if (r.active) "Active" else "Paused")
              }
            }
          }
          HorizontalDivider()
          Text("Reconciliation matched: ${reconciliations.count { it.status == "MATCHED" }}/${reconciliations.size}", style = MaterialTheme.typography.bodySmall)
          Text("Last Backup Drill: ${backupInfo.lastBackup} • Status: ${backupInfo.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { viewModel.switchRole(UserRole.CUSTOMER) }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) {
          Text("Open App View")
        }
        Button(onClick = onLogout, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
          Text("Sign Out", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun KpiTile(label: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
  WorkvayaCard(modifier = modifier) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
