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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard

@Composable
fun AdminFinanceScreen(viewModel: AuthViewModel) {
  val earnings by WorkvayaRepository.earnings.collectAsState()
  val gross = earnings.sumOf { it.grossAmount }
  val comm = earnings.sumOf { it.commission }
  val pending = earnings.filter { it.status == "PENDING" }.sumOf { it.netPayout }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Spacer(modifier = Modifier.height(6.dp))
    Text("Finance & Settlements", style = MaterialTheme.typography.headlineMedium)

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      WorkvayaCard(modifier = Modifier.weight(1f)) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text("Gross Volume", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text("₹${String.format("%.0f", gross)}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
      }
      WorkvayaCard(modifier = Modifier.weight(1f)) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text("Platform Fee (10%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text("₹${String.format("%.0f", comm)}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.tertiary)
        }
      }
    }

    Button(
      onClick = { WorkvayaRepository.adminSettlePendingPayouts() },
      enabled = pending > 0,
      modifier = Modifier.fillMaxWidth().height(50.dp),
      shape = RoundedCornerShape(14.dp)
    ) {
      Text(if (pending > 0) "Settle Pending Payouts (₹${String.format("%.0f", pending)})" else "All Payouts Settled", fontWeight = FontWeight.Bold)
    }

    LazyColumn(
      modifier = Modifier.fillMaxWidth().weight(1f),
      contentPadding = PaddingValues(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      items(earnings) { e ->
        WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
              Text(e.title, style = MaterialTheme.typography.titleSmall)
              Text("${e.referenceId} • ${e.date}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("Gross ₹${e.grossAmount.toInt()} • Fee ₹${e.commission.toInt()} • Net ₹${e.netPayout.toInt()}", style = MaterialTheme.typography.labelSmall)
            }
            StatusPill(e.status)
          }
        }
      }
    }
  }
}
