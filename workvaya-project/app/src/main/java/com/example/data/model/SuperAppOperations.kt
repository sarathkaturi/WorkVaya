package com.example.data.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Shared operational engine backing WORKVAYA 2.0:
 * - Universal compatible cart (ONLY SHOPPING & GROCERY; incompatible services stay separate)
 * - Saved addresses & PIN code serviceability
 * - Coupons, GST/tax calculation, dynamic pricing, loyalty rewards & referrals
 * - Unified transaction reference layer with idempotency keys
 * - Cancellations, returns, refunds & disputes
 * - Partner inventory, low-stock alerts, branches & operating hours
 * - Admin feature flags, fraud signals & audit logs
 */

enum class TransactionKind(val label: String) {
  CART_ORDER("Shopping / Grocery Order"),
  RIDE("Transport Ride"),
  FOOD_ORDER("Food & Dining Order"),
  HOME_SERVICE("Home Service Booking"),
  TRAVEL("Travel Reservation"),
  DELIVERY("Parcel / Relocation"),
  OTHER("Service Transaction")
}

data class SavedAddress(
  val id: String,
  val label: String,
  val line: String,
  val city: String,
  val state: String,
  val pinCode: String,
  val isDefault: Boolean = false
)

data class CartItem(
  val offerId: String,
  val categoryId: String,
  val workflowType: CategoryWorkflowType,
  val title: String,
  val variant: String,
  val unitPrice: Double,
  val quantity: Int,
  val gstRatePercent: Int,
  val sku: String = "SKU-WVY"
) {
  val lineSubtotal: Double get() = unitPrice * quantity
  val lineGst: Double get() = (lineSubtotal * gstRatePercent) / 100.0
}

data class CouponRule(
  val code: String,
  val description: String,
  val discountPercent: Int,
  val maxDiscount: Double,
  val minOrderAmount: Double,
  val allowedKinds: Set<TransactionKind>
)

data class UnifiedTransaction(
  val id: String,
  val idempotencyKey: String,
  val kind: TransactionKind,
  val title: String,
  val addressLabel: String,
  val subtotal: Double,
  val discount: Double,
  val gstAmount: Double,
  val deliveryFee: Double,
  val totalPaid: Double,
  val currency: String = "INR",
  val status: String, // CONFIRMED, PREPARING, OUT_FOR_DELIVERY, COMPLETED, CANCELLED, RETURN_REQUESTED, REFUNDED
  val paymentStatus: String, // PENDING_VERIFICATION, VERIFIED_SANDBOX, REFUNDED
  val couponCode: String? = null,
  val cancellationPolicy: String,
  val partnerName: String = "Workvaya Verified Partner",
  val etaText: String = "25–35 mins",
  val createdAt: String = "Just now"
)

data class InventoryItem(
  val id: String,
  val sku: String,
  val name: String,
  val variant: String,
  val stockQty: Int,
  val lowStockThreshold: Int = 5,
  val unitPrice: Double,
  val branchName: String
) {
  val isLowStock: Boolean get() = stockQty <= lowStockThreshold
}

data class BusinessBranch(
  val id: String,
  val name: String,
  val address: String,
  val pinCode: String,
  val operatingHours: String,
  val isOpen: Boolean = true,
  val staffCount: Int = 3
)

data class DisputeRecord(
  val id: String,
  val transactionId: String,
  val type: String, // CANCELLATION, RETURN, REFUND, QUALITY
  val reason: String,
  val status: String = "OPEN", // OPEN, UNDER_REVIEW, RESOLVED
  val createdAt: String = "Today"
)

data class FeatureFlagItem(
  val key: String,
  val label: String,
  val description: String,
  val enabled: Boolean
)

data class FraudAlert(
  val id: String,
  val title: String,
  val severity: String, // HIGH, MEDIUM, LOW
  val detail: String,
  val resolved: Boolean = false
)

data class AuditLogEntry(
  val id: String,
  val actor: String,
  val action: String,
  val timestamp: String
)

data class CartPricingBreakdown(
  val subtotal: Double,
  val gstAmount: Double,
  val deliveryFee: Double,
  val discount: Double,
  val total: Double,
  val gstRateSummary: String
)

object SuperAppOperations {

  private val serviceablePinPrefixes = setOf("50", "56", "40", "11", "60", "30", "38", "41", "70", "53")

  val availableCoupons: List<CouponRule> = listOf(
    CouponRule(
      code = "FIRST50",
      description = "15% off up to ₹150 on orders above ₹249",
      discountPercent = 15,
      maxDiscount = 150.0,
      minOrderAmount = 249.0,
      allowedKinds = setOf(TransactionKind.CART_ORDER, TransactionKind.FOOD_ORDER, TransactionKind.HOME_SERVICE)
    ),
    CouponRule(
      code = "GROCERY20",
      description = "20% off up to ₹120 on Shopping & Grocery cart",
      discountPercent = 20,
      maxDiscount = 120.0,
      minOrderAmount = 199.0,
      allowedKinds = setOf(TransactionKind.CART_ORDER)
    ),
    CouponRule(
      code = "WORKVAYA10",
      description = "10% off up to ₹200 across eligible services",
      discountPercent = 10,
      maxDiscount = 200.0,
      minOrderAmount = 150.0,
      allowedKinds = TransactionKind.entries.toSet()
    )
  )

  private val _savedAddresses = MutableStateFlow(
    listOf(
      SavedAddress("addr_home", "Home", "Flat 402, Jubilee Residency, Madhapur", "Hyderabad", "Telangana", "500081", isDefault = true),
      SavedAddress("addr_work", "Office", "Tower B, Mindspace Tech Park, Hitech City", "Hyderabad", "Telangana", "500081", isDefault = false),
      SavedAddress("addr_mum", "Mumbai Base", "Andheri West, Link Road", "Mumbai", "Maharashtra", "400053", isDefault = false)
    )
  )
  val savedAddresses: StateFlow<List<SavedAddress>> = _savedAddresses.asStateFlow()

  private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
  val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

  private val _appliedCouponCode = MutableStateFlow<String?>(null)
  val appliedCouponCode: StateFlow<String?> = _appliedCouponCode.asStateFlow()

  private val _loyaltyPoints = MutableStateFlow(240)
  val loyaltyPoints: StateFlow<Int> = _loyaltyPoints.asStateFlow()

  private val _transactions = MutableStateFlow(
    listOf(
      UnifiedTransaction(
        id = "TXN-WVY-9001",
        idempotencyKey = "seed-9001",
        kind = TransactionKind.RIDE,
        title = "Auto-Rickshaw • City Center",
        addressLabel = "Madhapur → Hitech City",
        subtotal = 85.0,
        discount = 0.0,
        gstAmount = 4.25,
        deliveryFee = 0.0,
        totalPaid = 89.25,
        status = "OUT_FOR_DELIVERY",
        paymentStatus = "VERIFIED_SANDBOX",
        cancellationPolicy = "Free cancel within 2 mins of driver match",
        partnerName = "Ramesh K. • TS09 UB 4412",
        etaText = "4 mins away",
        createdAt = "Today, 9:40 AM"
      ),
      UnifiedTransaction(
        id = "TXN-WVY-9002",
        idempotencyKey = "seed-9002",
        kind = TransactionKind.CART_ORDER,
        title = "Fresh Farm Veg & Fruit Box (×1)",
        addressLabel = "Home • 500081",
        subtotal = 249.0,
        discount = 37.35,
        gstAmount = 12.45,
        deliveryFee = 25.0,
        totalPaid = 249.10,
        status = "COMPLETED",
        paymentStatus = "VERIFIED_SANDBOX",
        couponCode = "GROCERY20",
        cancellationPolicy = "Eligible for return/refund within 24 hrs",
        partnerName = "GreenBasket Fresh Hub",
        etaText = "Delivered",
        createdAt = "Yesterday"
      )
    )
  )
  val transactions: StateFlow<List<UnifiedTransaction>> = _transactions.asStateFlow()

  private val _disputes = MutableStateFlow<List<DisputeRecord>>(emptyList())
  val disputes: StateFlow<List<DisputeRecord>> = _disputes.asStateFlow()

  private val _inventory = MutableStateFlow(
    listOf(
      InventoryItem("inv_1", "SKU-GRC-101", "Fresh Farm Veg & Fruit Box", "2.5 kg Box", stockQty = 4, lowStockThreshold = 5, unitPrice = 249.0, branchName = "Madhapur Hub"),
      InventoryItem("inv_2", "SKU-GRC-102", "Daily Essentials Pantry Pack", "5 kg Pack", stockQty = 18, lowStockThreshold = 5, unitPrice = 499.0, branchName = "Madhapur Hub"),
      InventoryItem("inv_3", "SKU-ELC-201", "Wireless ANC Headphones", "Matte Black", stockQty = 3, lowStockThreshold = 4, unitPrice = 2999.0, branchName = "Andheri Store"),
      InventoryItem("inv_4", "SKU-BAG-305", "Handcrafted Leather Work Tote", "Burgundy", stockQty = 11, lowStockThreshold = 3, unitPrice = 1899.0, branchName = "Andheri Store")
    )
  )
  val inventory: StateFlow<List<InventoryItem>> = _inventory.asStateFlow()

  private val _branches = MutableStateFlow(
    listOf(
      BusinessBranch("br_1", "Madhapur Hub", "Plot 12, Ayyappa Society, Hyderabad", "500081", "7:00 AM – 10:30 PM", isOpen = true, staffCount = 6),
      BusinessBranch("br_2", "Andheri Store", "Link Road, Andheri West, Mumbai", "400053", "9:00 AM – 9:30 PM", isOpen = true, staffCount = 4)
    )
  )
  val branches: StateFlow<List<BusinessBranch>> = _branches.asStateFlow()

  private val _featureFlags = MutableStateFlow(
    listOf(
      FeatureFlagItem("flag_cart", "Universal Compatible Cart", "Allow combining Shopping & Grocery items", true),
      FeatureFlagItem("flag_rural", "Low-Data Rural Mode", "Reduce photo resolution on slow networks", true),
      FeatureFlagItem("flag_dynamic_surge", "Dynamic Peak Pricing", "Apply surge multiplier during peak hours", false),
      FeatureFlagItem("flag_international", "Multi-Currency Preview", "Show regional currency estimates (INR default)", true)
    )
  )
  val featureFlags: StateFlow<List<FeatureFlagItem>> = _featureFlags.asStateFlow()

  private val _fraudAlerts = MutableStateFlow(
    listOf(
      FraudAlert("fr_1", "Repeated coupon retry detected", "MEDIUM", "Account attempted invalid promo code 6 times in 2 minutes."),
      FraudAlert("fr_2", "Duplicate payout bank IFSC check", "HIGH", "Two partner onboarding drafts share identical payout details.")
    )
  )
  val fraudAlerts: StateFlow<List<FraudAlert>> = _fraudAlerts.asStateFlow()

  private val _auditLogs = MutableStateFlow(
    listOf(
      AuditLogEntry("al_1", "System Policy", "Enforced separate transactions for rides, food, and hotels", "Today, 8:00 AM"),
      AuditLogEntry("al_2", "Admin Guard", "Enabled idempotency keys on checkout & bookings", "Today, 8:15 AM")
    )
  )
  val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

  private val processedIdempotencyKeys = mutableSetOf("seed-9001", "seed-9002")

  fun isCartCompatible(workflowType: CategoryWorkflowType): Boolean =
    workflowType == CategoryWorkflowType.SHOPPING || workflowType == CategoryWorkflowType.GROCERY

  fun isPinServiceable(pinCode: String): Boolean {
    val clean = pinCode.trim()
    return clean.length == 6 && clean.all { it.isDigit() } && serviceablePinPrefixes.any { clean.startsWith(it) }
  }

  fun gstPercentFor(workflowType: CategoryWorkflowType): Int = when (workflowType) {
    CategoryWorkflowType.GROCERY, CategoryWorkflowType.FOOD, CategoryWorkflowType.RIDE -> 5
    else -> 18
  }

  fun cancellationPolicyFor(kind: TransactionKind): String = when (kind) {
    TransactionKind.RIDE -> "Free cancel within 2 mins of driver match; ₹30 fee after arrival"
    TransactionKind.FOOD_ORDER -> "Free cancel before kitchen accepts order"
    TransactionKind.CART_ORDER -> "Eligible for return/refund within 24 hrs (grocery) or 7 days (shopping)"
    TransactionKind.TRAVEL -> "Free cancel up to 24 hrs before check-in"
    TransactionKind.HOME_SERVICE -> "Free reschedule up to 2 hrs before slot"
    TransactionKind.DELIVERY -> "Free cancel prior to pickup scan"
    TransactionKind.OTHER -> "Standard service-specific cancellation policy applies"
  }

  fun addToCart(offer: CategoryOffer, workflowType: CategoryWorkflowType, variant: String = "Standard"): Result<String> {
    if (!isCartCompatible(workflowType)) {
      return Result.failure(
        IllegalArgumentException(
          "Incompatible item: ${workflowType.name.lowercase().replace('_', ' ')} bookings must be checked out separately from Shopping & Grocery cart."
        )
      )
    }
    val current = _cartItems.value.toMutableList()
    val idx = current.indexOfFirst { it.offerId == offer.id && it.variant == variant }
    if (idx >= 0) {
      val existing = current[idx]
      current[idx] = existing.copy(quantity = existing.quantity + 1)
    } else {
      current.add(
        CartItem(
          offerId = offer.id,
          categoryId = offer.categoryId,
          workflowType = workflowType,
          title = offer.title,
          variant = variant,
          unitPrice = offer.price,
          quantity = 1,
          gstRatePercent = gstPercentFor(workflowType)
        )
      )
    }
    _cartItems.value = current
    return Result.success("Added ${offer.title} to Universal Cart")
  }

  fun updateCartQty(offerId: String, variant: String, delta: Int) {
    _cartItems.value = _cartItems.value.mapNotNull { item ->
      if (item.offerId == offerId && item.variant == variant) {
        val next = item.quantity + delta
        if (next <= 0) null else item.copy(quantity = next)
      } else item
    }
  }

  fun clearCart() {
    _cartItems.value = emptyList()
    _appliedCouponCode.value = null
  }

  fun applyCoupon(code: String?, kind: TransactionKind = TransactionKind.CART_ORDER): Result<String> {
    if (code.isNullOrBlank()) {
      _appliedCouponCode.value = null
      return Result.success("Coupon removed")
    }
    val rule = availableCoupons.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
      ?: return Result.failure(IllegalArgumentException("Invalid coupon code"))
    if (kind !in rule.allowedKinds) {
      return Result.failure(IllegalArgumentException("Coupon ${rule.code} does not apply to ${kind.label}"))
    }
    val subtotal = _cartItems.value.sumOf { it.lineSubtotal }
    if (subtotal < rule.minOrderAmount && kind == TransactionKind.CART_ORDER) {
      return Result.failure(IllegalArgumentException("Minimum order ₹${rule.minOrderAmount.toInt()} required"))
    }
    _appliedCouponCode.value = rule.code
    return Result.success("Applied ${rule.code}: ${rule.description}")
  }

  fun computeCartPricing(items: List<CartItem> = _cartItems.value, couponCode: String? = _appliedCouponCode.value): CartPricingBreakdown {
    val subtotal = items.sumOf { it.lineSubtotal }
    val gst = items.sumOf { it.lineGst }
    val deliveryFee = if (subtotal == 0.0 || subtotal >= 499.0) 0.0 else 29.0
    val rule = couponCode?.let { c -> availableCoupons.firstOrNull { it.code.equals(c, ignoreCase = true) } }
    val discount = if (rule != null && TransactionKind.CART_ORDER in rule.allowedKinds && subtotal >= rule.minOrderAmount) {
      ((subtotal * rule.discountPercent) / 100.0).coerceAtMost(rule.maxDiscount)
    } else 0.0
    val total = (subtotal + gst + deliveryFee - discount).coerceAtLeast(0.0)
    val gstRates = items.map { it.gstRatePercent }.toSet().sorted().joinToString("%/") { "$it" }
    return CartPricingBreakdown(
      subtotal = round2(subtotal),
      gstAmount = round2(gst),
      deliveryFee = round2(deliveryFee),
      discount = round2(discount),
      total = round2(total),
      gstRateSummary = if (gstRates.isEmpty()) "5%" else "$gstRates%"
    )
  }

  /**
   * Idempotent checkout for compatible cart items.
   * Rejects duplicate submissions with identical idempotency keys.
   */
  fun checkoutCart(
    address: SavedAddress,
    idempotencyKey: String
  ): Result<UnifiedTransaction> {
    if (idempotencyKey in processedIdempotencyKeys) {
      return Result.failure(IllegalStateException("Duplicate checkout prevented by idempotency guard."))
    }
    if (!isPinServiceable(address.pinCode)) {
      return Result.failure(IllegalStateException("PIN ${address.pinCode} is currently outside our delivery zone."))
    }
    val items = _cartItems.value
    if (items.isEmpty()) return Result.failure(IllegalStateException("Your cart is empty."))

    val pricing = computeCartPricing(items, _appliedCouponCode.value)
    val summaryTitle = if (items.size == 1) "${items.first().title} (×${items.first().quantity})"
      else "${items.first().title} + ${items.size - 1} more"

    val txn = UnifiedTransaction(
      id = "TXN-WVY-${(1000..9999).random()}",
      idempotencyKey = idempotencyKey,
      kind = TransactionKind.CART_ORDER,
      title = summaryTitle,
      addressLabel = "${address.label} • ${address.pinCode}",
      subtotal = pricing.subtotal,
      discount = pricing.discount,
      gstAmount = pricing.gstAmount,
      deliveryFee = pricing.deliveryFee,
      totalPaid = pricing.total,
      status = "CONFIRMED",
      paymentStatus = "VERIFIED_SANDBOX",
      couponCode = _appliedCouponCode.value,
      cancellationPolicy = cancellationPolicyFor(TransactionKind.CART_ORDER),
      partnerName = "Workvaya Merchant Fulfilment",
      etaText = "35–45 mins"
    )
    processedIdempotencyKeys.add(idempotencyKey)
    _transactions.value = listOf(txn) + _transactions.value
    _loyaltyPoints.value += (pricing.total / 25.0).roundToInt().coerceAtLeast(10)
    logAudit("Customer", "Placed compatible cart order ${txn.id} (₹${txn.totalPaid})")
    clearCart()
    return Result.success(txn)
  }

  /**
   * Records a separate service-specific transaction (Ride, Food, Travel, Home Service, Delivery)
   * linked into the unified customer activity view without merging incompatible checkouts.
   */
  fun recordServiceTransaction(
    kind: TransactionKind,
    title: String,
    addressLabel: String,
    baseAmount: Double,
    workflowType: CategoryWorkflowType,
    idempotencyKey: String,
    partnerName: String = "Workvaya Verified Partner",
    etaText: String = "20–30 mins"
  ): Result<UnifiedTransaction> {
    if (idempotencyKey in processedIdempotencyKeys) {
      return Result.failure(IllegalStateException("Duplicate booking prevented by idempotency guard."))
    }
    val gstPct = gstPercentFor(workflowType)
    val gst = round2((baseAmount * gstPct) / 100.0)
    val total = round2(baseAmount + gst)
    val txn = UnifiedTransaction(
      id = "TXN-WVY-${(1000..9999).random()}",
      idempotencyKey = idempotencyKey,
      kind = kind,
      title = title,
      addressLabel = addressLabel,
      subtotal = round2(baseAmount),
      discount = 0.0,
      gstAmount = gst,
      deliveryFee = 0.0,
      totalPaid = total,
      status = if (kind == TransactionKind.RIDE) "OUT_FOR_DELIVERY" else "CONFIRMED",
      paymentStatus = "VERIFIED_SANDBOX",
      cancellationPolicy = cancellationPolicyFor(kind),
      partnerName = partnerName,
      etaText = etaText
    )
    processedIdempotencyKeys.add(idempotencyKey)
    _transactions.value = listOf(txn) + _transactions.value
    _loyaltyPoints.value += (total / 40.0).roundToInt().coerceAtLeast(5)
    logAudit("Customer", "Created separate ${kind.label} ${txn.id}")
    return Result.success(txn)
  }

  fun requestCancellationOrReturn(txnId: String, type: String, reason: String) {
    _transactions.value = _transactions.value.map {
      if (it.id == txnId) {
        it.copy(
          status = if (type == "RETURN") "RETURN_REQUESTED" else "CANCELLED",
          paymentStatus = if (type == "CANCEL") "REFUNDED" else it.paymentStatus
        )
      } else it
    }
    _disputes.value = listOf(
      DisputeRecord(
        id = "DSP-${UUID.randomUUID().toString().take(5).uppercase()}",
        transactionId = txnId,
        type = type,
        reason = reason.ifBlank { "Requested by customer" }
      )
    ) + _disputes.value
    logAudit("Customer", "$type requested for $txnId")
  }

  fun addSavedAddress(label: String, line: String, city: String, state: String, pinCode: String) {
    val cleanPin = pinCode.filter { it.isDigit() }.take(6)
    val item = SavedAddress(
      id = "addr_${UUID.randomUUID().toString().take(6)}",
      label = label.ifBlank { "Saved Place" },
      line = line.ifBlank { city },
      city = city,
      state = state,
      pinCode = cleanPin.ifBlank { "500081" },
      isDefault = _savedAddresses.value.isEmpty()
    )
    _savedAddresses.value = _savedAddresses.value + item
  }

  fun setDefaultAddress(addressId: String) {
    _savedAddresses.value = _savedAddresses.value.map { it.copy(isDefault = it.id == addressId) }
  }

  fun adjustStock(itemId: String, delta: Int) {
    _inventory.value = _inventory.value.map {
      if (it.id == itemId) it.copy(stockQty = (it.stockQty + delta).coerceAtLeast(0)) else it
    }
    logAudit("Partner", "Adjusted inventory $itemId by $delta")
  }

  fun toggleBranchOpen(branchId: String) {
    _branches.value = _branches.value.map {
      if (it.id == branchId) it.copy(isOpen = !it.isOpen) else it
    }
    logAudit("Partner", "Toggled operating state for branch $branchId")
  }

  fun toggleFeatureFlag(key: String) {
    _featureFlags.value = _featureFlags.value.map {
      if (it.key == key) {
        logAudit("Admin", "Set feature flag ${it.key} = ${!it.enabled}")
        it.copy(enabled = !it.enabled)
      } else it
    }
  }

  fun resolveFraudAlert(alertId: String) {
    _fraudAlerts.value = _fraudAlerts.value.map {
      if (it.id == alertId) it.copy(resolved = true) else it
    }
    logAudit("Admin", "Resolved fraud alert $alertId")
  }

  private fun logAudit(actor: String, action: String) {
    _auditLogs.value = (listOf(
      AuditLogEntry("al_${(100..999).random()}", actor, action, "Just now")
    ) + _auditLogs.value).take(20)
  }

  private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
