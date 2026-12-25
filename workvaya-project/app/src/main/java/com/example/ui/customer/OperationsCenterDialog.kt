package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaGradientButton
import com.example.ui.theme.WorkvayaHeaderGradient

/**
 * Unified Customer & Partner Operations Center:
 * 0 = Activity & Tracking (separate service records + cancellation/return/disputes)
 * 1 = Saved Addresses & PIN Serviceability
 * 2 = Offers, Loyalty Points & Referrals
 * 3 = Partner Ops (Inventory low-stock alerts, branches, operating hours)
 */
@Composable
fun OperationsCenterDialog(
  initialTab: Int = 0,
  referralCode: String,
  onDismiss: () -> Unit
) {
  val transactions by SuperAppOperations.transactions.collectAsState()
  val addresses by SuperAppOperations.savedAddresses.collectAsState()
  val loyaltyPoints by SuperAppOperations.loyaltyPoints.collectAsState()
  val disputes by SuperAppOperations.disputes.collectAsState()
  val inventory by SuperAppOperations.inventory.collectAsState()
  val branches by SuperAppOperations.branches.collectAsState()

  var activeTab by remember { mutableIntStateOf(initialTab) }
  var showAdvancedHub by remember { mutableStateOf(false) }
  var disputeTarget by remember { mutableStateOf<Pair<UnifiedTransaction, String>?>(null) }
  var toastMsg by remember { mutableStateOf("") }

  if (showAdvancedHub) {
    AdvancedHubDialog(onDismiss = { showAdvancedHub = false })
  }

  var newLabel by remember { mutableStateOf("") }
  var newLine by remember { mutableStateOf("") }
  var newCity by remember { mutableStateOf("Hyderabad") }
  var newPin by remember { mutableStateOf("") }

  disputeTarget?.let { (txn, type) ->
    var reason by remember { mutableStateOf("") }
    var capturedPhotoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    AlertDialog(
      onDismissRequest = { disputeTarget = null },
      title = { Text(if (type == "RETURN") "Request Return / Refund" else "Cancel Transaction") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(txn.title, style = MaterialTheme.typography.titleSmall)
          Text("Policy: ${txn.cancellationPolicy}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
          com.example.ui.common.IncidentPhotoCapture(
            capturedUri = capturedPhotoUri,
            onPhotoCaptured = { capturedPhotoUri = it },
            title = "Incident / Damage Evidence Photo",
            entityRef = "dispute:${txn.id}:$type",
            purpose = if (type == "RETURN") com.example.data.media.MediaPurpose.RETURN_DISPUTE else com.example.data.media.MediaPurpose.INCIDENT_REPORT,
            maxPhotos = 4
          )
        }
      },
      confirmButton = {
        Button(onClick = {
          val photoRef = capturedPhotoUri?.lastPathSegment?.let { " [Photo: $it]" }.orEmpty()
          SuperAppOperations.requestCancellationOrReturn(txn.id, type, reason.ifBlank { "Reported via app" } + photoRef)
          toastMsg = "$type logged for ${txn.id}"
          disputeTarget = null
        }) { Text("Confirm") }
      },
      dismissButton = { TextButton(onClick = { disputeTarget = null }) { Text("Close") } }
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(WorkvayaHeaderGradient)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Operations Hub", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Orders, Tracking, Addresses, Rewards & Partner Ops", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
          }
          IconButton(onClick = { showAdvancedHub = true }) {
            Icon(Icons.Filled.AutoAwesomeMosaic, contentDescription = "Open Advanced Hub", tint = Color.White)
          }
          IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White) }
        }

        val tabs = listOf("Orders & Tracking", "Addresses", "Rewards & Offers", "Partner Ops")
        LazyRow(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(tabs.size) { idx ->
            FilterChip(
              selected = activeTab == idx,
              onClick = { activeTab = idx },
              label = { Text(tabs[idx]) },
              modifier = Modifier.heightIn(min = 48.dp)
            )
          }
        }

        if (toastMsg.isNotBlank()) {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer
          ) {
            Text(toastMsg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
          }
        }

        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          when (activeTab) {
            0 -> {
              items(transactions, key = { it.id }) { txn ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Text(txn.kind.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                      StatusPill(txn.status.replace("_", " "))
                    }
                    Text(txn.title, style = MaterialTheme.typography.titleSmall)
                    Text("${txn.id} • ${txn.partnerName} • ETA: ${txn.etaText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Address: ${txn.addressLabel} • ${txn.createdAt}", style = MaterialTheme.typography.bodySmall)
                    Text("Total: ₹${String.format("%.2f", txn.totalPaid)} (GST ₹${String.format("%.2f", txn.gstAmount)}) • ${txn.paymentStatus.replace("_", " ")}", style = MaterialTheme.typography.labelLarge)
                    Text(txn.cancellationPolicy, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (txn.status != "CANCELLED" && txn.status != "REFUNDED") {
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                          onClick = { disputeTarget = txn to "CANCEL" },
                          modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Cancel") }
                        if (txn.kind == TransactionKind.CART_ORDER) {
                          OutlinedButton(
                            onClick = { disputeTarget = txn to "RETURN" },
                            modifier = Modifier.weight(1f).height(48.dp)
                          ) { Text("Return / Refund") }
                        }
                      }
                    }
                  }
                }
              }
              if (disputes.isNotEmpty()) {
                item { Text("Open Returns & Disputes (${disputes.size})", style = MaterialTheme.typography.titleMedium) }
                items(disputes) { d ->
                  WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${d.type} • ${d.transactionId}", style = MaterialTheme.typography.titleSmall)
                        StatusPill(d.status)
                      }
                      Text(d.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
              }
            }
            1 -> {
              items(addresses, key = { it.id }) { addr ->
                val serviceable = SuperAppOperations.isPinServiceable(addr.pinCode)
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(addr.label, style = MaterialTheme.typography.titleSmall)
                        if (addr.isDefault) StatusPill("Default")
                      }
                      Text("${addr.line}, ${addr.city}, ${addr.state} - ${addr.pinCode}", style = MaterialTheme.typography.bodySmall)
                      Text(if (serviceable) "PIN Serviceable" else "Outside current delivery zone", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (!addr.isDefault) {
                      TextButton(onClick = { SuperAppOperations.setDefaultAddress(addr.id) }) { Text("Set Default") }
                    }
                  }
                }
              }
              item {
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add New Saved Address", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = newLabel, onValueChange = { newLabel = it }, label = { Text("Label (Home / Work)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = newLine, onValueChange = { newLine = it }, label = { Text("Street / Landmark") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      OutlinedTextField(value = newCity, onValueChange = { newCity = it }, label = { Text("City") }, modifier = Modifier.weight(1f), singleLine = true)
                      OutlinedTextField(value = newPin, onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(6) }, label = { Text("PIN Code") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    WorkvayaGradientButton(
                      text = "SAVE ADDRESS",
                      onClick = {
                        SuperAppOperations.addSavedAddress(newLabel, newLine, newCity, "India", newPin)
                        newLabel = ""; newLine = ""; newPin = ""
                        toastMsg = "Address saved to your book."
                      },
                      modifier = Modifier.fillMaxWidth()
                    )
                  }
                }
              }
            }
            2 -> {
              item {
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Loyalty Points & Rewards", style = MaterialTheme.typography.titleMedium)
                    Text("$loyaltyPoints pts", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Earn points on verified transactions. Internal loyalty points are promotional rewards and not a regulated cash wallet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
              item {
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Referral Code", style = MaterialTheme.typography.titleMedium)
                    Text(referralCode, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Invite friends to WORKVAYA. Controlled referral benefits apply after first verified booking.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
              item { Text("Available Service-Specific Coupons", style = MaterialTheme.typography.titleMedium) }
              items(SuperAppOperations.availableCoupons) { rule ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text(rule.code, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                      StatusPill("Min ₹${rule.minOrderAmount.toInt()}")
                    }
                    Text(rule.description, style = MaterialTheme.typography.bodySmall)
                  }
                }
              }
            }
            3 -> {
              item { Text("Multi-Location Branches & Hours", style = MaterialTheme.typography.titleMedium) }
              items(branches, key = { it.id }) { br ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(br.name, style = MaterialTheme.typography.titleSmall)
                      Text("${br.address} • PIN ${br.pinCode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      Text("${br.operatingHours} • ${br.staffCount} staff assigned", style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(checked = br.isOpen, onCheckedChange = { SuperAppOperations.toggleBranchOpen(br.id) })
                  }
                }
              }
              item { Text("Inventory & Low-Stock Alerts", style = MaterialTheme.typography.titleMedium) }
              items(inventory, key = { it.id }) { inv ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(inv.name, style = MaterialTheme.typography.titleSmall)
                        if (inv.isLowStock) {
                          StatusPill(
                            "Low Stock",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                          )
                        }
                      }
                      Text("${inv.sku} • ${inv.variant} • ${inv.branchName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      Text("₹${inv.unitPrice.toInt()} • In stock: ${inv.stockQty}", style = MaterialTheme.typography.labelLarge)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      IconButton(onClick = { SuperAppOperations.adjustStock(inv.id, -1) }) {
                        Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "Decrease stock")
                      }
                      IconButton(onClick = { SuperAppOperations.adjustStock(inv.id, 1) }) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = "Increase stock", tint = MaterialTheme.colorScheme.primary)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
