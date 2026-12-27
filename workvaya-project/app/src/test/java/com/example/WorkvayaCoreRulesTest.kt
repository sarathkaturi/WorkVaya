package com.example

import com.example.data.model.AvailabilityStatus
import com.example.data.model.BookingStatus
import com.example.data.model.RadarFrequency
import com.example.data.model.UserRole
import com.example.data.repository.WorkvayaRepository
import org.junit.Assert.*
import org.junit.Test

/**
 * Automated JVM tests verifying WORKVAYA 2.0 core business rules against WorkvayaRepository.
 */
class WorkvayaCoreRulesTest {

  @Test
  fun duplicateEmailRegistration_isRejected() {
    WorkvayaRepository.logout()
    WorkvayaRepository.registerAccount("Test User 1", "duplicate.test@workvaya.in", "9999911111")
    val result = WorkvayaRepository.registerAccount(
      name = "Duplicate Tester",
      email = "duplicate.test@workvaya.in",
      phone = "9999988888"
    )
    assertTrue("Expected duplicate email registration to fail", result.isFailure)
  }

  @Test
  fun unifiedAccount_hasExactlyThreeAccountTypes_andSwitchesSafely() {
    assertEquals(3, UserRole.entries.size)
    assertEquals(
      setOf(UserRole.CUSTOMER, UserRole.PARTNER, UserRole.PLATFORM_STAFF),
      UserRole.entries.toSet()
    )

    WorkvayaRepository.logout()
    val reg = WorkvayaRepository.registerAccount("Rahul Sharma", "rahul.test@workvaya.in", "9999922222")
    assertTrue(reg.isSuccess)
    val initialId = reg.getOrThrow().id
    assertNotNull(initialId)

    // Unapproved user starts as CUSTOMER and cannot switch to PARTNER until role is granted
    WorkvayaRepository.switchRole(UserRole.PARTNER)
    assertEquals(UserRole.CUSTOMER, WorkvayaRepository.currentUser.value?.activeRole)

    // Once PARTNER role is attached/approved, switching between CUSTOMER and PARTNER preserves the same ID
    WorkvayaRepository.addRoleToCurrentUser(UserRole.PARTNER)
    assertEquals(UserRole.PARTNER, WorkvayaRepository.currentUser.value?.activeRole)
    assertEquals(initialId, WorkvayaRepository.currentUser.value?.id)

    WorkvayaRepository.switchRole(UserRole.CUSTOMER)
    assertEquals(UserRole.CUSTOMER, WorkvayaRepository.currentUser.value?.activeRole)
    WorkvayaRepository.switchRole(UserRole.PARTNER)
    assertEquals(UserRole.PARTNER, WorkvayaRepository.currentUser.value?.activeRole)
    assertEquals(initialId, WorkvayaRepository.currentUser.value?.id)

    // Non-staff user must NOT be able to self-attach PLATFORM_STAFF
    WorkvayaRepository.logout()
    WorkvayaRepository.registerAccount("Priya Verma", "priya.test@workvaya.in", "9999933333")
    WorkvayaRepository.addRoleToCurrentUser(UserRole.PLATFORM_STAFF)
    assertFalse(
      "Public self-attachment of PLATFORM_STAFF must be blocked",
      WorkvayaRepository.currentUser.value?.roles?.contains(UserRole.PLATFORM_STAFF) == true
    )
  }

  @Test
  fun unauthenticatedLocalBooking_neverFabricatesPaymentOrEarnings() {
    WorkvayaRepository.logout()
    val service = com.example.data.model.ServiceListing(
      id="unpublished",title="Test AC",category=com.example.data.model.ServiceCategory.HOME_SERVICES,
      description="",price=450.0,rating=0.0,reviewCount=0,providerId="not-real",
      providerName="Test provider",providerVerified=false,location="Test area"
    )
    assertNull(WorkvayaRepository.createBooking(service,"2027-01-01","10:00","Test address","", "UPI"))
    assertTrue(WorkvayaRepository.bookings.value.isEmpty())
    assertTrue(WorkvayaRepository.earnings.value.isEmpty())
  }

  @Test
  fun duplicateJobApplication_andProposal_arePrevented() {
    WorkvayaRepository.logout()
    WorkvayaRepository.registerAccount("Job Tester", "job.test@workvaya.in", "9999966666")
    val job = WorkvayaRepository.postJob(
      title = "Test Job",
      category = com.example.data.model.JobCategory.TECHNOLOGY,
      description = "Test description",
      skills = listOf("Java"),
      salaryText = "₹25,000/mo",
      paymentType = "Monthly",
      workMode = com.example.data.model.WorkMode.ONSITE,
      workType = com.example.data.model.WorkType.FULL_TIME,
      vacancies = 1,
      isUrgent = false
    )!!

    val firstApply = WorkvayaRepository.applyForJob(job, "First application")
    val secondApply = WorkvayaRepository.applyForJob(job, "Duplicate attempt")
    assertFalse("Second identical application must be rejected", secondApply)
    assertNotNull(firstApply)

    val project = WorkvayaRepository.projects.value.first()

    val firstProposal = WorkvayaRepository.submitProposal(project, "₹15,000", "First proposal")
    val secondProposal = WorkvayaRepository.submitProposal(project, "₹14,000", "Duplicate proposal")
    assertTrue(firstProposal)
    assertFalse("Duplicate proposal for same project must be rejected", secondProposal)
  }

  @Test
  fun availability_ruralMode_andRadarFrequency_updateState() {
    WorkvayaRepository.logout()
    WorkvayaRepository.registerAccount("State Tester", "state.test@workvaya.in", "9999977777")
    WorkvayaRepository.updateAvailabilityStatus(AvailabilityStatus.BUSY)
    assertEquals(AvailabilityStatus.BUSY, WorkvayaRepository.currentUser.value?.availabilityStatus)

    val initialRural = WorkvayaRepository.currentUser.value?.ruralModeEnabled ?: false
    WorkvayaRepository.toggleRuralMode()
    assertEquals(!initialRural, WorkvayaRepository.currentUser.value?.ruralModeEnabled)

    WorkvayaRepository.updateRadarFrequency(RadarFrequency.INSTANT)
    assertEquals(RadarFrequency.INSTANT, WorkvayaRepository.currentUser.value?.radarFrequency)
  }

  @Test
  fun superAppCatalog_has14UniqueCategories_andMatchesIntent() {
    val cats = com.example.data.model.SuperAppCatalog.categories
    assertEquals(14, cats.size)
    assertEquals(14, cats.map { it.id }.toSet().size)
    assertEquals(14, cats.map { it.slug }.toSet().size)
    assertEquals("All 14 categories must have unique photographs", 14, cats.map { it.imageResId }.toSet().size)

    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("Book a bike").any { it.id == "cat_transport" })
    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("Order biryani").any { it.id == "cat_food" })
    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("Find a plumber").any { it.id == "cat_home" })
    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("Send a parcel").any { it.id == "cat_delivery" })
  }

  @Test
  fun mergedSubcategories_resolveIntoExisting14Categories() {
    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("roadside tyre repair").any { it.id == "cat_transport" })
    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("house shifting").any { it.id == "cat_delivery" })
    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("pet grooming laundry").any { it.id == "cat_wellness" })
    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("wedding photography").any { it.id == "cat_events" })
    assertTrue(com.example.data.model.SuperAppCatalog.searchIntent("agriculture tractor").any { it.id == "cat_business" })
  }

  @Test
  fun universalCart_enforcesCompatibility_andComputesGstAndCoupons() {
    com.example.data.model.SuperAppOperations.clearCart()
    val rideCat = com.example.data.model.SuperAppCatalog.byId("cat_transport")!!
    val rideOffer = com.example.data.model.SuperAppCatalog.sampleOffersFor(rideCat).first()
    val rideAdd = com.example.data.model.SuperAppOperations.addToCart(rideOffer, rideCat.workflowType)
    assertTrue("Ride must NOT enter Shopping/Grocery Universal Cart", rideAdd.isFailure)

    val groceryCat = com.example.data.model.SuperAppCatalog.byId("cat_grocery")!!
    val groceryOffer = com.example.data.model.SuperAppCatalog.sampleOffersFor(groceryCat).first()
    val groceryAdd = com.example.data.model.SuperAppOperations.addToCart(groceryOffer, groceryCat.workflowType)
    assertTrue(groceryAdd.isSuccess)

    val couponRes = com.example.data.model.SuperAppOperations.applyCoupon("GROCERY20")
    assertTrue(couponRes.isSuccess)
    val pricing = com.example.data.model.SuperAppOperations.computeCartPricing()
    assertTrue(pricing.gstAmount > 0.0)
    assertTrue(pricing.discount > 0.0)
    assertTrue(pricing.total < pricing.subtotal + pricing.gstAmount + pricing.deliveryFee)
    com.example.data.model.SuperAppOperations.clearCart()
  }

  @Test
  fun idempotencyGuard_andPinServiceability_workSafely() {
    assertTrue(com.example.data.model.SuperAppOperations.isPinServiceable("500081"))
    assertFalse(com.example.data.model.SuperAppOperations.isPinServiceable("99"))

    val key = "test-idem-unique-1"
    val first = com.example.data.model.SuperAppOperations.recordServiceTransaction(
      kind = com.example.data.model.TransactionKind.RIDE,
      title = "Test Auto Ride",
      addressLabel = "Madhapur",
      baseAmount = 100.0,
      workflowType = com.example.data.model.CategoryWorkflowType.RIDE,
      idempotencyKey = key
    )
    val second = com.example.data.model.SuperAppOperations.recordServiceTransaction(
      kind = com.example.data.model.TransactionKind.RIDE,
      title = "Test Auto Ride",
      addressLabel = "Madhapur",
      baseAmount = 100.0,
      workflowType = com.example.data.model.CategoryWorkflowType.RIDE,
      idempotencyKey = key
    )
    assertTrue(first.isSuccess)
    assertTrue("Duplicate idempotency key must be rejected", second.isFailure)

    val txnId = first.getOrThrow().id
    com.example.data.model.SuperAppOperations.requestCancellationOrReturn(txnId, "CANCEL", "Changed plans")
    val updated = com.example.data.model.SuperAppOperations.transactions.value.first { it.id == txnId }
    assertEquals("CANCELLED", updated.status)
    assertEquals("REFUNDED", updated.paymentStatus)
  }

  @Test
  fun inventoryAndFeatureFlags_updateAuditTrail() {
    val before = com.example.data.model.SuperAppOperations.inventory.value.first().stockQty
    com.example.data.model.SuperAppOperations.adjustStock("inv_1", 2)
    assertEquals(before + 2, com.example.data.model.SuperAppOperations.inventory.value.first().stockQty)

    val flagBefore = com.example.data.model.SuperAppOperations.featureFlags.value.first { it.key == "flag_dynamic_surge" }.enabled
    com.example.data.model.SuperAppOperations.toggleFeatureFlag("flag_dynamic_surge")
    assertEquals(!flagBefore, com.example.data.model.SuperAppOperations.featureFlags.value.first { it.key == "flag_dynamic_surge" }.enabled)
    assertTrue(com.example.data.model.SuperAppOperations.auditLogs.value.any { it.action.contains("flag_dynamic_surge") })
  }

  @Test
  fun advancedPlatformRules_plansGroupsQuotesVouchersAndControls() {
    // 1. Multi-service parent plan links separate transactions and tracks progress
    val plan = com.example.data.model.AdvancedPlatformEngine.plans.value.first()
    val beforeCompleted = plan.completedCount
    com.example.data.model.AdvancedPlatformEngine.markPlanItemCompleted(plan.id, "lp_3")
    val afterPlan = com.example.data.model.AdvancedPlatformEngine.plans.value.first { it.id == plan.id }
    assertTrue(afterPlan.completedCount >= beforeCompleted)

    // 2. Group booking equal split calculation
    val grp = com.example.data.model.AdvancedPlatformEngine.groupBookings.value.first()
    assertEquals(3000.0, grp.splitAmountPerPerson, 0.01)

    // 3. Quote acceptance declines competing offer for same request
    com.example.data.model.AdvancedPlatformEngine.acceptQuote("q_1")
    val q1 = com.example.data.model.AdvancedPlatformEngine.quotes.value.first { it.id == "q_1" }
    val q2 = com.example.data.model.AdvancedPlatformEngine.quotes.value.first { it.id == "q_2" }
    assertEquals("ACCEPTED", q1.status)
    assertEquals("DECLINED", q2.status)

    // 4. Recurring pause/resume & voucher single-redemption guard
    com.example.data.model.AdvancedPlatformEngine.updateRecurringStatus("rec_1", "PAUSED")
    assertEquals("PAUSED", com.example.data.model.AdvancedPlatformEngine.recurringPlans.value.first { it.id == "rec_1" }.status)
    assertTrue(com.example.data.model.AdvancedPlatformEngine.redeemVoucher("WVY-GIFT-250").isSuccess)
    assertTrue("Duplicate voucher redemption must fail", com.example.data.model.AdvancedPlatformEngine.redeemVoucher("WVY-GIFT-250").isFailure)

    // 5. Emergency suspension & non-current session revocation
    com.example.data.model.AdvancedPlatformEngine.toggleEmergencySuspension("cat_delivery")
    assertEquals(
      com.example.data.model.ServiceHealth.SUSPENDED,
      com.example.data.model.AdvancedPlatformEngine.statusNotices.value.first { it.categoryId == "cat_delivery" }.health
    )
    com.example.data.model.AdvancedPlatformEngine.revokeSession("ses_2")
    assertTrue(com.example.data.model.AdvancedPlatformEngine.sessions.value.first { it.id == "ses_2" }.revoked)
  }

  @Test
  fun configurableRulesEngine_versionsRules_andHandlesConsentAndPriceChanges() {
    val ruleBefore = com.example.data.model.ConfigurableRulesEngine.businessRules.value.first { it.key == "rule_comm_home" }
    com.example.data.model.ConfigurableRulesEngine.toggleRuleActive("rule_comm_home")
    val ruleAfter = com.example.data.model.ConfigurableRulesEngine.businessRules.value.first { it.key == "rule_comm_home" }
    assertEquals(ruleBefore.version + 1, ruleAfter.version)
    assertEquals(!ruleBefore.active, ruleAfter.active)

    val mktBefore = com.example.data.model.ConfigurableRulesEngine.consents.value.first { it.scope == "MARKETING" }.granted
    com.example.data.model.ConfigurableRulesEngine.toggleConsent("MARKETING")
    assertEquals(!mktBefore, com.example.data.model.ConfigurableRulesEngine.consents.value.first { it.scope == "MARKETING" }.granted)

    com.example.data.model.ConfigurableRulesEngine.respondPriceChange("pc_1", approve = true)
    assertEquals("APPROVED", com.example.data.model.ConfigurableRulesEngine.priceChanges.value.first { it.id == "pc_1" }.status)
  }
}
