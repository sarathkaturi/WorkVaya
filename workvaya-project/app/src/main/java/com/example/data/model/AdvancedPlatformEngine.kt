package com.example.data.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * WORKVAYA 2.0 — Advanced Platform Completeness Engine (15 Frozen Areas).
 * Preserves one central account, 14 canonical categories, and separate transaction records
 * linked via parent experiences where coordination is helpful.
 */

// 1. Multi-Service Parent Plan (linked but independent transactions)
data class LinkedPlanItem(
  val id: String,
  val transactionRef: String,
  val categoryId: String,
  val label: String,
  val providerName: String,
  val amount: Double,
  val status: String // SCHEDULED, CONFIRMED, IN_PROGRESS, COMPLETED
)

data class MultiServicePlan(
  val id: String,
  val title: String,
  val targetDate: String,
  val items: List<LinkedPlanItem>
) {
  val completedCount: Int get() = items.count { it.status == "COMPLETED" }
  val progressPercent: Int get() = if (items.isEmpty()) 0 else (completedCount * 100) / items.size
}

// 2. Group Bookings & Split Payments
data class GroupParticipant(
  val name: String,
  val role: String, // ORGANIZER, MEMBER
  val paid: Boolean
)

data class GroupBooking(
  val id: String,
  val title: String,
  val categoryName: String,
  val date: String,
  val totalAmount: Double,
  val participants: List<GroupParticipant>
) {
  val splitAmountPerPerson: Double
    get() = if (participants.isEmpty()) totalAmount else ((totalAmount / participants.size) * 100.0).roundToInt() / 100.0
}

// 3 & 4. Subscriptions & Scheduled Recurring Orders
data class RecurringPlan(
  val id: String,
  val title: String,
  val cadence: String, // Weekly, Bi-weekly, Monthly
  val amount: Double,
  val nextRunDate: String,
  val status: String // ACTIVE, PAUSED, CANCELLED
)

// 5. Waitlist System
data class WaitlistEntry(
  val id: String,
  val serviceTitle: String,
  val preferredSlot: String,
  val status: String // WAITING, SLOT_OPEN, CANCELLED
)

// 6 & 7. Price Transparency, Quotes & Negotiation
data class QuoteOffer(
  val id: String,
  val requestTitle: String,
  val providerName: String,
  val basePrice: Double,
  val materialCharges: Double,
  val gstAmount: Double,
  val etaLabel: String,
  val status: String // PENDING, ACCEPTED, DECLINED
) {
  val finalPayable: Double get() = ((basePrice + materialCharges + gstAmount) * 100.0).roundToInt() / 100.0
}

// 8. Digital Agreements & Milestones
data class AgreementMilestone(
  val id: String,
  val title: String,
  val amount: Double,
  val evidenceNote: String,
  val status: String // PENDING_APPROVAL, APPROVED
)

data class DigitalAgreement(
  val id: String,
  val title: String,
  val counterparty: String,
  val milestones: List<AgreementMilestone>
)

// 9 & 10. Customer & Provider Protection
data class ProtectionCase(
  val id: String,
  val referenceId: String,
  val partyType: String, // CUSTOMER_PROTECTION, PROVIDER_APPEAL, NO_SHOW
  val summary: String,
  val evidenceLabel: String,
  val status: String // OPEN, UNDER_REVIEW, RESOLVED
)

// 11. Gift Cards & Vouchers
data class VoucherItem(
  val code: String,
  val title: String,
  val valueAmount: Double,
  val expiryDate: String,
  val eligibleScope: String,
  val redeemed: Boolean = false
)

// 12 & 13. Business CRM & Partner API Access
data class CrmCustomer(
  val id: String,
  val name: String,
  val bookingsCount: Int,
  val lifetimeSpend: Double,
  val lastNote: String
)

data class PartnerApiAccess(
  val id: String,
  val appName: String,
  val maskedKey: String,
  val scope: String,
  val active: Boolean
)

// 14 & 15. Platform Status Centre & Emergency Controls
enum class ServiceHealth(val label: String) {
  OPERATIONAL("Operational"),
  DEGRADED("Degraded"),
  MAINTENANCE("Maintenance"),
  SUSPENDED("Emergency Suspended")
}

data class ServiceStatusNotice(
  val categoryId: String,
  val categoryName: String,
  val health: ServiceHealth,
  val message: String,
  val regionScope: String = "India"
)

// Security Active Sessions & Financial Chargebacks
data class ActiveSession(
  val id: String,
  val device: String,
  val location: String,
  val lastActive: String,
  val isCurrent: Boolean,
  val revoked: Boolean = false
)

data class ChargebackRecord(
  val id: String,
  val transactionId: String,
  val amount: Double,
  val reason: String,
  val status: String // OPEN, REFUND_APPROVED, CONTESTED
)

object AdvancedPlatformEngine {

  private val _plans = MutableStateFlow(
    listOf(
      MultiServicePlan(
        id = "plan_move_01",
        title = "House Move • Madhapur → Hitech City",
        targetDate = "28 Dec 2026",
        items = listOf(
          LinkedPlanItem("lp_1", "TXN-MV-301", "cat_delivery", "Moving & Packing Service", "SafeShift Relocators", 4500.0, "CONFIRMED"),
          LinkedPlanItem("lp_2", "TXN-SH-302", "cat_shopping", "Packing Boxes & Tape Order", "HomeDepot Local", 690.0, "COMPLETED"),
          LinkedPlanItem("lp_3", "TXN-HM-303", "cat_home", "Move-in Deep Cleaning", "SparkClean Crew", 1499.0, "SCHEDULED"),
          LinkedPlanItem("lp_4", "TXN-HM-304", "cat_home", "AC & Appliance Installation", "VoltCare Tech", 899.0, "SCHEDULED")
        )
      )
    )
  )
  val plans: StateFlow<List<MultiServicePlan>> = _plans.asStateFlow()

  private val _groupBookings = MutableStateFlow(
    listOf(
      GroupBooking(
        id = "grp_1",
        title = "Weekend Resort Stay • Coorg",
        categoryName = "Travel & Accommodation",
        date = "02 Jan 2027",
        totalAmount = 12000.0,
        participants = listOf(
          GroupParticipant("You (Organizer)", "ORGANIZER", paid = true),
          GroupParticipant("Ananya R.", "MEMBER", paid = true),
          GroupParticipant("Karthik V.", "MEMBER", paid = false),
          GroupParticipant("Meera S.", "MEMBER", paid = false)
        )
      )
    )
  )
  val groupBookings: StateFlow<List<GroupBooking>> = _groupBookings.asStateFlow()

  private val _recurringPlans = MutableStateFlow(
    listOf(
      RecurringPlan("rec_1", "Weekly Fresh Grocery Box", "Weekly", 299.0, "26 Dec 2026", "ACTIVE"),
      RecurringPlan("rec_2", "Bi-Weekly Home Cleaning", "Bi-weekly", 799.0, "03 Jan 2027", "ACTIVE"),
      RecurringPlan("rec_3", "WORKVAYA Plus Benefits", "Monthly", 199.0, "15 Jan 2027", "PAUSED")
    )
  )
  val recurringPlans: StateFlow<List<RecurringPlan>> = _recurringPlans.asStateFlow()

  private val _waitlist = MutableStateFlow(
    listOf(
      WaitlistEntry("wl_1", "Split AC Foam Service • Sunday AM", "Sun, 10:00 AM", "WAITING"),
      WaitlistEntry("wl_2", "Wedding Photography Studio Slot", "14 Feb 2027", "SLOT_OPEN")
    )
  )
  val waitlist: StateFlow<List<WaitlistEntry>> = _waitlist.asStateFlow()

  private val _quotes = MutableStateFlow(
    listOf(
      QuoteOffer("q_1", "2BHK Interior Painting", "ColorCraft Pros", 14500.0, 4200.0, 3366.0, "Starts in 2 days", "PENDING"),
      QuoteOffer("q_2", "2BHK Interior Painting", "PrimeBrush Studio", 13200.0, 4800.0, 3240.0, "Starts in 4 days", "PENDING")
    )
  )
  val quotes: StateFlow<List<QuoteOffer>> = _quotes.asStateFlow()

  private val _agreements = MutableStateFlow(
    listOf(
      DigitalAgreement(
        id = "agr_1",
        title = "E-Commerce Website Redesign",
        counterparty = "DevPulse Freelance Studio",
        milestones = listOf(
          AgreementMilestone("ms_1", "UI Wireframes & Design System", 8000.0, "Figma file attached", "APPROVED"),
          AgreementMilestone("ms_2", "Checkout & Mobile Build", 12000.0, "Staging link submitted", "PENDING_APPROVAL")
        )
      )
    )
  )
  val agreements: StateFlow<List<DigitalAgreement>> = _agreements.asStateFlow()

  private val _protectionCases = MutableStateFlow(
    listOf(
      ProtectionCase("pc_1", "TXN-WVY-9002", "CUSTOMER_PROTECTION", "Delivery photo proof attached and verified.", "Photo receipt #IMG-88", "RESOLVED"),
      ProtectionCase("pc_2", "TXN-DRV-104", "NO_SHOW", "Driver waited 10 mins at pickup; fee protection review.", "GPS timestamp log", "UNDER_REVIEW")
    )
  )
  val protectionCases: StateFlow<List<ProtectionCase>> = _protectionCases.asStateFlow()

  private val _vouchers = MutableStateFlow(
    listOf(
      VoucherItem("WVY-GIFT-250", "WORKVAYA Welcome Gift Voucher", 250.0, "31 Mar 2027", "Shopping, Grocery & Home Services", redeemed = false),
      VoucherItem("WVY-CARE-100", "Home Care Appreciation Voucher", 100.0, "28 Feb 2027", "Home & Maintenance", redeemed = false)
    )
  )
  val vouchers: StateFlow<List<VoucherItem>> = _vouchers.asStateFlow()

  private val _crmCustomers = MutableStateFlow(
    listOf(
      CrmCustomer("crm_1", "Priya Nair", 7, 11420.0, "Prefers morning AC slots • Repeat VIP"),
      CrmCustomer("crm_2", "Arjun Mehta", 3, 4850.0, "Requested GST invoice for office cleaning")
    )
  )
  val crmCustomers: StateFlow<List<CrmCustomer>> = _crmCustomers.asStateFlow()

  private val _partnerApis = MutableStateFlow(
    listOf(
      PartnerApiAccess("api_1", "ERP Inventory Sync", "wvy_live_••••94a2", "inventory:read, orders:read", active = true),
      PartnerApiAccess("api_2", "Webhook Alerts", "wvy_live_••••31c8", "bookings:notify", active = true)
    )
  )
  val partnerApis: StateFlow<List<PartnerApiAccess>> = _partnerApis.asStateFlow()

  private val _statusNotices = MutableStateFlow(
    listOf(
      ServiceStatusNotice("cat_transport", "Transport & Mobility", ServiceHealth.OPERATIONAL, "Live matching running normally."),
      ServiceStatusNotice("cat_food", "Food & Dining", ServiceHealth.OPERATIONAL, "Partner restaurants accepting orders."),
      ServiceStatusNotice("cat_delivery", "Delivery & Logistics", ServiceHealth.DEGRADED, "Minor monsoon ETA delays in select PINs."),
      ServiceStatusNotice("cat_payments", "Payment Gateway", ServiceHealth.MAINTENANCE, "Scheduled bank maintenance window Sun 2–3 AM.")
    )
  )
  val statusNotices: StateFlow<List<ServiceStatusNotice>> = _statusNotices.asStateFlow()

  private val _sessions = MutableStateFlow(
    listOf(
      ActiveSession("ses_1", "Android Phone • This Device", "Hyderabad, IN", "Active now", isCurrent = true),
      ActiveSession("ses_2", "Chrome Web • Desktop", "Mumbai, IN", "2 days ago", isCurrent = false)
    )
  )
  val sessions: StateFlow<List<ActiveSession>> = _sessions.asStateFlow()

  private val _chargebacks = MutableStateFlow(
    listOf(
      ChargebackRecord("cb_1", "TXN-WVY-8841", 599.0, "Customer requested partial refund for delayed slot", "OPEN")
    )
  )
  val chargebacks: StateFlow<List<ChargebackRecord>> = _chargebacks.asStateFlow()

  private val _analyticsConsent = MutableStateFlow(true)
  val analyticsConsent: StateFlow<Boolean> = _analyticsConsent.asStateFlow()

  fun markPlanItemCompleted(planId: String, itemId: String) {
    _plans.value = _plans.value.map { plan ->
      if (plan.id == planId) {
        plan.copy(items = plan.items.map { if (it.id == itemId) it.copy(status = "COMPLETED") else it })
      } else plan
    }
  }

  fun markParticipantPaid(groupId: String, name: String) {
    _groupBookings.value = _groupBookings.value.map { grp ->
      if (grp.id == groupId) {
        grp.copy(participants = grp.participants.map { if (it.name == name) it.copy(paid = true) else it })
      } else grp
    }
  }

  fun updateRecurringStatus(planId: String, newStatus: String) {
    _recurringPlans.value = _recurringPlans.value.map {
      if (it.id == planId) it.copy(status = newStatus) else it
    }
  }

  fun removeWaitlist(entryId: String) {
    _waitlist.value = _waitlist.value.filterNot { it.id == entryId }
  }

  fun acceptQuote(quoteId: String) {
    val target = _quotes.value.firstOrNull { it.id == quoteId } ?: return
    _quotes.value = _quotes.value.map { q ->
      when {
        q.id == quoteId -> q.copy(status = "ACCEPTED")
        q.requestTitle == target.requestTitle -> q.copy(status = "DECLINED")
        else -> q
      }
    }
  }

  fun approveMilestone(agreementId: String, milestoneId: String) {
    _agreements.value = _agreements.value.map { agr ->
      if (agr.id == agreementId) {
        agr.copy(milestones = agr.milestones.map {
          if (it.id == milestoneId) it.copy(status = "APPROVED") else it
        })
      } else agr
    }
  }

  fun redeemVoucher(code: String): Result<VoucherItem> {
    val target = _vouchers.value.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
      ?: return Result.failure(IllegalArgumentException("Voucher not found"))
    if (target.redeemed) {
      return Result.failure(IllegalStateException("Voucher already redeemed"))
    }
    val updated = target.copy(redeemed = true)
    _vouchers.value = _vouchers.value.map { if (it.code == target.code) updated else it }
    return Result.success(updated)
  }

  fun revokePartnerApi(apiId: String) {
    _partnerApis.value = _partnerApis.value.map {
      if (it.id == apiId) it.copy(active = false) else it
    }
  }

  fun toggleEmergencySuspension(categoryId: String) {
    _statusNotices.value = _statusNotices.value.map { n ->
      if (n.categoryId == categoryId) {
        val next = if (n.health == ServiceHealth.SUSPENDED) ServiceHealth.OPERATIONAL else ServiceHealth.SUSPENDED
        n.copy(
          health = next,
          message = if (next == ServiceHealth.SUSPENDED) "Temporarily paused by admin safety override." else "Service restored and operational."
        )
      } else n
    }
  }

  fun revokeSession(sessionId: String) {
    _sessions.value = _sessions.value.map {
      if (it.id == sessionId && !it.isCurrent) it.copy(revoked = true) else it
    }
  }

  fun toggleAnalyticsConsent() {
    _analyticsConsent.value = !_analyticsConsent.value
  }

  fun approvePartialRefund(chargebackId: String) {
    _chargebacks.value = _chargebacks.value.map {
      if (it.id == chargebackId) it.copy(status = "REFUND_APPROVED") else it
    }
  }
}
