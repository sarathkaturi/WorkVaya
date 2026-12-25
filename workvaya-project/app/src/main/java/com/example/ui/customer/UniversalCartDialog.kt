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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaGradientButton
import com.example.ui.theme.WorkvayaHeaderGradient
import java.util.UUID

/**
 * Universal Compatible Cart & Checkout.
 * Combines ONLY Shopping & Grocery purchases. Rides, Food, and Hotels stay separate transactions.
 */
@Composable
fun UniversalCartDialog(
  onDismiss: () -> Unit,
  onOrderConfirmed: (UnifiedTransaction) -> Unit
) {
  val items by SuperAppOperations.cartItems.collectAsState()
  val addresses by SuperAppOperations.savedAddresses.collectAsState()
  val appliedCoupon by SuperAppOperations.appliedCouponCode.collectAsState()

  var selectedAddrId by remember(addresses) {
    mutableStateOf(addresses.firstOrNull { it.isDefault }?.id ?: addresses.firstOrNull()?.id)
  }
  var checkoutKey by remember { mutableStateOf("cart-${UUID.randomUUID().toString().take(8)}") }
  var bannerMessage by remember { mutableStateOf("") }
  var bannerIsError by remember { mutableStateOf(false) }

  val selectedAddress = addresses.firstOrNull { it.id == selectedAddrId }
  val isServiceable = selectedAddress?.let { SuperAppOperations.isPinServiceable(it.pinCode) } ?: false
  val pricing = remember(items, appliedCoupon) { SuperAppOperations.computeCartPricing(items, appliedCoupon) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.background
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Branded Red-Burgundy Header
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
            Text("Universal Cart", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Shopping & Grocery only • Separate from Rides/Food", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close cart", tint = Color.White)
          }
        }

        if (items.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
              Text("Your Universal Cart is empty", style = MaterialTheme.typography.titleLarge)
              Text(
                "Add compatible Shopping or Grocery products to check out together with GST and coupons. Transport, Food, and Travel stay separate transactions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              WorkvayaGradientButton(
                text = "BROWSE CATEGORIES",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(0.7f)
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (bannerMessage.isNotBlank()) {
              item {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (bannerIsError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Text(
                    bannerMessage,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (bannerIsError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                  )
                }
              }
            }

            items(items, key = { "${it.offerId}_${it.variant}" }) { item ->
              WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${item.variant} • GST ${item.gstRatePercent}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("₹${String.format("%.2f", item.lineSubtotal)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { SuperAppOperations.updateCartQty(item.offerId, item.variant, -1) }) {
                      Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "Decrease quantity")
                    }
                    Text("${item.quantity}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 4.dp))
                    IconButton(onClick = { SuperAppOperations.updateCartQty(item.offerId, item.variant, 1) }) {
                      Icon(Icons.Filled.AddCircleOutline, contentDescription = "Increase quantity", tint = MaterialTheme.colorScheme.primary)
                    }
                  }
                }
              }
            }

            // Address & PIN Serviceability
            item {
              WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Delivery Address & Serviceability", style = MaterialTheme.typography.titleSmall)
                    StatusPill(
                      if (isServiceable) "PIN Serviceable" else "Out of Zone",
                      containerColor = if (isServiceable) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                      contentColor = if (isServiceable) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
                    )
                  }
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(addresses) { addr ->
                      FilterChip(
                        selected = addr.id == selectedAddrId,
                        onClick = { selectedAddrId = addr.id },
                        label = { Text("${addr.label} (${addr.pinCode})") },
                        modifier = Modifier.heightIn(min = 48.dp)
                      )
                    }
                  }
                  selectedAddress?.let {
                    Text("${it.line}, ${it.city}, ${it.state} - ${it.pinCode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }

            // Coupons
            item {
              WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("Apply Eligible Coupon", style = MaterialTheme.typography.titleSmall)
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SuperAppOperations.availableCoupons) { rule ->
                      val isSelected = appliedCoupon == rule.code
                      FilterChip(
                        selected = isSelected,
                        onClick = {
                          val res = SuperAppOperations.applyCoupon(if (isSelected) null else rule.code, TransactionKind.CART_ORDER)
                          res.onSuccess {
                            bannerMessage = it
                            bannerIsError = false
                          }.onFailure {
                            bannerMessage = it.message ?: "Coupon cannot be applied"
                            bannerIsError = true
                          }
                        },
                        label = { Text(rule.code) },
                        modifier = Modifier.heightIn(min = 48.dp)
                      )
                    }
                  }
                  Text("Offers apply only to eligible Shopping & Grocery cart items.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }

            // Pricing & GST Breakdown
            item {
              WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("Bill Details (INR • GST Included)", style = MaterialTheme.typography.titleSmall)
                  BillRow("Items Subtotal", "₹${String.format("%.2f", pricing.subtotal)}")
                  BillRow("GST (${pricing.gstRateSummary})", "₹${String.format("%.2f", pricing.gstAmount)}")
                  BillRow("Delivery Charge", if (pricing.deliveryFee == 0.0) "FREE" else "₹${String.format("%.2f", pricing.deliveryFee)}")
                  if (pricing.discount > 0) {
                    BillRow("Coupon Discount (${appliedCoupon ?: ""})", "-₹${String.format("%.2f", pricing.discount)}")
                  }
                  HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                  BillRow("Total Payable", "₹${String.format("%.2f", pricing.total)}", bold = true)
                  Text("Protected by idempotency key $checkoutKey (no duplicate charges).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }

          Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding()) {
              WorkvayaGradientButton(
                text = "CHECKOUT • ₹${String.format("%.2f", pricing.total)}",
                onClick = {
                  val addr = selectedAddress ?: return@WorkvayaGradientButton
                  val res = SuperAppOperations.checkoutCart(addr, checkoutKey)
                  res.onSuccess { txn ->
                    checkoutKey = "cart-${UUID.randomUUID().toString().take(8)}"
                    onOrderConfirmed(txn)
                  }.onFailure {
                    bannerMessage = it.message ?: "Unable to complete checkout"
                    bannerIsError = true
                  }
                },
                modifier = Modifier.fillMaxWidth().testTag("universal_cart_checkout_button")
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BillRow(label: String, value: String, bold: Boolean = false) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(
      label,
      style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    )
    Text(
      value,
      style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
      color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    )
  }
}
