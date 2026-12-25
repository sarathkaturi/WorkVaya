package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CheckoutDialog(
  serviceTitle: String,
  amount: Double,
  onDismiss: () -> Unit,
  onPaymentSuccess: (paymentId: String, method: String) -> Unit
) {
  val methods = listOf(
    "UPI (GPay / PhonePe / Paytm)" to Icons.Filled.QrCodeScanner,
    "Credit / Debit Card" to Icons.Filled.CreditCard,
    "Net Banking" to Icons.Filled.AccountBalance,
    "Request Quotation (Pay Later)" to Icons.Filled.ReceiptLong
  )
  var selectedMethod by remember { mutableStateOf(methods.first().first) }
  var isProcessing by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

  Dialog(onDismissRequest = { if (!isProcessing) onDismiss() }) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 8.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
            Text("Secure Checkout", style = MaterialTheme.typography.titleLarge)
          }
          IconButton(onClick = { if (!isProcessing) onDismiss() }) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }

        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Order Summary", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(serviceTitle, style = MaterialTheme.typography.titleSmall)
            }
            Text("₹${String.format("%.0f", amount)}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
          }
        }

        Text("Payment Method (Razorpay Sandbox)", style = MaterialTheme.typography.labelLarge)

        methods.forEach { (label, icon) ->
          val isSelected = selectedMethod == label
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().clickable(enabled = !isProcessing) { selectedMethod = label }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(icon, contentDescription = null, tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
              Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
              RadioButton(selected = isSelected, onClick = { if (!isProcessing) selectedMethod = label })
            }
          }
        }

        Text(
          "No card numbers or CVV are stored on WorkVaya. Backend verifies gateway status before confirming.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
          onClick = {
            isProcessing = true
            scope.launch {
              delay(900)
              isProcessing = false
              val shortMethod = when {
                selectedMethod.startsWith("UPI") -> "UPI"
                selectedMethod.startsWith("Credit") -> "Card"
                selectedMethod.startsWith("Net") -> "NetBanking"
                else -> "Quote"
              }
              onPaymentSuccess("pay_rzp_${System.currentTimeMillis().toString().takeLast(6)}", shortMethod)
            }
          },
          enabled = !isProcessing,
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pay_now_button"),
          shape = RoundedCornerShape(14.dp)
        ) {
          if (isProcessing) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
          } else {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              if (selectedMethod.startsWith("Request")) "Send Quote Request" else "Pay ₹${String.format("%.0f", amount)}",
              fontWeight = FontWeight.Bold
            )
          }
        }
      }
    }
  }
}
