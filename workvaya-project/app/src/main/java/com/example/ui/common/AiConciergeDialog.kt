package com.example.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AiConciergeDialog(
  onDismiss: () -> Unit
) {
  var prompt by remember { mutableStateOf("") }
  var responseText by remember { mutableStateOf("Hello! I am your WORKVAYA AI Concierge. How can I help you discover or book a service today?") }
  var isLoading by remember { mutableStateOf(false) }
  val coroutineScope = rememberCoroutineScope()

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 8.dp,
      modifier = Modifier.fillMaxWidth().padding(16.dp)
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text("WORKVAYA AI Assistant", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Close")
          }
        }

        Divider()

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 200.dp)
        ) {
          Box(modifier = Modifier.padding(12.dp)) {
            if (isLoading) {
              CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
              Text(responseText, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }

        OutlinedTextField(
          value = prompt,
          onValueChange = { prompt = it },
          label = { Text("Ask AI for recommendations...") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          singleLine = true
        )

        Button(
          onClick = {
            if (prompt.isNotBlank()) {
              val query = prompt
              prompt = ""
              isLoading = true
              coroutineScope.launch {
                delay(800)
                responseText = "Based on your request '$query', I recommend our verified Home Services and Professional categories with 4.8+ rated providers in your area."
                isLoading = false
              }
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Default.Send, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Ask AI Concierge", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
