package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.firebase.WorkvayaFirestoreRepository
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMode
import com.example.ui.auth.AuthViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private fun WorkspaceMode.icon() = when (this) {
  WorkspaceMode.CUSTOMER -> Icons.Filled.ShoppingBag
  WorkspaceMode.WORKER_PROVIDER -> Icons.Filled.HomeRepairService
  WorkspaceMode.BOTH -> Icons.Filled.Dashboard
}

/**
 * Compact role switcher pill placed beside the notification bell on dashboard headers.
 * Lets a single authenticated user switch between authorized roles without logging out.
 */
@Composable
fun RoleSwitcherButton(
  user: User,
  authViewModel: AuthViewModel,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var showSheet by remember { mutableStateOf(false) }
  var pendingActivationMode by remember { mutableStateOf<WorkspaceMode?>(null) }

  Surface(
    shape = RoundedCornerShape(999.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clickable { showSheet = true }
      .testTag("home_role_switcher")
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(
        imageVector = user.activeWorkspace.icon(),
        contentDescription = "Active role",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(14.dp)
      )
      Text(
        text = user.activeWorkspace.shortLabel,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Icon(
        imageVector = Icons.Filled.ExpandMore,
        contentDescription = "Switch role",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(16.dp)
      )
    }
  }

  if (showSheet) {
    RoleSwitcherDialog(
      user = user,
      onDismiss = { showSheet = false },
      onSelectRole = { selected ->
        showSheet = false
        if (user.authorizedWorkspaces.contains(selected.key)) {
          val ok = authViewModel.switchWorkspace(selected)
          if (ok && Firebase.auth.currentUser != null) {
            scope.launch {
              val nextRole = if ((selected == WorkspaceMode.WORKER_PROVIDER || selected == WorkspaceMode.BOTH) && authViewModel.currentUser.value?.roles?.contains(UserRole.PARTNER) == true) {
                "PARTNER"
              } else "CUSTOMER"
              WorkvayaFirestoreRepository(context).updateWorkspaceSelection(
                activeRole = nextRole,
                activeWorkspace = selected.key,
                authorizedWorkspaces = authViewModel.currentUser.value?.authorizedWorkspaces ?: listOf("CUSTOMER")
              )
            }
          }
        } else {
          pendingActivationMode = selected
        }
      }
    )
  }

  pendingActivationMode?.let { modeToActivate ->
    RoleActivationDialog(
      mode = modeToActivate,
      onDismiss = { pendingActivationMode = null },
      onConfirm = { headline, businessName, category, experience ->
        authViewModel.activateWorkspace(
          mode = modeToActivate,
          headline = headline,
          businessName = businessName,
          category = category,
          experience = experience
        )
        pendingActivationMode = null
        if (Firebase.auth.currentUser != null) {
          val latest = authViewModel.currentUser.value
          if (latest != null) {
            scope.launch {
              val safeRole = if (latest.activeRole == UserRole.PARTNER) "PARTNER" else "CUSTOMER"
              WorkvayaFirestoreRepository(context).updateWorkspaceSelection(
                activeRole = safeRole,
                activeWorkspace = latest.activeWorkspace.key,
                authorizedWorkspaces = latest.authorizedWorkspaces
              )
            }
          }
        }
      }
    )
  }
}

@Composable
private fun RoleSwitcherDialog(
  user: User,
  onDismiss: () -> Unit,
  onSelectRole: (WorkspaceMode) -> Unit
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Switch Role", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "One WORKVAYA ID • ${user.workVayaId}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }

        WorkspaceMode.entries.forEach { mode ->
          val isActive = user.activeWorkspace == mode
          val isActivated = user.authorizedWorkspaces.contains(mode.key)
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = if (isActive) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onSelectRole(mode) }
              .testTag("role_option_${mode.key.lowercase()}")
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
              ) {
                Icon(
                  imageVector = mode.icon(),
                  contentDescription = null,
                  tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(8.dp).size(20.dp)
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = mode.displayName,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = mode.description,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
              }
              val badgeText = when {
                isActive -> "Active"
                isActivated -> "Switch"
                else -> "Activate"
              }
              StatusPill(badgeText)
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              Icons.Filled.VerifiedUser,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp)
            )
            Text(
              "Role changes never grant admin privileges. Service Provider & Employer actions require verification.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RoleActivationDialog(
  mode: WorkspaceMode,
  onDismiss: () -> Unit,
  onConfirm: (headline: String, businessName: String, category: String, experience: String) -> Unit
) {
  var headline by remember { mutableStateOf("") }
  var businessName by remember { mutableStateOf("") }
  var category by remember { mutableStateOf("") }
  var experience by remember { mutableStateOf("") }
  var consentChecked by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf("") }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            "Activate ${mode.displayName}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }
        Text(
          text = when (mode) {
            WorkspaceMode.WORKER_PROVIDER -> "Offer services, receive booking requests, find work, and manage earnings on your account."
            WorkspaceMode.BOTH -> "Access customer and service provider functionality through one account."
            WorkspaceMode.CUSTOMER -> "Activate Customer mode to discover and book local services."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        when (mode) {
          WorkspaceMode.WORKER_PROVIDER -> {
            OutlinedTextField(
              value = businessName,
              onValueChange = { businessName = it; errorMsg = "" },
              label = { Text("Service / Business name *") },
              modifier = Modifier.fillMaxWidth().testTag("activate_provider_business"),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = category,
              onValueChange = { category = it; errorMsg = "" },
              label = { Text("Primary category (e.g. Home Services) *") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = experience,
              onValueChange = { experience = it },
              label = { Text("Experience summary & notes") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
          }
          WorkspaceMode.BOTH -> {
            OutlinedTextField(
              value = businessName,
              onValueChange = { businessName = it; errorMsg = "" },
              label = { Text("Provider / Business name *") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = category,
              onValueChange = { category = it; errorMsg = "" },
              label = { Text("Primary category *") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
          }
          WorkspaceMode.CUSTOMER -> Unit
        }

        Row(
          modifier = Modifier.fillMaxWidth().clickable { consentChecked = !consentChecked },
          verticalAlignment = Alignment.CenterVertically
        ) {
          Checkbox(checked = consentChecked, onCheckedChange = { consentChecked = it; errorMsg = "" })
          Text(
            "I confirm these details are accurate and agree to WORKVAYA verification guidelines.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        if (errorMsg.isNotBlank()) {
          Text(errorMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp)
          ) { Text("Cancel") }
          Button(
            onClick = {
              when {
                (mode == WorkspaceMode.WORKER_PROVIDER || mode == WorkspaceMode.BOTH) && businessName.trim().length < 2 ->
                  errorMsg = "Please enter your business or service name."
                !consentChecked ->
                  errorMsg = "Please confirm the accuracy checkbox to continue."
                else -> onConfirm(headline, businessName, category, experience)
              }
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("activate_role_confirm_button"),
            shape = RoundedCornerShape(12.dp)
          ) { Text("Activate Role") }
        }
      }
    }
  }
}
