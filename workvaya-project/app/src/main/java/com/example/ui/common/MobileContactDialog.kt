package com.example.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.User
import com.example.data.repository.WorkvayaRepository
import kotlinx.coroutines.launch

fun normalizeIndianMobileDigits(raw: String): String {
  val digits = raw.filter { it.isDigit() }
  return if (digits.length > 10 && digits.startsWith("91")) {
    digits.removePrefix("91").takeLast(10)
  } else {
    digits.take(10)
  }
}

fun isValidIndianMobileDigits(digits: String): Boolean =
  Regex("^[6-9]\\d{9}$").matches(digits)

fun formatIndianPhoneDisplay(raw: String): String {
  val digits = normalizeIndianMobileDigits(raw)
  return if (digits.length == 10) "+91$digits" else raw.trim()
}

fun isBookingContactEligible(status: BookingStatus): Boolean =
  status == BookingStatus.ACCEPTED ||
    status == BookingStatus.PROVIDER_ARRIVING ||
    status == BookingStatus.IN_PROGRESS

fun dialPhone(context: Context, phone: String) {
  val clean = phone.trim()
  if (clean.isBlank()) return
  val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
  runCatching { context.startActivity(intent) }
}

fun navigateToAddress(context: Context, address: String) {
  val clean = address.trim()
  if (clean.isBlank()) return
  val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(clean)}")).apply {
    setPackage("com.google.android.apps.maps")
  }
  val launched = runCatching { context.startActivity(geoIntent) }.isSuccess
  if (!launched) {
    val webIntent = Intent(
      Intent.ACTION_VIEW,
      Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(clean)}")
    )
    runCatching { context.startActivity(webIntent) }
  }
}

@Composable
fun BookingContactActionsRow(
  booking: Booking,
  isWorkerView: Boolean,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var busy by remember { mutableStateOf(false) }
  var contactError by remember { mutableStateOf("") }

  if (!isBookingContactEligible(booking.status)) {
    if (booking.status == BookingStatus.SCHEDULED) {
      Text(
        "Call contact becomes available after booking acceptance.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
      )
    }
    return
  }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    OutlinedButton(
      enabled = !busy,
      onClick = {
        busy = true
        contactError = ""
        scope.launch {
          val res = WorkvayaRepository.getBookingContact(booking.id)
          busy = false
          res.onSuccess { contact ->
            dialPhone(context, contact.phone)
          }.onFailure { err ->
            contactError = err.message ?: "Contact details are unavailable."
          }
        }
      },
      modifier = Modifier.fillMaxWidth().height(44.dp),
      shape = RoundedCornerShape(10.dp)
    ) {
      Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(if (isWorkerView) "Call Customer" else "Call Worker", maxLines = 1)
    }

    if (isWorkerView && booking.address.isNotBlank()) {
      OutlinedButton(
        enabled = !busy,
        onClick = {
          busy = true
          contactError = ""
          scope.launch {
            val res = WorkvayaRepository.getBookingContact(booking.id)
            busy = false
            res.onSuccess { contact ->
              navigateToAddress(context, contact.address.ifBlank { booking.address })
            }.onFailure {
              navigateToAddress(context, booking.address)
            }
          }
        },
        modifier = Modifier.fillMaxWidth().height(44.dp),
        shape = RoundedCornerShape(10.dp)
      ) {
        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Navigate to Customer")
      }
    }

    if (contactError.isNotBlank()) {
      Text(contactError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
  }
}

@Composable
fun MobileContactDialog(
  user: User,
  isWorkerCapable: Boolean,
  onDismiss: () -> Unit
) {
  val scope = rememberCoroutineScope()
  val contactPrivacy by WorkvayaRepository.contactPrivacy.collectAsState()

  var phoneDigits by remember(contactPrivacy.phone) {
    mutableStateOf(normalizeIndianMobileDigits(contactPrivacy.phone))
  }
  var editingPhone by remember(contactPrivacy.phone) { mutableStateOf(contactPrivacy.phone.isBlank()) }
  var busy by remember { mutableStateOf(false) }
  var statusMsg by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf("") }

  LaunchedEffect(Unit) {
    WorkvayaRepository.refreshContactPrivacy()
  }

  AlertDialog(
    onDismissRequest = { if (!busy) onDismiss() },
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("Mobile & Contact Privacy")
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        if (contactPrivacy.phone.isNotBlank() && !editingPhone) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column {
                Text("Saved mobile number", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(formatIndianPhoneDisplay(contactPrivacy.phone), style = MaterialTheme.typography.bodyMedium)
              }
              TextButton(enabled = !busy, onClick = { editingPhone = true; statusMsg = ""; errorMsg = "" }) {
                Text("Edit")
              }
            }
          }
        } else {
          OutlinedTextField(
            value = phoneDigits,
            onValueChange = { phoneDigits = normalizeIndianMobileDigits(it) },
            label = { Text("Mobile Number") },
            prefix = { Text("+91 ") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
          )
          Button(
            enabled = !busy && phoneDigits.length == 10,
            onClick = {
              if (!isValidIndianMobileDigits(phoneDigits)) {
                errorMsg = "Enter a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9."
                return@Button
              }
              busy = true
              errorMsg = ""
              statusMsg = ""
              scope.launch {
                WorkvayaRepository.updateContactPrivacy(phone = "+91$phoneDigits")
                  .onSuccess {
                    editingPhone = false
                    statusMsg = "Mobile number saved."
                  }
                  .onFailure { err ->
                    errorMsg = err.message ?: "Could not save mobile number."
                  }
                busy = false
              }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
          ) {
            Text(if (busy) "Saving…" else "Save")
          }
        }

        HorizontalDivider()

        Text("Contact Sharing Consent", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Share contact details during accepted bookings", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
              "Off by default. Only the assigned customer or worker can call while a booking is Accepted, Arriving, or In Progress.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Switch(
            checked = contactPrivacy.bookingContactConsent,
            enabled = !busy,
            onCheckedChange = { checked ->
              busy = true
              errorMsg = ""
              scope.launch {
                WorkvayaRepository.updateContactPrivacy(bookingContactConsent = checked)
                  .onFailure { errorMsg = it.message ?: "Could not update consent." }
                busy = false
              }
            }
          )
        }

        if (statusMsg.isNotBlank()) {
          Text(statusMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        if (errorMsg.isNotBlank()) {
          Text(errorMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      TextButton(enabled = !busy, onClick = onDismiss) { Text("Done") }
    }
  )
}
