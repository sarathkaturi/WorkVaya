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
import com.example.data.model.VerificationStatus
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.SectionHeader
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard

@Composable
fun AdminProvidersScreen(viewModel: AuthViewModel) {
  val users by WorkvayaRepository.users.collectAsState()
  val reports by WorkvayaRepository.reports.collectAsState()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Spacer(modifier = Modifier.height(6.dp))
    Text("Verification & Moderation", style = MaterialTheme.typography.headlineMedium)

    LazyColumn(
      modifier = Modifier.fillMaxWidth().weight(1f),
      contentPadding = PaddingValues(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      item { SectionHeader("Identity & Business Verification Queue") }
      items(users) { u ->
        WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(u.name, style = MaterialTheme.typography.titleSmall)
                Text("${u.workVayaId} • ${u.companyName.ifBlank { u.headline }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              StatusPill(u.idVerificationStatus.label)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { WorkvayaRepository.adminUpdateVerification(u.id, VerificationStatus.VERIFIED) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp)
              ) { Text("Approve") }
              OutlinedButton(
                onClick = { WorkvayaRepository.adminUpdateVerification(u.id, VerificationStatus.REJECTED) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp)
              ) { Text("Request Info") }
            }
          }
        }
      }

      item { SectionHeader("Safety Reports & Disputes (${reports.size})") }
      items(reports) { rep ->
        WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("${rep.targetType}: ${rep.targetTitle}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
              StatusPill(rep.status)
            }
            Text("Reason: ${rep.reason}", style = MaterialTheme.typography.bodySmall)
            Text("Reported by ${rep.reportedBy} • ${rep.createdAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (rep.status != "RESOLVED") {
              Button(
                onClick = { WorkvayaRepository.resolveReport(rep.id) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
              ) { Text("Mark Resolved") }
            }
          }
        }
      }
    }
  }
}
