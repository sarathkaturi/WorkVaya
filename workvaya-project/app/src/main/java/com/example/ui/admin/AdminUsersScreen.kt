package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.StatusPill
import com.example.ui.common.VerifiedBadge
import com.example.ui.common.WorkvayaCard

@Composable
fun AdminUsersScreen(viewModel: AuthViewModel) {
  val users by WorkvayaRepository.users.collectAsState()
  var query by remember { mutableStateOf("") }

  val filtered = users.filter {
    query.isBlank() || it.name.contains(query, true) || it.email.contains(query, true) || it.workVayaId.contains(query, true)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Spacer(modifier = Modifier.height(6.dp))
    Text("Unified Users (${filtered.size})", style = MaterialTheme.typography.headlineMedium)
    OutlinedTextField(
      value = query,
      onValueChange = { query = it },
      label = { Text("Search name, email, or WorkVaya ID") },
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      singleLine = true
    )

    LazyColumn(
      modifier = Modifier.fillMaxWidth().weight(1f),
      contentPadding = PaddingValues(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      items(filtered) { u ->
        WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(u.name, style = MaterialTheme.typography.titleSmall)
                Text("${u.workVayaId} • ${u.location.cityOrVillage}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
              }
              if (u.isSuspended) {
                StatusPill("Suspended", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
              } else if (u.isVerified) {
                VerifiedBadge("Active")
              }
            }
            Text("${u.email} • ${u.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Roles: ${u.roles.joinToString(", ") { it.shortLabel }}", style = MaterialTheme.typography.labelSmall)
            OutlinedButton(
              onClick = { WorkvayaRepository.adminToggleSuspendUser(u.id) },
              modifier = Modifier.fillMaxWidth().height(48.dp),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text(if (u.isSuspended) "Reactivate Account" else "Suspend Account")
            }
          }
        }
      }
    }
  }
}
