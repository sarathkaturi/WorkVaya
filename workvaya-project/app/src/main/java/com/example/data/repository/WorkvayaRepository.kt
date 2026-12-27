package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.firebase.WorkvayaFirestoreRepository
import com.example.data.model.*
import com.example.data.remote.MarketplaceRemote
import com.example.data.remote.MarketplacePublicProfileDto
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.*

/**
 * Centralized reactive repository for the WorkVaya ecosystem.
 * Uses immutable List updates on every mutation so StateFlow always notifies Compose.
 */
object WorkvayaRepository {
  private fun nowStamp(): String =
    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

  private fun todayDate(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

  private val _currentUser = MutableStateFlow<User?>(null)
  val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

  val activeWorkspace: StateFlow<WorkspaceMode> = _currentUser
    .map { it?.activeWorkspace ?: WorkspaceMode.CUSTOMER }
    .stateIn(
      scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
      started = SharingStarted.Eagerly,
      initialValue = WorkspaceMode.CUSTOMER
    )

  @Volatile
  private var hasExplicitWorkspaceSelection = false

  @Volatile
  private var workspacePrefs: SharedPreferences? = null

  private val workspacePersistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun initWorkspaceStorage(context: Context) {
    if (workspacePrefs == null) {
      workspacePrefs = context.applicationContext.getSharedPreferences(
        "workvaya_workspace_prefs",
        Context.MODE_PRIVATE
      )
    }
  }

  private fun persistLocalWorkspace(userKey: String?, mode: WorkspaceMode) {
    val prefs = workspacePrefs ?: return
    val key = userKey?.takeIf { it.isNotBlank() } ?: return
    prefs.edit().putString("ws_$key", mode.key).apply()
  }

  fun readPersistedWorkspace(userKey: String?): WorkspaceMode? {
    val prefs = workspacePrefs ?: return null
    val key = userKey?.takeIf { it.isNotBlank() } ?: return null
    val raw = prefs.getString("ws_$key", null) ?: return null
    return WorkspaceMode.entries.firstOrNull { it.key == raw }
  }

  private fun publishCurrentUser(user: User?) {
    _currentUser.value = user
  }

  private val _isDemoMode = MutableStateFlow(false)
  val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

  private val _contactPrivacy = MutableStateFlow(com.example.data.remote.ContactPrivacyDto())
  val contactPrivacy: StateFlow<com.example.data.remote.ContactPrivacyDto> = _contactPrivacy.asStateFlow()

  private val _users = MutableStateFlow<List<User>>(emptyList())
  val users: StateFlow<List<User>> = _users.asStateFlow()

  private val _jobs = MutableStateFlow<List<JobListing>>(emptyList())
  val jobs: StateFlow<List<JobListing>> = _jobs.asStateFlow()

  private val _applications = MutableStateFlow<List<JobApplication>>(emptyList())
  val applications: StateFlow<List<JobApplication>> = _applications.asStateFlow()

  private val _savedJobIds = MutableStateFlow<Set<String>>(emptySet())
  val savedJobIds: StateFlow<Set<String>> = _savedJobIds.asStateFlow()

  private val _savedServiceIds = MutableStateFlow<Set<String>>(emptySet())
  val savedServiceIds: StateFlow<Set<String>> = _savedServiceIds.asStateFlow()

  private val _listings = MutableStateFlow<List<ServiceListing>>(emptyList())
  val listings: StateFlow<List<ServiceListing>> = _listings.asStateFlow()

  private val _serviceRequirements = MutableStateFlow<List<ServiceRequirement>>(emptyList())
  val serviceRequirements: StateFlow<List<ServiceRequirement>> = _serviceRequirements.asStateFlow()

  private val _bookings = MutableStateFlow<List<Booking>>(emptyList())
  val bookings: StateFlow<List<Booking>> = _bookings.asStateFlow()

  private val _courses = MutableStateFlow<List<CourseItem>>(emptyList())
  val courses: StateFlow<List<CourseItem>> = _courses.asStateFlow()

  private val _attendance = MutableStateFlow<List<AttendanceRecord>>(emptyList())
  val attendance: StateFlow<List<AttendanceRecord>> = _attendance.asStateFlow()

  private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
  val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

  private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
  val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

  private val _emailLogs = MutableStateFlow<List<EmailLog>>(emptyList())
  val emailLogs: StateFlow<List<EmailLog>> = _emailLogs.asStateFlow()

  private val _emailPreferences = MutableStateFlow(EmailPreferences())
  val emailPreferences: StateFlow<EmailPreferences> = _emailPreferences.asStateFlow()

  private val _supportTickets = MutableStateFlow<List<SupportTicket>>(emptyList())
  val supportTickets: StateFlow<List<SupportTicket>> = _supportTickets.asStateFlow()

  private val _reports = MutableStateFlow<List<UserReport>>(emptyList())
  val reports: StateFlow<List<UserReport>> = _reports.asStateFlow()

  private val _earnings = MutableStateFlow<List<EarningRecord>>(emptyList())
  val earnings: StateFlow<List<EarningRecord>> = _earnings.asStateFlow()

  private val _reviews = MutableStateFlow<List<ReviewItem>>(emptyList())
  val reviews: StateFlow<List<ReviewItem>> = _reviews.asStateFlow()

  private val marketScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val marketMutex = Mutex()
  private val _marketplaceError = MutableStateFlow<String?>(null)
  val marketplaceError: StateFlow<String?> = _marketplaceError.asStateFlow()

  private val _isDigitalIdAvailable = MutableStateFlow(false)
  val isDigitalIdAvailable: StateFlow<Boolean> = _isDigitalIdAvailable.asStateFlow()

  init {
    com.example.data.media.WorkvayaMediaManager.onAvatarUploaded = {
      marketScope.launch { refreshMarketplace() }
    }
  }

  private suspend fun <T> marketAction(action: suspend (com.example.data.remote.WorkvayaApiService) -> T): Result<T> {
    return marketMutex.withLock {
      val uid = MarketplaceRemote.uid()
      try {
        val api = MarketplaceRemote.service()
        val result = action(api)
        check(uid != null && uid == MarketplaceRemote.uid() && _currentUser.value != null) { "Account changed. Sign in again." }
        _marketplaceError.value = null
        Result.success(result)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        val message = when (e) {
          is java.io.IOException -> "Connection failed. Check your network and retry."
          is IllegalStateException -> e.message?.take(180) ?: "Please try again."
          else -> "Could not sync the marketplace. Please try again."
        }
        if (uid == MarketplaceRemote.uid() && _currentUser.value != null) _marketplaceError.value = message
        Result.failure(IllegalStateException(message,e))
      }
    }
  }

  suspend fun refreshMarketplace(): Result<Unit> = marketAction { api ->
    val uid = MarketplaceRemote.uid()
    val current = _currentUser.value ?: error("Sign in first.")
    val worker = current.activeWorkspace == WorkspaceMode.WORKER_PROVIDER || current.activeWorkspace == WorkspaceMode.BOTH
    val pendingAvatar = com.example.data.media.WorkvayaMediaManager.attachments.value.firstOrNull {
      it.ownerUserId == current.id &&
        it.purpose == com.example.data.media.MediaPurpose.PROFILE_AVATAR &&
        it.uploadState != com.example.data.media.MediaUploadState.UPLOADED
    }
    if (pendingAvatar != null) {
      com.example.data.media.WorkvayaMediaManager.uploadAttachment(pendingAvatar.id)
    }
    com.example.data.media.WorkvayaMediaManager.restoreRemoteProfilePhoto(current.id)
    val hasUploadedPhoto = com.example.data.media.WorkvayaMediaManager.hasUploadedProfilePhoto(current.id)
    val identity = MarketplaceRemote.checked(api.syncMarketplaceProfile(mapOf<String,Any>(
      "enableProvider" to (worker && current.isWorkerEligible(hasUploadedPhoto)),
      "area" to current.location.publicAreaLabel(),
      "headline" to current.headline.takeUnless { it == "Verified WorkVaya Member" }.orEmpty(),
      "experience" to current.experienceSummary,
      "skills" to current.skills.map { it.name },
      "availability" to current.availabilityStatus.name
    ) + listOfNotNull(
      current.location.latitude?.let { "latitude" to it },
      current.location.longitude?.let { "longitude" to it }
    )))
    val remoteListings = MarketplaceRemote.checked(api.getServices())
    val remoteBookings = MarketplaceRemote.checked(api.getBookings())
    val requirements = MarketplaceRemote.checked(api.getServiceRequirements())
    val alerts = MarketplaceRemote.checked(api.marketplaceNotifications())
    check(uid == MarketplaceRemote.uid() && _currentUser.value?.email == current.email) { "Account changed." }
    val latest = _currentUser.value ?: error("Account changed.")
    val synced = latest.copy(id = identity.id, workVayaId = identity.workVayaId)
    _users.value = _users.value.filterNot { it.id == latest.id || it.id == identity.id || it.email == latest.email } + synced
    _currentUser.value = synced
    _listings.value = remoteListings
    _bookings.value = remoteBookings
    _serviceRequirements.value = requirements
    _notifications.value = alerts.map { AppNotification(it.id,it.title,it.body,it.eventType,it.createdAt,it.isRead,it.orderRef) }
    // Online payments are disabled; do not infer earnings from unpaid bookings.
    _earnings.value = emptyList()
    refreshContactPrivacy()
    refreshDigitalId()
  }

  suspend fun refreshContactPrivacy(): Result<com.example.data.remote.ContactPrivacyDto> =
    runCatching {
      val api = MarketplaceRemote.service()
      val dto = MarketplaceRemote.checked(api.getMyContact())
      _contactPrivacy.value = dto
      val cur = _currentUser.value
      if (cur != null) {
        val updated = cur.copy(
          phone = dto.phone.ifBlank { cur.phone },
          phoneVerified = dto.mobileVerified
        )
        replaceUser(updated)
        publishCurrentUser(updated)
      }
      dto
    }

  suspend fun updateContactPrivacy(
    phone: String? = null,
    bookingContactConsent: Boolean? = null,
    publicQrContactConsent: Boolean? = null
  ): Result<com.example.data.remote.ContactPrivacyDto> =
    marketAction { api ->
      val body = buildMap<String, Any> {
        phone?.let { put("phone", it) }
        bookingContactConsent?.let { put("bookingContactConsent", it) }
        publicQrContactConsent?.let { put("publicQrContactConsent", it) }
      }
      val dto = MarketplaceRemote.checked(api.updateMyContact(body))
      _contactPrivacy.value = dto
      val cur = _currentUser.value
      if (cur != null) {
        val updated = cur.copy(
          phone = dto.phone.ifBlank { cur.phone },
          phoneVerified = dto.mobileVerified
        )
        replaceUser(updated)
        publishCurrentUser(updated)
      }
      dto
    }

  suspend fun getBookingContact(bookingId: String): Result<com.example.data.remote.BookingContactDto> =
    marketAction { api ->
      MarketplaceRemote.checked(api.getBookingContact(bookingId))
    }

  suspend fun requestBooking(service: ServiceListing, date: String, time: String, address: String, requestId: String, notes:String = ""): Result<Booking> {
    val result = marketAction { api ->
      MarketplaceRemote.checked(api.requestMarketplaceBooking(mapOf("serviceId" to service.id, "date" to date,
        "time" to time, "address" to address, "requestId" to requestId, "notes" to notes)))
    }
    if (result.isSuccess) refreshMarketplace()
    return result
  }

  suspend fun publishService(
    title: String,
    price: Double,
    duration: String,
    category: ServiceCategory,
    mediaIds: List<String> = emptyList(), description: String = ""
  ): Result<ServiceListing> {
    val ready = refreshMarketplace()
    if (ready.isFailure) return Result.failure(ready.exceptionOrNull()!!)
    val payload = buildMap<String, Any> {
      put("title", title)
      put("price", price)
      put("estimatedDuration", duration)
      put("description",description.trim())
      put("category", category.name)
      if (mediaIds.isNotEmpty()) put("mediaIds", mediaIds)
    }
    val result = marketAction { api ->
      MarketplaceRemote.checked(api.createService(payload))
    }
    if (result.isSuccess) refreshMarketplace()
    return result
  }

  suspend fun changeRequest(id:String?, body:Map<String,Any>):Result<Unit> {
    if (body["cancel"] != true) {
      val ready=refreshMarketplace()
      if (ready.isFailure) return ready
    }
    return changeMarket { api ->
      if(id==null) MarketplaceRemote.checked(api.postServiceRequirement(body))
      else MarketplaceRemote.checked(api.editRequest(id,body))
    }
  }

  suspend fun sendQuote(id:String, body:Map<String,Any>) = changeMarket {
    MarketplaceRemote.checked(it.respondMarketplaceRequirement(id,body))
  }

  suspend fun withdrawQuote(id:String) = changeMarket { MarketplaceRemote.checked(it.withdrawQuote(id)) }

  suspend fun chooseQuote(
    id: String,
    quoteId: String,
    address: String,
    date: String = "",
    time: String = ""
  ) = changeMarket {
    val body = buildMap<String, String> {
      put("quoteId", quoteId)
      put("address", address)
      if (date.isNotBlank()) put("date", date)
      if (time.isNotBlank()) put("time", time)
    }
    MarketplaceRemote.checked(it.confirmQuote(id, body))
  }

  private suspend fun changeMarket(action:suspend (com.example.data.remote.WorkvayaApiService)->Unit):Result<Unit> {
    val result=marketAction(action)
    if(result.isSuccess) refreshMarketplace()
    return result
  }

  suspend fun loadPublicProfile(id:String): Result<MarketplacePublicProfileDto> =
    marketAction { MarketplaceRemote.checked(it.marketplacePublicProfile(id)) }

  suspend fun refreshDigitalId(): Result<com.example.data.remote.DigitalIdMeDto> =
    runCatching {
      val api = MarketplaceRemote.service()
      val dto = MarketplaceRemote.checked(api.getMyDigitalId())
      val valid = dto.workVayaId.startsWith("WVY-") &&
        dto.publicVerifyToken.isNotBlank() &&
        dto.verificationUrl.startsWith("https://") &&
        !dto.isRevoked
      _isDigitalIdAvailable.value = valid
      val cur = _currentUser.value
      if (cur != null && valid) {
        val updated = cur.copy(
          workVayaId = dto.workVayaId,
          emailVerified = dto.badges.emailVerified,
          phoneVerified = dto.badges.mobileVerified,
          joinedAt = dto.joinedAt.ifBlank { cur.joinedAt },
          publicVerifyToken = dto.publicVerifyToken,
          publicVerifyUrl = dto.verificationUrl,
          publicVerifyRevoked = dto.isRevoked,
          customerPublicOptIn = dto.customerPublicOptIn,
          idVerificationStatus = if (dto.badges.identityVerified) VerificationStatus.VERIFIED else VerificationStatus.NOT_STARTED
        )
        replaceUser(updated)
        publishCurrentUser(updated)
      }
      dto
    }.onFailure {
      _isDigitalIdAvailable.value = false
    }

  suspend fun regenerateDigitalIdToken(): Result<com.example.data.remote.DigitalIdTokenDto> =
    runCatching {
      val api = MarketplaceRemote.service()
      val resp = api.regenerateDigitalIdToken()
      if (resp.code() == 404) {
        error("Digital ID QR regeneration is temporarily unavailable. Please try again later.")
      }
      val dto = MarketplaceRemote.checked(resp)
      val cur = _currentUser.value
      if (cur != null) {
        val updated = cur.copy(
          publicVerifyToken = dto.publicVerifyToken,
          publicVerifyUrl = dto.verificationUrl,
          publicVerifyRevoked = dto.isRevoked
        )
        replaceUser(updated)
        publishCurrentUser(updated)
      }
      dto
    }

  suspend fun revokeDigitalIdToken(): Result<Unit> =
    runCatching {
      val api = MarketplaceRemote.service()
      MarketplaceRemote.checked(api.revokeDigitalIdToken())
      val cur = _currentUser.value
      if (cur != null) {
        val updated = cur.copy(publicVerifyRevoked = true)
        replaceUser(updated)
        publishCurrentUser(updated)
      }
    }

  suspend fun updateDigitalIdPrivacy(optIn: Boolean): Result<Boolean> =
    runCatching {
      val api = MarketplaceRemote.service()
      val res = MarketplaceRemote.checked(api.updateDigitalIdPrivacy(mapOf("customerPublicOptIn" to optIn)))
      val effective = res["customerPublicOptIn"] ?: optIn
      val cur = _currentUser.value
      if (cur != null) {
        val updated = cur.copy(customerPublicOptIn = effective)
        replaceUser(updated)
        publishCurrentUser(updated)
      }
      effective
    }

  // ---------------- Identity & Auth ----------------

  fun loginWithEmail(email: String): Result<User> {
    val normalized = email.trim().lowercase(Locale.ROOT)
    val found = _users.value.find { it.email.lowercase(Locale.ROOT) == normalized }
      ?: return Result.failure(IllegalArgumentException("No WorkVaya account found for this email. Please sign up first."))
    if (found.isSuspended) return Result.failure(IllegalStateException("This account is suspended. Contact WorkVaya Support."))
    _currentUser.value = found
    _isDemoMode.value = false
    logEmail(found.email, "Security Alert: New Sign-In on Android", "Login Security", "DELIVERED")
    pushNotification("New Sign-In", "Signed in to ${found.workVayaId} via Email.", "SECURITY")
    return Result.success(found)
  }

  fun loginWithPhone(phoneDigits: String): Result<User> {
    val normalized = normalizePhone(phoneDigits)
    val existing = _users.value.find { normalizePhone(it.phone) == normalized }
    if (existing != null) {
      val updated = existing.copy(phoneVerified = true)
      replaceUser(updated)
      _currentUser.value = updated
      logEmail(updated.email.ifBlank { updated.phone }, "Security Alert: OTP Login Verified", "OTP Login", "DELIVERED")
      return Result.success(updated)
    }
    // New phone account starts mandatory onboarding (locked dashboard until completed)
    val nextNum = _users.value.size + 1
    val newUser = User(
      id = "u_${System.currentTimeMillis()}",
      workVayaId = "WVY-IN-2026-${nextNum.toString().padStart(4, '0')}",
      name = "",
      email = "",
      phone = normalized,
      roles = emptyList(),
      activeRole = UserRole.CUSTOMER,
      phoneVerified = true,
      onboardingCompleted = false
    )
    _users.value = _users.value + newUser
    _currentUser.value = newUser
    pushNotification("Phone Verified", "Complete your profile to unlock your WorkVaya dashboard.", "VERIFICATION")
    return Result.success(newUser)
  }

  fun loginWithGoogle(
    email: String,
    name: String,
    onboardingCompletedOverride: Boolean? = null,
    preferredRole: UserRole? = null
  ): User {
    val normalized = email.trim().lowercase(Locale.ROOT)
    val existing = _users.value.find { it.email.lowercase(Locale.ROOT) == normalized }
    if (existing != null) {
      val resolvedRole = preferredRole?.takeIf { existing.roles.contains(it) } ?: existing.activeRole
      val linked = existing.copy(
        name = existing.name.ifBlank { name.trim() },
        googleLinked = true,
        emailVerified = true,
        activeRole = resolvedRole,
        onboardingCompleted = onboardingCompletedOverride ?: existing.onboardingCompleted
      )
      replaceUser(linked)
      _currentUser.value = linked
      _isDemoMode.value = false
      logEmail(linked.email, "Google Sign-In Linked to ${linked.workVayaId}", "Account Linking", "DELIVERED")
      return linked
    }
    val nextNum = _users.value.size + 1
    val newUser = User(
      id = "u_${System.currentTimeMillis()}",
      workVayaId = "WVY-IN-2026-${nextNum.toString().padStart(4, '0')}",
      name = name.trim(),
      headline = "",
      email = normalized,
      phone = "",
      roles = listOf(UserRole.CUSTOMER),
      activeRole = UserRole.CUSTOMER,
      location = UserLocation(),
      emailVerified = true,
      phoneVerified = false,
      idVerificationStatus = VerificationStatus.NOT_STARTED,
      rating = 0.0,
      completedJobsCount = 0,
      googleLinked = true,
      onboardingCompleted = onboardingCompletedOverride ?: false
    )
    _users.value = _users.value + newUser
    _currentUser.value = newUser
    _isDemoMode.value = false
    // Clear sample conversations/notifications for real non-demo accounts
    _conversations.value = emptyList()
    _notifications.value = emptyList()
    logEmail(normalized, "Welcome to WorkVaya • Account Created", "Registration", "DELIVERED")
    return newUser
  }

  fun restoreFirebaseUser(
    email: String,
    name: String,
    emailVerified: Boolean,
    googleLinked: Boolean,
    onboardingCompletedOverride: Boolean? = null,
    preferredRole: UserRole? = null
  ): User {
    val normalized = email.trim().lowercase(Locale.ROOT)
    val existing = _users.value.find { it.email.lowercase(Locale.ROOT) == normalized }
    if (existing != null) {
      val resolvedRole = preferredRole?.takeIf { existing.roles.contains(it) } ?: existing.activeRole
      val restored = existing.copy(
        name = existing.name.ifBlank { name.trim() },
        googleLinked = googleLinked,
        emailVerified = emailVerified || existing.emailVerified,
        activeRole = resolvedRole,
        onboardingCompleted = onboardingCompletedOverride ?: existing.onboardingCompleted
      )
      replaceUser(restored)
      _currentUser.value = restored
      _isDemoMode.value = false
      return restored
    }
    val nextNum = _users.value.size + 1
    val newUser = User(
      id = "u_${System.currentTimeMillis()}",
      workVayaId = "WVY-IN-2026-${nextNum.toString().padStart(4, '0')}",
      name = name.trim(),
      headline = "",
      email = normalized,
      phone = "",
      roles = listOf(UserRole.CUSTOMER),
      activeRole = UserRole.CUSTOMER,
      location = UserLocation(),
      emailVerified = emailVerified,
      phoneVerified = false,
      idVerificationStatus = VerificationStatus.NOT_STARTED,
      rating = 0.0,
      completedJobsCount = 0,
      googleLinked = googleLinked,
      onboardingCompleted = onboardingCompletedOverride ?: false
    )
    _users.value = _users.value + newUser
    _currentUser.value = newUser
    _isDemoMode.value = false
    _conversations.value = emptyList()
    _notifications.value = emptyList()
    return newUser
  }

  fun applyBackendSession(
    userId: String,
    workVayaId: String,
    email: String,
    name: String,
    accountType: String,
    partnerCapabilities: List<String>,
    staffProfile: String,
    onboardingCompletedOverride: Boolean? = null,
    googleLinked: Boolean = true
  ): User {
    val serverRole = when (accountType.uppercase(Locale.ROOT)) {
      "PLATFORM_STAFF" -> UserRole.PLATFORM_STAFF
      "PARTNER" -> UserRole.PARTNER
      else -> UserRole.CUSTOMER
    }
    val normalizedEmail = email.trim().lowercase(Locale.ROOT)
    val existing = _users.value.find {
      it.id == userId || (normalizedEmail.isNotBlank() && it.email.lowercase(Locale.ROOT) == normalizedEmail)
    }
    val allowedRoles = when (serverRole) {
      UserRole.PLATFORM_STAFF -> listOf(UserRole.PLATFORM_STAFF, UserRole.PARTNER, UserRole.CUSTOMER)
      UserRole.PARTNER -> listOf(UserRole.PARTNER, UserRole.CUSTOMER)
      UserRole.CUSTOMER -> listOf(UserRole.CUSTOMER)
    }
    val nextUser = (existing ?: User(
      id = userId,
      workVayaId = workVayaId,
      name = name.trim(),
      email = normalizedEmail,
      phone = "",
      location = UserLocation()
    )).copy(
      id = userId,
      workVayaId = workVayaId,
      name = name.trim().ifBlank { existing?.name.orEmpty() },
      email = normalizedEmail.ifBlank { existing?.email.orEmpty() },
      roles = allowedRoles,
      activeRole = serverRole,
      partnerCapabilities = partnerCapabilities,
      staffProfile = staffProfile,
      emailVerified = true,
      googleLinked = googleLinked,
      onboardingCompleted = onboardingCompletedOverride ?: existing?.onboardingCompleted ?: (serverRole != UserRole.CUSTOMER)
    )
    if (existing != null) {
      _users.value = _users.value.map { if (it.id == existing.id) nextUser else it }
    } else {
      _users.value = _users.value + nextUser
      _conversations.value = emptyList()
      _notifications.value = emptyList()
    }
    _currentUser.value = nextUser
    _isDemoMode.value = false
    return nextUser
  }

  fun registerAccount(name: String, email: String, phone: String): Result<User> {
    val normEmail = email.trim().lowercase(Locale.ROOT)
    val normPhone = normalizePhone(phone)
    val duplicate = _users.value.find {
      (normEmail.isNotBlank() && it.email.lowercase(Locale.ROOT) == normEmail) ||
        (normPhone.length >= 10 && normalizePhone(it.phone) == normPhone)
    }
    if (duplicate != null) {
      return Result.failure(IllegalStateException("An account with this email or mobile number already exists."))
    }
    val nextNum = _users.value.size + 1
    val user = User(
      id = "u_${System.currentTimeMillis()}",
      workVayaId = "WVY-IN-2026-${nextNum.toString().padStart(4, '0')}",
      name = name.trim(),
      headline = "",
      email = normEmail,
      phone = normPhone,
      roles = listOf(UserRole.CUSTOMER),
      activeRole = UserRole.CUSTOMER,
      location = UserLocation(),
      phoneVerified = false,
      emailVerified = false,
      idVerificationStatus = VerificationStatus.NOT_STARTED,
      rating = 0.0,
      completedJobsCount = 0,
      onboardingCompleted = false
    )
    _users.value = _users.value + user
    _currentUser.value = user
    _isDemoMode.value = false
    _conversations.value = emptyList()
    _notifications.value = emptyList()
    logEmail(normEmail, "Welcome to WorkVaya • Verify Your Email", "Registration", "DELIVERED")
    return Result.success(user)
  }

  fun markEmailVerified() {
    val current = _currentUser.value ?: return
    val updated = current.copy(emailVerified = true)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun applyAsPartner(businessName: String, category: String, experience: String) {
    val current = _currentUser.value ?: return
    val hasPhoto = com.example.data.media.WorkvayaMediaManager.hasUploadedProfilePhoto(current.id) ||
      !current.profilePhotoUri.isNullOrBlank()
    val eligible = current.isWorkerEligible(hasPhoto)
    val nextAuthorized = if (eligible) {
      (current.authorizedWorkspaces + WorkspaceMode.CUSTOMER.key + WorkspaceMode.WORKER_PROVIDER.key + WorkspaceMode.BOTH.key).distinct()
    } else current.authorizedWorkspaces
    val updated = current.copy(
      companyName = businessName.trim().ifBlank { current.companyName },
      businessCategory = category.trim().ifBlank { current.businessCategory },
      experienceSummary = experience.trim().ifBlank { current.experienceSummary },
      roles = if (eligible) (current.roles + UserRole.PARTNER).distinct() else current.roles,
      activeRole = if (eligible) UserRole.PARTNER else current.activeRole,
      authorizedWorkspaces = nextAuthorized,
      activeWorkspace = if (eligible) WorkspaceMode.WORKER_PROVIDER else current.activeWorkspace,
      partnerApplicationStatus = if (eligible) VerificationStatus.VERIFIED else VerificationStatus.NOT_STARTED
    )
    replaceUser(updated)
    publishCurrentUser(updated)
  }

  fun updateProfileDetails(name: String, phone: String, headline: String, bio: String) {
    val current = _currentUser.value ?: return
    val updated = current.copy(
      name = name.trim().ifBlank { current.name },
      phone = if (phone.isNotBlank()) normalizePhone(phone) else current.phone,
      headline = headline.trim(),
      bio = bio.trim()
    )
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun addServiceArea(area: ServiceArea) {
    val current = _currentUser.value ?: return
    val next = if (area.isPrimary) {
      current.serviceAreas.map { it.copy(isPrimary = false) } + area
    } else {
      current.serviceAreas + area
    }
    val updated = current.copy(serviceAreas = next)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun updateServiceArea(area: ServiceArea) {
    val current = _currentUser.value ?: return
    val next = current.serviceAreas.map { existing ->
      when {
        existing.id == area.id -> area
        area.isPrimary -> existing.copy(isPrimary = false)
        else -> existing
      }
    }
    val updated = current.copy(serviceAreas = next)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun removeServiceArea(areaId: String) {
    val current = _currentUser.value ?: return
    val updated = current.copy(serviceAreas = current.serviceAreas.filterNot { it.id == areaId })
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun rejectBooking(bookingId: String) {
    updateBookingStatus(bookingId, BookingStatus.CANCELLED)
  }

  fun completeOnboarding(
    name: String,
    email: String,
    language: AppLanguage,
    location: UserLocation,
    selectedRoles: List<UserRole>,
    headline: String,
    education: String,
    experience: String,
    expectedSalary: String,
    companyName: String,
    skills: List<String>,
    verifyIdConsent: Boolean
  ) {
    val current = _currentUser.value ?: return
    val roles = if (selectedRoles.isEmpty()) listOf(UserRole.CUSTOMER) else selectedRoles.distinct()
    val skillObjects = skills.filter { it.isNotBlank() }.mapIndexed { idx, s ->
      UserSkill("sk_${System.currentTimeMillis()}_$idx", s.trim(), "General", "Intermediate", 1, false, 0)
    }
    val updated = current.copy(
      name = name.trim().ifBlank { current.name },
      email = email.trim().lowercase(Locale.ROOT).ifBlank { current.email },
      language = language,
      location = location,
      roles = roles,
      activeRole = roles.first(),
      headline = headline.ifBlank { "${roles.first().displayName} • ${location.cityOrVillage}" },
      education = education,
      experienceSummary = experience,
      expectedSalary = expectedSalary,
      companyName = companyName,
      skills = if (skillObjects.isNotEmpty()) skillObjects else current.skills,
      emailVerified = email.isNotBlank() || current.emailVerified,
      idVerificationStatus = if (verifyIdConsent) VerificationStatus.PENDING else current.idVerificationStatus,
      maskedIdRef = if (verifyIdConsent) "DOC-REVIEW-••••${(1000..9999).random()}" else current.maskedIdRef,
      onboardingCompleted = true
    )
    replaceUser(updated)
    _currentUser.value = updated
    logEmail(updated.email.ifBlank { updated.phone }, "Profile Setup Complete • ${updated.workVayaId}", "Onboarding", "DELIVERED")
    if (verifyIdConsent) {
      logEmail("admin@workvaya.in", "Verification Review Requested: ${updated.workVayaId}", "Admin Verification Alert", "DELIVERED")
    }
    pushNotification("Dashboard Unlocked", "Welcome ${updated.name}! Your WorkVaya profile is live.", "VERIFICATION")
  }

  fun switchRole(role: UserRole) {
    val user = _currentUser.value ?: return
    if (user.roles.contains(role)) {
      val nextWorkspace = when (role) {
        UserRole.PARTNER -> WorkspaceMode.WORKER_PROVIDER
        UserRole.CUSTOMER -> WorkspaceMode.CUSTOMER
        UserRole.PLATFORM_STAFF -> user.activeWorkspace
      }
      val updated = user.copy(activeRole = role, activeWorkspace = nextWorkspace)
      replaceUser(updated)
      _currentUser.value = updated
    }
  }

  /**
   * Switches active workspace strictly among already-authorized workspaces without logging out
   * or duplicating accounts. Returns false if the role is not activated yet.
   */
  fun switchWorkspace(mode: WorkspaceMode): Boolean {
    val user = _currentUser.value ?: return false
    if (!user.authorizedWorkspaces.contains(mode.key)) return false
    val mappedRole = when {
      user.roles.contains(UserRole.PLATFORM_STAFF) && user.activeRole == UserRole.PLATFORM_STAFF -> UserRole.PLATFORM_STAFF
      (mode == WorkspaceMode.WORKER_PROVIDER || mode == WorkspaceMode.BOTH) && user.roles.contains(UserRole.PARTNER) -> UserRole.PARTNER
      else -> UserRole.CUSTOMER
    }
    val updated = user.copy(activeWorkspace = mode, activeRole = mappedRole)
    hasExplicitWorkspaceSelection = true
    replaceUser(updated)
    publishCurrentUser(updated)
    persistLocalWorkspace(updated.email.ifBlank { updated.id }, mode)
    return true
  }

  /**
   * Persists the current workspace selection to Firestore on an application-lifetime scope
   * so switching screens never cancels the remote write.
   */
  fun persistWorkspaceSelectionAsync(context: Context) {
    val latest = _currentUser.value ?: return
    persistLocalWorkspace(latest.email.ifBlank { latest.id }, latest.activeWorkspace)
    val appContext = context.applicationContext
    if (runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)) {
      val safeRole = if (latest.activeRole == UserRole.PARTNER) "PARTNER" else "CUSTOMER"
      val activeKey = latest.activeWorkspace.key
      val authorized = latest.authorizedWorkspaces
      workspacePersistScope.launch {
        WorkvayaFirestoreRepository(appContext).updateWorkspaceSelection(
          activeRole = safeRole,
          activeWorkspace = activeKey,
          authorizedWorkspaces = authorized
        )
      }
    }
  }

  /**
   * Activates a workspace role after completing its role-specific onboarding/verification form.
   * Never grants PLATFORM_STAFF or admin privileges.
   */
  fun activateWorkspace(
    mode: WorkspaceMode,
    headline: String = "",
    businessName: String = "",
    category: String = "",
    experience: String = ""
  ) {
    val user = _currentUser.value ?: return
    val nextAuthorized = (user.authorizedWorkspaces + WorkspaceMode.CUSTOMER.key + mode.key).distinct()
    val nextRoles = when (mode) {
      WorkspaceMode.WORKER_PROVIDER, WorkspaceMode.BOTH -> (user.roles + UserRole.PARTNER).distinct()
      else -> user.roles
    }
    val nextRole = when (mode) {
      WorkspaceMode.WORKER_PROVIDER, WorkspaceMode.BOTH -> UserRole.PARTNER
      else -> if (user.activeRole == UserRole.PLATFORM_STAFF) UserRole.PLATFORM_STAFF else UserRole.CUSTOMER
    }
    val nextPartnerStatus = if (mode == WorkspaceMode.WORKER_PROVIDER || mode == WorkspaceMode.BOTH) {
      VerificationStatus.VERIFIED
    } else user.partnerApplicationStatus

    val updated = user.copy(
      roles = nextRoles,
      activeRole = nextRole,
      authorizedWorkspaces = nextAuthorized,
      activeWorkspace = mode,
      headline = headline.trim().ifBlank { user.headline },
      companyName = businessName.trim().ifBlank { user.companyName },
      businessCategory = category.trim().ifBlank { user.businessCategory },
      experienceSummary = experience.trim().ifBlank { user.experienceSummary },
      partnerApplicationStatus = nextPartnerStatus,
      partnerCapabilities = if (mode == WorkspaceMode.WORKER_PROVIDER || mode == WorkspaceMode.BOTH) {
        (user.partnerCapabilities + mode.displayName).distinct()
      } else user.partnerCapabilities
    )
    hasExplicitWorkspaceSelection = true
    replaceUser(updated)
    publishCurrentUser(updated)
    persistLocalWorkspace(updated.email.ifBlank { updated.id }, mode)
    pushNotification(
      title = "${mode.displayName} Activated",
      body = "Switched to ${mode.displayName} mode on ${user.workVayaId}.",
      type = "VERIFICATION",
      statusLabel = "Active"
    )
  }

  fun hydrateWorkspaceAndAreas(
    authorizedWorkspaces: List<String>,
    activeWorkspace: WorkspaceMode,
    serviceAreas: List<ServiceArea>? = null
  ) {
    val user = _currentUser.value ?: return
    val allowedKeys = authorizedWorkspaces.filter { key ->
      WorkspaceMode.entries.any { it.key == key }
    }.ifEmpty { listOf(WorkspaceMode.CUSTOMER.key) }
    val normalizedList = (allowedKeys + WorkspaceMode.CUSTOMER.key).distinct()
    val localSaved = readPersistedWorkspace(user.email.ifBlank { user.id })
    val targetWorkspace = when {
      hasExplicitWorkspaceSelection -> user.activeWorkspace
      localSaved != null && normalizedList.contains(localSaved.key) -> localSaved
      else -> activeWorkspace
    }
    val safeActive = if (normalizedList.contains(targetWorkspace.key)) targetWorkspace else WorkspaceMode.CUSTOMER
    val nextRoles = if (normalizedList.contains(WorkspaceMode.WORKER_PROVIDER.key) || normalizedList.contains(WorkspaceMode.BOTH.key)) {
      (user.roles + UserRole.PARTNER).distinct()
    } else user.roles
    val nextRole = when {
      user.activeRole == UserRole.PLATFORM_STAFF -> UserRole.PLATFORM_STAFF
      (safeActive == WorkspaceMode.WORKER_PROVIDER || safeActive == WorkspaceMode.BOTH) && nextRoles.contains(UserRole.PARTNER) -> UserRole.PARTNER
      else -> UserRole.CUSTOMER
    }
    val updated = user.copy(
      roles = nextRoles,
      activeRole = nextRole,
      authorizedWorkspaces = normalizedList,
      activeWorkspace = safeActive,
      serviceAreas = serviceAreas ?: user.serviceAreas
    )
    replaceUser(updated)
    publishCurrentUser(updated)
  }

  fun addRoleToCurrentUser(role: UserRole) {
    val user = _currentUser.value ?: return
    if (role == UserRole.PLATFORM_STAFF && !user.roles.contains(UserRole.PLATFORM_STAFF)) {
      pushNotification("Restricted Access", "Platform Staff permissions can only be assigned by a Super Admin.", "SECURITY")
      return
    }
    if (!user.roles.contains(role)) {
      val nextAuthorized = if (role == UserRole.PARTNER) {
        (user.authorizedWorkspaces + WorkspaceMode.WORKER_PROVIDER.key).distinct()
      } else user.authorizedWorkspaces
      val nextWorkspace = if (role == UserRole.PARTNER) WorkspaceMode.WORKER_PROVIDER else user.activeWorkspace
      val updated = user.copy(
        roles = user.roles + role,
        activeRole = role,
        authorizedWorkspaces = nextAuthorized,
        activeWorkspace = nextWorkspace
      )
      replaceUser(updated)
      _currentUser.value = updated
      logEmail(user.email.ifBlank { user.phone }, "New Role Attached: ${role.displayName} (${user.workVayaId})", "Role Update", "DELIVERED")
      pushNotification("Role Added", "${role.displayName} is now linked to your WorkVaya ID.", "VERIFICATION")
    }
  }

  fun updateLanguage(language: AppLanguage) {
    val user = _currentUser.value ?: return
    val updated = user.copy(language = language)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun updateLocation(location: UserLocation) {
    val user = _currentUser.value ?: return
    val updated = user.copy(location = location)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun toggleProfileVisibility() {
    val user = _currentUser.value ?: return
    val updated = user.copy(isPublicProfile = !user.isPublicProfile)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun addSkill(name: String, category: String, level: String) {
    val user = _currentUser.value ?: return
    if (name.isBlank()) return
    val newSkill = UserSkill("sk_${System.currentTimeMillis()}", name.trim(), category, level, 1, false, 0)
    val updated = user.copy(skills = user.skills + newSkill)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun addCertificate(title: String, issuer: String, year: String) {
    val user = _currentUser.value ?: return
    if (title.isBlank()) return
    val cert = CertificateItem("cert_${System.currentTimeMillis()}", title.trim(), issuer.ifBlank { "Independent" }, year.ifBlank { "2026" }, false)
    val updated = user.copy(certificates = user.certificates + cert)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun addPortfolioItem(title: String, category: String, description: String) {
    val user = _currentUser.value ?: return
    if (title.isBlank()) return
    val item = PortfolioItem("pf_${System.currentTimeMillis()}", title.trim(), category, description, "Dec 2026")
    val updated = user.copy(portfolio = listOf(item) + user.portfolio)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun updateEmailPreferences(prefs: EmailPreferences) {
    _emailPreferences.value = prefs
  }

  fun updateProfilePhoto(userId: String, photoPath: String?) {
    _users.value = _users.value.map {
      if (it.id == userId) it.copy(profilePhotoUri = photoPath) else it
    }
    _currentUser.value?.let { cur ->
      if (cur.id == userId) {
        _currentUser.value = cur.copy(profilePhotoUri = photoPath)
      }
    }
  }

  fun logout() {
    hasExplicitWorkspaceSelection = false
    _isDigitalIdAvailable.value = false
    _contactPrivacy.value = com.example.data.remote.ContactPrivacyDto()
    com.example.data.media.WorkvayaMediaManager.clearSessionAvatarState()
    publishCurrentUser(null)
    _isDemoMode.value = false
    _users.value = emptyList()
    _listings.value = emptyList()
    _bookings.value = emptyList()
    _serviceRequirements.value = emptyList()
    _earnings.value = emptyList()
    _notifications.value = emptyList()
    _marketplaceError.value = null
  }

  private fun replaceUser(updated: User) {
    _users.value = _users.value.map { if (it.id == updated.id) updated else it }
  }

  private fun normalizePhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
      digits.length == 10 -> "+91$digits"
      digits.startsWith("91") && digits.length == 12 -> "+$digits"
      else -> if (raw.startsWith("+")) raw.trim() else "+$digits"
    }
  }

  // ---------------- Jobs & Applications ----------------

  fun toggleSaveJob(jobId: String) {
    val cur = _savedJobIds.value
    _savedJobIds.value = if (cur.contains(jobId)) cur - jobId else cur + jobId
  }

  fun toggleSaveService(serviceId: String) {
    val cur = _savedServiceIds.value
    _savedServiceIds.value = if (cur.contains(serviceId)) cur - serviceId else cur + serviceId
  }

  fun applyForJob(job: JobListing, coverMessage: String): Boolean {
    val user = _currentUser.value ?: return false
    if (_applications.value.any { it.jobId == job.id && it.applicantId == user.id }) return false
    val app = JobApplication(
      id = "app_${System.currentTimeMillis().toString().takeLast(5)}",
      jobId = job.id,
      jobTitle = job.title,
      employerId = job.employerId,
      employerName = job.employerName,
      applicantId = user.id,
      applicantName = user.name,
      applicantWorkVayaId = user.workVayaId,
      applicantSkills = user.skills.map { it.name },
      coverMessage = coverMessage.ifBlank { "Applied using verified WorkVaya profile." },
      stage = ApplicationStage.APPLIED,
      appliedDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    )
    _applications.value = listOf(app) + _applications.value
    _jobs.value = _jobs.value.map { if (it.id == job.id) it.copy(applicantCount = it.applicantCount + 1) else it }
    logEmail(user.email.ifBlank { user.phone }, "Application Received: ${job.title}", "Job Application", "DELIVERED")
    pushNotification("Application Sent", "Applied to ${job.title} at ${job.employerName}.", "JOB")
    return true
  }

  fun postJob(
    title: String,
    category: JobCategory,
    description: String,
    skills: List<String>,
    salaryText: String,
    paymentType: String,
    workMode: WorkMode,
    workType: WorkType,
    vacancies: Int,
    isUrgent: Boolean
  ): JobListing? {
    val user = _currentUser.value ?: return null
    val job = JobListing(
      id = "j_${System.currentTimeMillis().toString().takeLast(5)}",
      title = title.trim(),
      employerId = user.id,
      employerName = user.companyName.ifBlank { user.name },
      employerVerified = user.businessVerificationStatus == VerificationStatus.VERIFIED,
      category = category,
      description = description.trim(),
      requiredSkills = skills.filter { it.isNotBlank() },
      salaryText = salaryText.trim(),
      salaryAmount = salaryText.filter { it.isDigit() }.toDoubleOrNull() ?: 25000.0,
      paymentType = paymentType,
      location = user.location.shortLabel(),
      distanceKm = 0.8,
      workMode = workMode,
      workType = workType,
      vacancies = vacancies.coerceAtLeast(1),
      isUrgent = isUrgent,
      status = "PUBLISHED",
      postedDate = "Just now",
      applicantCount = 0
    )
    _jobs.value = listOf(job) + _jobs.value
    logEmail(user.email.ifBlank { user.phone }, "Job Published: ${job.title}", "Job Listing", "DELIVERED")
    pushNotification("Job Published", "${job.title} is now live for matching workers.", "JOB")
    return job
  }

  fun updateJobStatus(jobId: String, status: String) {
    _jobs.value = _jobs.value.map { if (it.id == jobId) it.copy(status = status) else it }
  }

  fun updateApplicationStage(appId: String, stage: ApplicationStage, interviewDate: String = "") {
    var targetApp: JobApplication? = null
    _applications.value = _applications.value.map {
      if (it.id == appId) {
        val next = it.copy(stage = stage, interviewDate = interviewDate.ifBlank { it.interviewDate })
        targetApp = next
        next
      } else it
    }
    targetApp?.let {
      logEmail("applicant@workvaya.in", "Application Update: ${it.jobTitle} → ${stage.label}", "Application Status", "DELIVERED")
      pushNotification("Application ${stage.label}", "${it.jobTitle} moved to ${stage.label}.", "JOB")
    }
  }

  // ---------------- Services & Bookings ----------------

  fun addServiceListing(title:String, category:ServiceCategory, description:String, price:Double, pricingType:String, photoPaths:List<String> = emptyList()) {
    _marketplaceError.value = "Use Services to publish a service with its duration."
  }

  @Deprecated("Use requestBooking and display the server result")
  fun createBooking(service:ServiceListing,date:String,time:String,address:String,notes:String,paymentMethod:String="UNPAID",
    isQuotation:Boolean=false,attachmentPaths:List<String> = emptyList()): Booking? {
    _marketplaceError.value = "Open a published service and submit a booking request."
    return null
  }

  fun updateBookingStatus(bookingId:String,status:BookingStatus) {
    marketScope.launch {
      val result=marketAction { api -> MarketplaceRemote.checked(api.updateBookingStatus(bookingId,mapOf("status" to status.name))) }
      if(result.isSuccess) refreshMarketplace()
    }
  }

  fun submitReview(bookingId:String,rating:Int,comment:String) {
    _marketplaceError.value = "Public reviews are not enabled in this beta."
  }

  fun enrollOrProgressCourse(courseId: String) {
    _courses.value = _courses.value.map { c ->
      if (c.id != courseId) c
      else {
        val nextProg = if (!c.isEnrolled) 20 else (c.progressPercent + 40).coerceAtMost(100)
        val cert = nextProg == 100
        if (cert && !c.certificateIssued) {
          addCertificate(c.title, c.instructor, "2026")
          pushNotification("Certificate Earned!", "Completed ${c.title}. Added to Skill Passport.", "VERIFICATION")
        }
        c.copy(isEnrolled = true, progressPercent = nextProg, certificateIssued = cert)
      }
    }
  }

  fun checkInAttendance(jobTitle: String) {
    val user = _currentUser.value ?: return
    val rec = AttendanceRecord(
      id = "att_${System.currentTimeMillis()}",
      userId = user.id,
      jobTitle = jobTitle.ifBlank { "Field Shift" },
      date = todayDate(),
      checkIn = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()),
      checkOut = "Active",
      hoursWorked = 0.0,
      status = "PRESENT"
    )
    _attendance.value = listOf(rec) + _attendance.value
  }

  // ---------------- Chats, Support, Reports, Emails ----------------

  fun sendMessage(
    conversationId: String,
    text: String,
    attachmentType: String? = null,
    attachmentPaths: List<String> = emptyList()
  ) {
    val user = _currentUser.value ?: return
    if (text.isBlank() && attachmentType == null && attachmentPaths.isEmpty()) return
    val effectiveType = attachmentType ?: if (attachmentPaths.isNotEmpty()) "IMAGE" else null
    val msg = ChatMessage(
      id = "m_${System.currentTimeMillis()}",
      senderId = user.id,
      senderName = "You",
      text = text.ifBlank { if (attachmentPaths.size > 1) "Shared ${attachmentPaths.size} photos" else "Shared photo" },
      timestamp = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()),
      isRead = true,
      attachmentType = effectiveType,
      attachmentPaths = attachmentPaths
    )
    _conversations.value = _conversations.value.map { c ->
      if (c.id == conversationId) {
        c.copy(
          messages = c.messages + msg,
          lastMessage = msg.text,
          lastTimestamp = msg.timestamp,
          unreadCount = 0
        )
      } else c
    }
  }

  fun toggleBlockConversation(conversationId: String) {
    _conversations.value = _conversations.value.map {
      if (it.id == conversationId) it.copy(isBlocked = !it.isBlocked) else it
    }
  }

  fun markNotificationRead(id: String) {
    _notifications.value = _notifications.value.map {
      if (it.id == id && !it.isRead) it.copy(isRead = true) else it
    }
  }

  fun toggleNotificationRead(id: String) {
    _notifications.value = _notifications.value.map {
      if (it.id == id) it.copy(isRead = !it.isRead) else it
    }
  }

  fun deleteNotification(id: String) {
    _notifications.value = _notifications.value.filterNot { it.id == id }
  }

  fun markAllNotificationsRead() {
    _notifications.value = _notifications.value.map { it.copy(isRead = true) }
  }

  fun pushNotification(
    title: String,
    body: String,
    type: String,
    referenceId: String? = null,
    amountLabel: String? = null,
    channelLabel: String = "In-app",
    statusLabel: String? = null
  ) {
    _notifications.value = listOf(
      AppNotification(
        id = "n_${System.currentTimeMillis()}",
        title = title,
        body = body,
        type = type,
        timestamp = "Just now",
        isRead = false,
        referenceId = referenceId,
        amountLabel = amountLabel,
        channelLabel = channelLabel,
        statusLabel = statusLabel,
        groupLabel = "Today"
      )
    ) + _notifications.value
  }

  fun createSupportTicket(subject: String, message: String, category: String = "General") {
    val user = _currentUser.value ?: return
    val ticket = SupportTicket(
      id = "t_${System.currentTimeMillis().toString().takeLast(4)}",
      userId = user.id,
      userName = user.name,
      subject = subject.trim(),
      message = message.trim(),
      category = category,
      status = "OPEN",
      createdAt = nowStamp()
    )
    _supportTickets.value = listOf(ticket) + _supportTickets.value
    logEmail(user.email.ifBlank { user.phone }, "Support Ticket #${ticket.id}: $subject", "Support Ticket", "DELIVERED")
  }

  fun resolveTicket(ticketId: String) {
    _supportTickets.value = _supportTickets.value.map {
      if (it.id == ticketId) it.copy(status = "RESOLVED") else it
    }
  }

  fun submitReport(targetType: String, targetId: String, targetTitle: String, reason: String) {
    val user = _currentUser.value ?: return
    val report = UserReport(
      id = "rep_${System.currentTimeMillis().toString().takeLast(4)}",
      targetType = targetType,
      targetId = targetId,
      targetTitle = targetTitle,
      reason = reason,
      reportedBy = user.name,
      status = "OPEN",
      createdAt = nowStamp()
    )
    _reports.value = listOf(report) + _reports.value
    logEmail("admin@workvaya.in", "Safety Report: $targetType • $targetTitle", "Safety Alert", "DELIVERED")
  }

  fun resolveReport(reportId: String) {
    _reports.value = _reports.value.map {
      if (it.id == reportId) it.copy(status = "RESOLVED") else it
    }
  }

  fun logEmail(recipient: String, subject: String, eventType: String, status: String) {
    val log = EmailLog(
      id = "e_${System.currentTimeMillis()}_${(10..99).random()}",
      recipient = recipient,
      subject = subject,
      eventType = eventType,
      status = if (status == "DELIVERED" || status == "SENT") "NOT_SENT" else status,
      timestamp = nowStamp()
    )
    _emailLogs.value = listOf(log) + _emailLogs.value
  }

  fun retryEmail(emailId: String) {
    _emailLogs.value = _emailLogs.value.map {
      if (it.id == emailId) it.copy(status = "NOT_SENT", timestamp = nowStamp()) else it
    }
  }

  // ---------------- Admin Actions ----------------

  fun adminToggleSuspendUser(userId: String) {
    _users.value = _users.value.map {
      if (it.id == userId) it.copy(isSuspended = !it.isSuspended) else it
    }
  }

  fun adminUpdateVerification(userId: String, status: VerificationStatus) {
    _users.value = _users.value.map {
      if (it.id == userId) {
        val next = it.copy(idVerificationStatus = status, businessVerificationStatus = status)
        if (_currentUser.value?.id == userId) _currentUser.value = next
        logEmail(it.email.ifBlank { it.phone }, "Identity Verification Updated: ${status.label}", "Verification", "DELIVERED")
        next
      } else it
    }
  }

  fun adminSettlePendingPayouts() {
    _marketplaceError.value = "Payouts are disabled in Beta-1."
  }

  // ---------------- WORKVAYA 2.0 Extensions ----------------

  private val _projects = MutableStateFlow(
    listOf(
      FreelanceProject(
        id = "prj_1",
        title = "Restaurant Menu & Booking Web App",
        clientName = "SpiceRoute Kitchens",
        category = "Technology",
        budgetText = "₹35,000 - ₹50,000",
        duration = "3 weeks",
        description = "Mobile-first menu, UPI checkout, and table reservation system with multilingual support.",
        requiredSkills = listOf("React", "Node.js", "PostgreSQL"),
        proposalsCount = 7
      ),
      FreelanceProject(
        id = "prj_2",
        title = "3D Architectural Home Elevation",
        clientName = "BuildRight Infra Pvt Ltd",
        category = "Design",
        budgetText = "₹18,000 fixed",
        duration = "10 days",
        description = "Modern elevation renders for a G+2 residential house in Hyderabad.",
        requiredSkills = listOf("AutoCAD", "3D Rendering"),
        proposalsCount = 4
      ),
      FreelanceProject(
        id = "prj_3",
        title = "Python Automation for GST Invoices",
        clientName = "Kaveri Retail Co.",
        category = "Python & Automation",
        budgetText = "₹15,000 fixed",
        duration = "1 week",
        description = "Automate monthly GST invoice reconciliation and PDF exports from CSV data.",
        requiredSkills = listOf("Python", "GST", "Data Processing"),
        proposalsCount = 9
      )
    )
  )
  val projects: StateFlow<List<FreelanceProject>> = _projects.asStateFlow()

  private val _proposals = MutableStateFlow<List<ProjectProposal>>(emptyList())
  val proposals: StateFlow<List<ProjectProposal>> = _proposals.asStateFlow()

  fun updateAvailabilityStatus(status: AvailabilityStatus) {
    val user = _currentUser.value ?: return
    val updated = user.copy(availabilityStatus = status)
    replaceUser(updated)
    _currentUser.value = updated
    pushNotification("Availability Updated", "Your live status is now ${status.label}.", "VERIFICATION")
  }

  fun toggleRuralMode() {
    val user = _currentUser.value ?: return
    val updated = user.copy(ruralModeEnabled = !user.ruralModeEnabled)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun updateRadarFrequency(freq: RadarFrequency) {
    val user = _currentUser.value ?: return
    val updated = user.copy(radarFrequency = freq)
    replaceUser(updated)
    _currentUser.value = updated
  }

  fun rebookService(previous: Booking): Booking? {
    val svc = _listings.value.find { it.id == previous.serviceId } ?: return null
    return createBooking(
      service = svc,
      date = todayDate(),
      time = "04:00 PM",
      address = previous.address,
      notes = "One-Tap Rebooking from #${previous.id}",
      paymentMethod = previous.paymentMethod,
      isQuotation = false
    )
  }

  fun submitProposal(project: FreelanceProject, bidAmount: String, message: String): Boolean {
    val user = _currentUser.value ?: return false
    if (_proposals.value.any { it.projectId == project.id && it.freelancerId == user.id }) return false
    val proposal = ProjectProposal(
      id = "prop_${System.currentTimeMillis().toString().takeLast(5)}",
      projectId = project.id,
      projectTitle = project.title,
      freelancerId = user.id,
      freelancerName = user.name,
      bidAmount = bidAmount.ifBlank { project.budgetText },
      message = message.ifBlank { "Ready to deliver with verified WorkVaya profile." },
      submittedAt = nowStamp()
    )
    _proposals.value = listOf(proposal) + _proposals.value
    _projects.value = _projects.value.map {
      if (it.id == project.id) it.copy(proposalsCount = it.proposalsCount + 1) else it
    }
    logEmail(user.email.ifBlank { user.phone }, "Proposal Submitted: ${project.title}", "Project Proposal", "DELIVERED")
    pushNotification("Proposal Sent", "Sent to ${project.clientName} for ${project.title}.", "JOB")
    return true
  }

  fun addSimplifiedServiceListing(title:String,price:Double,duration:String) {
    marketScope.launch { publishService(title,price,duration,ServiceCategory.OTHER) }
  }
  fun postServiceRequirement(serviceRequired:String,expectedBudget:Double,preferredDate:String,preferredTime:String,location:String,additionalDetails:String):ServiceRequirement? {
    _marketplaceError.value = "Open Services Needed to post a requirement."
    return null
  }
}
