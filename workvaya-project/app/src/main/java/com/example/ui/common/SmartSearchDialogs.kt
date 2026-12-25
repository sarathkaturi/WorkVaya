package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.AppLanguage
import com.example.data.model.Booking

@Composable
fun CameraSearchDialog(
  onCategoryDetected: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val presets = listOf(
    Triple("Damaged Switchboard", "Electrician • Circuit Repair", "Electrician"),
    Triple("Leaking Kitchen Pipe", "Plumber • Pipe Fitting", "Plumbing"),
    Triple("AC Not Cooling", "AC Technician • Gas Service", "AC"),
    Triple("Wall Cracks / Peeling Paint", "Painter & Mason • Home Repair", "Painting"),
    Triple("Laptop Screen Issue", "Computer Repair • Hardware", "Laptop")
  )
  var selected by remember { mutableStateOf(presets.first()) }
  var notes by remember { mutableStateOf("") }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Snap to Service", style = MaterialTheme.typography.titleLarge)
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }

        WorkvayaMediaPicker(
          ownerUserId = com.example.data.repository.WorkvayaRepository.currentUser.value?.id ?: "u_1",
          entityRef = "snap_search_draft",
          purpose = com.example.data.media.MediaPurpose.BOOKING_REFERENCE,
          title = "Attach Task Photograph (Optional)",
          subtitle = "Take a real photo or pick from Gallery to share with your pro.",
          maxPhotos = 2,
          allowMultiple = true,
          aiAnalysisSeparateNotice = true
        )

        presets.forEach { preset ->
          val active = preset == selected
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth().clickable { selected = preset }
          ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(preset.first, style = MaterialTheme.typography.titleSmall)
                Text("Suggested: ${preset.second}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Optional description") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
          shape = RoundedCornerShape(12.dp)
        )

        Button(
          onClick = {
            onCategoryDetected(if (notes.isNotBlank()) notes else selected.third)
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Find Matching Pros", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
fun VoiceSearchDialog(
  language: AppLanguage,
  onQuerySelected: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val suggestions = listOf(
    "Electrician near me",
    "Daily wage construction work",
    "Remote Kotlin developer",
    "Plumber pipe leak",
    "AC servicing"
  )
  var query by remember { mutableStateOf("") }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Speak Your Need (${language.nativeName})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }
        Box(
          modifier = Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Filled.Mic, contentDescription = "Microphone", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Text("Tap a spoken command or type below if mic permission is off.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        suggestions.forEach { s ->
          OutlinedButton(
            onClick = {
              onQuerySelected(s)
              onDismiss()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp)
          ) {
            Text(s, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.NorthWest, contentDescription = null, modifier = Modifier.size(16.dp))
          }
        }
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text("Type manual search") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
          shape = RoundedCornerShape(12.dp)
        )
        Button(
          onClick = {
            if (query.isNotBlank()) onQuerySelected(query)
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(12.dp)
        ) {
          Text("Search")
        }
      }
    }
  }
}

@Composable
fun InvoiceDialog(
  booking: Booking,
  onDismiss: () -> Unit
) {
  val subtotal = booking.amount
  val gst = subtotal * 0.18
  val total = subtotal + gst

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(if (booking.isQuotationRequest) "WorkVaya Quotation" else "Tax Invoice", style = MaterialTheme.typography.titleLarge)
          IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }
        StatusPill(text = booking.invoiceNumber.ifBlank { "QTN-${booking.id}" })
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        InvoiceRow("Service", booking.serviceTitle)
        InvoiceRow("Customer", booking.customerName)
        InvoiceRow("Provider", booking.providerName)
        InvoiceRow("Schedule", "${booking.date} • ${booking.time}")
        InvoiceRow("Address", booking.address)
        if (booking.paymentId.isNotBlank()) {
          InvoiceRow("Payment Ref", booking.paymentId)
          InvoiceRow("Method", booking.paymentMethod)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        InvoiceRow("Base Charge", "₹${String.format("%.2f", subtotal)}")
        InvoiceRow("GST (18%)", "₹${String.format("%.2f", gst)}")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text("₹${String.format("%.2f", total)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) {
          Text("Done", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun InvoiceRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.width(12.dp))
    Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
fun ReportDialog(
  targetTitle: String,
  onSubmit: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val reasons = listOf("Suspicious / scam listing", "Misleading pricing", "Abusive communication", "Spam or duplicate", "Other safety concern")
  var selected by remember { mutableStateOf(reasons.first()) }
  var details by remember { mutableStateOf("") }
  var capturedPhotoUri by remember { mutableStateOf<android.net.Uri?>(null) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Report & Safety Review", style = MaterialTheme.typography.titleLarge)
        Text(targetTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        reasons.forEach { r ->
          Row(
            modifier = Modifier.fillMaxWidth().clickable { selected = r }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            RadioButton(selected = r == selected, onClick = { selected = r })
            Text(r, style = MaterialTheme.typography.bodyMedium)
          }
        }
        OutlinedTextField(
          value = details,
          onValueChange = { details = it },
          label = { Text("Extra details (optional)") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp)
        )
        IncidentPhotoCapture(
          capturedUri = capturedPhotoUri,
          onPhotoCaptured = { capturedPhotoUri = it }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
          Button(
            onClick = {
              val evidenceNote = capturedPhotoUri?.lastPathSegment?.let { " [Photo: $it]" }.orEmpty()
              val base = if (details.isNotBlank()) "$selected — $details" else selected
              onSubmit(base + evidenceNote)
              onDismiss()
            },
            modifier = Modifier.weight(1f).height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
          ) { Text("Submit") }
        }
      }
    }
  }
}
