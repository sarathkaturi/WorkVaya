package com.example.data.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * WORKVAYA Final System Completeness Engine:
 * - Configurable Service Engine (forms, pricing models, cancellation rules per category)
 * - Versioned Business Rules Engine (no code rewrites for policy tweaks)
 * - Granular Consent Management (location, marketing, comms, sensitive data)
 * - Document Expiry & Renewal Reminders
 * - Saved Incomplete Drafts, Price-Change Approval, Provider Replacement
 * - Transaction Reconciliation & Continuity/Backup Health
 */

data class ServiceConfig(
  val categoryId: String,
  val pricingModels: List<String>, // Fixed, Hourly, Per-KM, RFQ, Subscription, B2B
  val requiresQuoteApproval: Boolean,
  val allowsBlackoutWindow: Boolean,
  val active: Boolean = true
)

data class BusinessRule(
  val key: String,
  val label: String,
  val categoryScope: String,
  val value: String,
  val version: Int = 1,
  val active: Boolean = true
)

data class ConsentRecord(
  val scope: String, // LOCATION, MARKETING, COMMUNICATION, SENSITIVE_DATA
  val label: String,
  val granted: Boolean
)

data class DocumentRenewalItem(
  val id: String,
  val title: String,
  val expiresOn: String,
  val status: String // VALID, EXPIRING_SOON, EXPIRED
)

data class ReconciliationRow(
  val id: String,
  val transactionRef: String,
  val gatewayRef: String,
  val status: String // MATCHED, MISMATCH, PENDING_WEBHOOK
)

data class BackupHealthInfo(
  val lastBackup: String,
  val recoveryObjectiveRto: String,
  val recoveryPointRpo: String,
  val status: String
)

data class PriceChangeApproval(
  val id: String,
  val bookingRef: String,
  val originalAmount: Double,
  val proposedAmount: Double,
  val reason: String,
  val status: String // PENDING, APPROVED, REJECTED
)

object ConfigurableRulesEngine {

  val serviceConfigs: List<ServiceConfig> = listOf(
    ServiceConfig("cat_transport", listOf("Instant", "Scheduled", "Per-KM", "Fixed"), requiresQuoteApproval = false, allowsBlackoutWindow = true),
    ServiceConfig("cat_food", listOf("Fixed", "Scheduled", "Group"), requiresQuoteApproval = false, allowsBlackoutWindow = true),
    ServiceConfig("cat_grocery", listOf("Fixed", "Scheduled", "Subscription"), requiresQuoteApproval = false, allowsBlackoutWindow = true),
    ServiceConfig("cat_home", listOf("Fixed", "Hourly", "RFQ"), requiresQuoteApproval = true, allowsBlackoutWindow = true),
    ServiceConfig("cat_freelance", listOf("Fixed", "Hourly", "Milestone", "RFQ"), requiresQuoteApproval = true, allowsBlackoutWindow = false),
    ServiceConfig("cat_business", listOf("RFQ", "B2B Bulk", "Contract"), requiresQuoteApproval = true, allowsBlackoutWindow = true)
  )

  private val _businessRules = MutableStateFlow(
    listOf(
      BusinessRule("rule_comm_home", "Platform Commission • Home Services", "cat_home", "10%", version = 2, active = true),
      BusinessRule("rule_gst_grocery", "GST Rate • Grocery Essentials", "cat_grocery", "5%", version = 1, active = true),
      BusinessRule("rule_cancel_ride", "Free Cancel Window • Rides", "cat_transport", "2 mins after match", version = 3, active = true),
      BusinessRule("rule_refund_limit", "Auto-Refund Ceiling • Support", "All", "₹500", version = 1, active = true)
    )
  )
  val businessRules: StateFlow<List<BusinessRule>> = _businessRules.asStateFlow()

  private val _consents = MutableStateFlow(
    listOf(
      ConsentRecord("LOCATION", "Live location sharing during active rides/deliveries", granted = true),
      ConsentRecord("COMMUNICATION", "Transactional email, SMS & booking updates", granted = true),
      ConsentRecord("MARKETING", "Promotional offers & seasonal discounts", granted = false),
      ConsentRecord("SENSITIVE_DATA", "Explicit consent for eligible healthcare attachments", granted = false)
    )
  )
  val consents: StateFlow<List<ConsentRecord>> = _consents.asStateFlow()

  private val _documents = MutableStateFlow(
    listOf(
      DocumentRenewalItem("doc_1", "Commercial Driver Licence", "14 Jan 2027", "EXPIRING_SOON"),
      DocumentRenewalItem("doc_2", "FSSAI Kitchen Hygiene Certificate", "30 Aug 2027", "VALID")
    )
  )
  val documents: StateFlow<List<DocumentRenewalItem>> = _documents.asStateFlow()

  private val _reconciliations = MutableStateFlow(
    listOf(
      ReconciliationRow("rec_1", "TXN-WVY-9001", "pay_rzp_mock_9001", "MATCHED"),
      ReconciliationRow("rec_2", "TXN-WVY-9002", "pay_rzp_mock_9002", "MATCHED"),
      ReconciliationRow("rec_3", "TXN-WVY-8841", "awaiting_webhook", "PENDING_WEBHOOK")
    )
  )
  val reconciliations: StateFlow<List<ReconciliationRow>> = _reconciliations.asStateFlow()

  private val _backupHealth = MutableStateFlow(
    BackupHealthInfo("Drill pending external PostgreSQL host", "RTO: 30 mins (target)", "RPO: 5 mins (target)", "SIMULATED_SANDBOX")
  )
  val backupHealth: StateFlow<BackupHealthInfo> = _backupHealth.asStateFlow()

  private val _priceChanges = MutableStateFlow(
    listOf(
      PriceChangeApproval("pc_1", "TXN-HM-304", 899.0, 1299.0, "Extra copper pipe fitting needed during AC mount", "PENDING")
    )
  )
  val priceChanges: StateFlow<List<PriceChangeApproval>> = _priceChanges.asStateFlow()

  fun toggleRuleActive(key: String) {
    _businessRules.value = _businessRules.value.map {
      if (it.key == key) it.copy(active = !it.active, version = it.version + 1) else it
    }
  }

  fun toggleConsent(scope: String) {
    _consents.value = _consents.value.map {
      if (it.scope == scope) it.copy(granted = !it.granted) else it
    }
  }

  fun respondPriceChange(id: String, approve: Boolean) {
    _priceChanges.value = _priceChanges.value.map {
      if (it.id == id) it.copy(status = if (approve) "APPROVED" else "REJECTED") else it
    }
  }
}
