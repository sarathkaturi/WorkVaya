package com.example.data.model

/**
 * Unified WorkVaya account types — STRICTLY 3 main account types.
 * One person = one WorkVaya ID = approved Partner capabilities & Staff RBAC profiles without duplicate accounts.
 */
enum class UserRole(val displayName: String, val shortLabel: String, val description: String) {
  CUSTOMER("Customer", "Customer", "Order, book, buy, travel, learn, find jobs, and manage appointments."),
  PARTNER("Partner", "Partner", "Offer approved services, rides, food, retail, jobs, or freelance work."),
  PLATFORM_STAFF("Platform Staff", "Staff", "Restricted personnel managing ops, support, finance, moderation, and security.")
}

/**
 * Switchable workspace modes shown in the compact top-right role selector.
 * Maps securely onto underlying RBAC roles without granting unauthorized privileges.
 */
enum class WorkspaceMode(
  val key: String,
  val displayName: String,
  val shortLabel: String,
  val description: String
) {
  CUSTOMER(
    "CUSTOMER",
    "Customer",
    "Customer",
    "Discover local services, book appointments, and manage orders."
  ),
  WORKER_PROVIDER(
    "WORKER_PROVIDER",
    "Worker / Service Provider",
    "Worker / Provider",
    "Offer services, receive booking requests, find work, and manage earnings."
  ),
  BOTH(
    "BOTH",
    "Both",
    "Both",
    "Access customer and service provider functionality through one account."
  );

  companion object {
    fun fromKey(raw: String?): WorkspaceMode =
      entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: CUSTOMER
  }
}

enum class VerificationStatus(val label: String) {
  NOT_STARTED("Not Started"),
  PENDING("Pending Review"),
  VERIFIED("Verified"),
  REJECTED("Action Needed")
}

enum class AvailabilityStatus(val label: String) {
  AVAILABLE_NOW("Available"),
  BUSY("Busy"),
  AVAILABLE_LATER("Available Later"),
  OFFLINE("Offline"),
  NOT_ACCEPTING("Not Accepting");

  companion object {
    val providerOptions: List<AvailabilityStatus> = listOf(AVAILABLE_NOW, BUSY, OFFLINE)
  }
}

enum class RadarFrequency(val label: String) {
  INSTANT("Instant"),
  DAILY("Daily Digest"),
  WEEKLY("Weekly"),
  OFF("Off")
}

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
  EN("en", "English", "English"),
  TE("te", "Telugu", "తెలుగు"),
  HI("hi", "Hindi", "हिन्दी"),
  TA("ta", "Tamil", "தமிழ்"),
  KN("kn", "Kannada", "ಕನ್ನಡ"),
  ML("ml", "Malayalam", "മലയാളം"),
  BN("bn", "Bengali", "বাংলা"),
  MR("mr", "Marathi", "मराठी"),
  GU("gu", "Gujarati", "ગુજરાતી"),
  PA("pa", "Punjabi", "ਪੰਜਾਬੀ"),
  OR("or", "Odia", "ଓଡ଼ିଆ"),
  AS("as", "Assamese", "অসমীয়া"),
  UR("ur", "Urdu", "اردو")
}

data class UserLocation(
  val country: String = "India",
  val state: String = "",
  val district: String = "",
  val cityOrVillage: String = "",
  val mandalOrTaluk: String = "",
  val pinCode: String = "",
  val stateCode: String = "",
  val districtCode: String = "",
  val subDistrictCode: String = "",
  val postOffice: String = "",
  val landmark: String = "",
  val detailedAddress: String = "",
  val latitude: Double? = null,
  val longitude: Double? = null,
  val isConfirmed: Boolean = false
) {
  val isSet: Boolean get() = cityOrVillage.isNotBlank() || state.isNotBlank()
  fun shortLabel(): String = when {
    cityOrVillage.isNotBlank() && district.isNotBlank() -> "$cityOrVillage, $district"
    cityOrVillage.isNotBlank() && state.isNotBlank() -> "$cityOrVillage, $state"
    cityOrVillage.isNotBlank() -> cityOrVillage
    district.isNotBlank() && state.isNotBlank() -> "$district, $state"
    state.isNotBlank() -> state
    else -> "Select location"
  }
  fun publicAreaLabel(): String = listOf(cityOrVillage, mandalOrTaluk, district, state, pinCode)
    .filter { it.isNotBlank() }
    .distinct()
    .joinToString(", ")
  fun fullLabel(): String = listOf(detailedAddress, landmark, cityOrVillage, postOffice, mandalOrTaluk, district, state, pinCode, country)
    .filter { it.isNotBlank() }
    .distinct()
    .joinToString(", ")
}

data class ServiceArea(
  val id: String,
  val label: String,
  val latitude: Double,
  val longitude: Double,
  val radiusKm: Int = 10,
  val isPrimary: Boolean = false
)

data class UserSkill(
  val id: String,
  val name: String,
  val category: String,
  val level: String = "Intermediate", // Beginner, Intermediate, Expert
  val yearsExperience: Int = 1,
  val isVerified: Boolean = false,
  val endorsements: Int = 0
)

data class CertificateItem(
  val id: String,
  val title: String,
  val issuer: String,
  val year: String,
  val isVerified: Boolean = false
)

data class PortfolioItem(
  val id: String,
  val title: String,
  val category: String,
  val description: String,
  val date: String
)

data class User(
  val id: String,
  val workVayaId: String,
  val name: String,
  val headline: String = "Verified WorkVaya Member",
  val email: String,
  val phone: String,
  val roles: List<UserRole> = listOf(UserRole.CUSTOMER),
  val activeRole: UserRole = UserRole.CUSTOMER,
  val language: AppLanguage = AppLanguage.EN,
  val location: UserLocation = UserLocation(),
  val dateOfBirth: String = "",
  val gender: String = "",
  val education: String = "",
  val experienceSummary: String = "",
  val expectedSalary: String = "",
  val availability: String = "Full-time",
  val companyName: String = "",
  val businessCategory: String = "",
  val phoneVerified: Boolean = false,
  val emailVerified: Boolean = false,
  val idVerificationStatus: VerificationStatus = VerificationStatus.NOT_STARTED,
  val businessVerificationStatus: VerificationStatus = VerificationStatus.NOT_STARTED,
  val maskedIdRef: String = "", // Never expose raw Aadhaar/ID numbers
  val googleLinked: Boolean = false,
  val onboardingCompleted: Boolean = false,
  val isPublicProfile: Boolean = true,
  val isSuspended: Boolean = false,
  val skills: List<UserSkill> = emptyList(),
  val certificates: List<CertificateItem> = emptyList(),
  val portfolio: List<PortfolioItem> = emptyList(),
  val rating: Double = 0.0,
  val completedJobsCount: Int = 0,
  val referralCode: String = "WVY2026",
  val referralCount: Int = 0,
  val bio: String = "",
  val availabilityStatus: AvailabilityStatus = AvailabilityStatus.AVAILABLE_NOW,
  val ruralModeEnabled: Boolean = false,
  val radarFrequency: RadarFrequency = RadarFrequency.INSTANT,
  val approvedServiceCategories: List<ServiceCategory> = emptyList(),
  val partnerCapabilities: List<String> = emptyList(), // e.g., Service Provider, Employer, Freelancer, Driver, Store
  val partnerApplicationStatus: VerificationStatus = VerificationStatus.NOT_STARTED,
  val employerVerificationStatus: VerificationStatus = VerificationStatus.NOT_STARTED,
  val authorizedWorkspaces: List<String> = listOf(WorkspaceMode.CUSTOMER.key),
  val activeWorkspace: WorkspaceMode = WorkspaceMode.CUSTOMER,
  val staffProfile: String = "", // e.g., Super Admin, Operations, Finance, Support, Moderation
  val profilePhotoUri: String? = null,
  val serviceAreas: List<ServiceArea> = emptyList(),
  val joinedAt: String = "",
  val publicVerifyToken: String = "",
  val publicVerifyUrl: String = "",
  val publicVerifyRevoked: Boolean = false,
  val customerPublicOptIn: Boolean = false
) {
  val isVerified: Boolean
    get() = idVerificationStatus == VerificationStatus.VERIFIED

  fun isIdentityVerified(): Boolean = idVerificationStatus == VerificationStatus.VERIFIED

  fun isAccountActive(): Boolean = emailVerified && !isSuspended

  fun isProfileCompleted(hasProfilePhoto: Boolean = !profilePhotoUri.isNullOrBlank()): Boolean {
    val hasName = name.trim().length >= 2
    val hasLocation = location.isConfirmed && location.state.isNotBlank() && location.cityOrVillage.isNotBlank()
    val isWorker = activeWorkspace == WorkspaceMode.WORKER_PROVIDER ||
      activeWorkspace == WorkspaceMode.BOTH ||
      roles.contains(UserRole.PARTNER)
    return if (!isWorker) {
      emailVerified && hasName && hasLocation
    } else {
      emailVerified && hasName && hasProfilePhoto && hasLocation && skills.isNotEmpty()
    }
  }

  fun missingWorkerRequirements(hasProfilePhoto: Boolean = !profilePhotoUri.isNullOrBlank()): List<String> = buildList {
    if (!emailVerified) add("Verified email")
    if (name.trim().length < 2) add("Full name")
    if (!hasProfilePhoto) add("Public profile photograph")
    if (!location.isConfirmed || location.publicAreaLabel().isBlank()) add("Service location")
    if (skills.isEmpty()) add("At least one skill")
  }

  fun isWorkerEligible(hasProfilePhoto: Boolean = !profilePhotoUri.isNullOrBlank()): Boolean =
    missingWorkerRequirements(hasProfilePhoto).isEmpty()

  val profileCompletionPercent: Int
    get() {
      var score = 0
      if (name.isNotBlank()) score += 15
      if (phone.isNotBlank() && phoneVerified) score += 15
      if (location.state.isNotBlank() && location.cityOrVillage.isNotBlank()) score += 15
      if (roles.isNotEmpty()) score += 15
      if (email.isNotBlank() && emailVerified) score += 10
      if (idVerificationStatus == VerificationStatus.VERIFIED || businessVerificationStatus == VerificationStatus.VERIFIED) score += 10
      if (skills.isNotEmpty() || companyName.isNotBlank() || roles.contains(UserRole.CUSTOMER)) score += 10
      if (bio.isNotBlank() || experienceSummary.isNotBlank() || headline.isNotBlank()) score += 10
      return score.coerceIn(0, 100)
    }
}

enum class JobCategory(val displayName: String) {
  CONSTRUCTION("Construction"),
  ELECTRICAL("Electrical"),
  PLUMBING("Plumbing"),
  TRANSPORTATION("Transportation"),
  AGRICULTURE("Agriculture"),
  HOSPITALITY("Hospitality"),
  RETAIL("Retail"),
  MANUFACTURING("Manufacturing"),
  OFFICE("Office & Admin"),
  TECHNOLOGY("Technology"),
  EDUCATION("Education"),
  HEALTHCARE("Healthcare"),
  DOMESTIC("Domestic Services"),
  FREELANCE("Freelance & Digital")
}

enum class WorkType(val label: String) {
  FULL_TIME("Full-time"),
  PART_TIME("Part-time"),
  DAILY_WAGE("Daily Wage"),
  CONTRACT("Contract"),
  FREELANCE("Freelance")
}

enum class WorkMode(val label: String) {
  ONSITE("Onsite"),
  REMOTE("Remote"),
  HYBRID("Hybrid")
}

data class JobListing(
  val id: String,
  val title: String,
  val employerId: String,
  val employerName: String,
  val employerVerified: Boolean = true,
  val category: JobCategory,
  val description: String,
  val requiredSkills: List<String>,
  val salaryText: String,
  val salaryAmount: Double,
  val paymentType: String, // Monthly, Daily, Hourly, Project
  val location: String,
  val distanceKm: Double = 3.2,
  val workMode: WorkMode = WorkMode.ONSITE,
  val workType: WorkType = WorkType.FULL_TIME,
  val workingHours: String = "9 AM - 6 PM",
  val vacancies: Int = 1,
  val experienceRequired: String = "0-2 years",
  val deadline: String = "2027-01-15",
  val isUrgent: Boolean = false,
  val status: String = "PUBLISHED", // PUBLISHED, PAUSED, CLOSED, FLAGGED
  val postedDate: String = "2 days ago",
  val applicantCount: Int = 0
)

enum class ApplicationStage(val label: String) {
  APPLIED("Applied"),
  UNDER_REVIEW("Under Review"),
  SHORTLISTED("Shortlisted"),
  INTERVIEW_SCHEDULED("Interview Scheduled"),
  OFFER_SENT("Offer Sent"),
  HIRED("Hired"),
  COMPLETED("Completed / Closed");

  fun toCustomerStage(): SimplifiedApplicationStage = when (this) {
    APPLIED, UNDER_REVIEW -> SimplifiedApplicationStage.APPLIED
    SHORTLISTED -> SimplifiedApplicationStage.SHORTLISTED
    INTERVIEW_SCHEDULED -> SimplifiedApplicationStage.INTERVIEW
    OFFER_SENT, HIRED, COMPLETED -> SimplifiedApplicationStage.SELECTED
  }
}

enum class SimplifiedApplicationStage(val label: String) {
  APPLIED("Applied"),
  SHORTLISTED("Shortlisted"),
  INTERVIEW("Interview"),
  SELECTED("Selected"),
  REJECTED("Rejected")
}

data class JobApplication(
  val id: String,
  val jobId: String,
  val jobTitle: String,
  val employerId: String,
  val employerName: String,
  val applicantId: String,
  val applicantName: String,
  val applicantWorkVayaId: String,
  val applicantSkills: List<String>,
  val coverMessage: String,
  val stage: ApplicationStage = ApplicationStage.APPLIED,
  val interviewDate: String = "",
  val appliedDate: String
)

enum class ServiceCategory(val displayName: String) {
  HOME_SERVICES("Home Services"),
  ELECTRICAL_REPAIR("Electrician"),
  PLUMBING_REPAIR("Plumber"),
  CARPENTRY("Carpenter"),
  PAINTING("Painter"),
  AC_APPLIANCE("AC & Appliance"),
  TRANSPORTATION("Transport & Delivery"),
  CLEANING("Cleaning & Pest"),
  MECHANIC("Mechanic & Vehicle"),
  PHOTOGRAPHY("Photography & Events"),
  COMPUTER_REPAIR("Computer Repair"),
  PROFESSIONAL("Professional & Freelance"),
  EDUCATION("Tutoring & Training"),
  HEALTH_WELLNESS("Health & Wellness"),
  OTHER("Other Local Services")
}

data class ServiceListing(
  val id: String,
  val title: String,
  val category: ServiceCategory,
  val description: String,
  val price: Double,
  val pricingType: String = "Fixed", // Fixed, Hourly, Starting at
  val rating: Double,
  val reviewCount: Int,
  val providerId: String,
  val providerName: String,
  val providerVerified: Boolean = true,
  val location: String,
  val distanceKm: Double = 2.5,
  val estimatedDuration: String = "60-90 mins",
  val isApproved: Boolean = true,
  val photoPaths: List<String> = emptyList(),
  val availability: String = "UNKNOWN",
  val avatarUrl: String? = null
)

enum class BookingStatus(val label: String) {
  REQUESTED("Requested"),
  ACCEPTED("Accepted"),
  SCHEDULED("Scheduled"),
  PROVIDER_ARRIVING("Provider Arriving"),
  IN_PROGRESS("In Progress"),
  COMPLETED("Completed"),
  REVIEWED("Reviewed"),
  CANCELLED("Cancelled"),
  REFUNDED("Refunded")
}

data class Booking(
  val id: String,
  val serviceId: String,
  val serviceTitle: String,
  val customerId: String,
  val customerName: String,
  val providerId: String,
  val providerName: String,
  val amount: Double,
  val status: BookingStatus,
  val date: String,
  val time: String,
  val address: String,
  val notes: String = "",
  val paymentId: String = "",
  val paymentMethod: String = "UPI",
  val invoiceNumber: String = "",
  val reviewRating: Int? = null,
  val reviewText: String = "",
  val isQuotationRequest: Boolean = false,
  val attachmentPaths: List<String> = emptyList()
)

data class CourseItem(
  val id: String,
  val title: String,
  val category: String,
  val instructor: String,
  val duration: String,
  val lessonsCount: Int,
  val price: Double, // 0.0 for free
  val rating: Double,
  val progressPercent: Int = 0,
  val isEnrolled: Boolean = false,
  val certificateIssued: Boolean = false
)

data class AttendanceRecord(
  val id: String,
  val userId: String,
  val jobTitle: String,
  val date: String,
  val checkIn: String,
  val checkOut: String,
  val hoursWorked: Double,
  val status: String // PRESENT, APPROVED, PENDING
)

data class ChatMessage(
  val id: String,
  val senderId: String,
  val senderName: String,
  val text: String,
  val timestamp: String,
  val isRead: Boolean = true,
  val attachmentType: String? = null, // IMAGE, DOC, VOICE
  val attachmentPaths: List<String> = emptyList()
)

data class Conversation(
  val id: String,
  val peerName: String,
  val peerRole: String,
  val contextTitle: String,
  val lastMessage: String,
  val lastTimestamp: String,
  val unreadCount: Int = 0,
  val isOnline: Boolean = true,
  val isBlocked: Boolean = false,
  val messages: List<ChatMessage> = emptyList()
)

data class AppNotification(
  val id: String,
  val title: String,
  val body: String,
  val type: String, // ORDER, BOOKING, SERVICE, PAYMENT, JOB, VERIFICATION, CHAT, SECURITY
  val timestamp: String,
  val isRead: Boolean = false,
  val referenceId: String? = null,
  val amountLabel: String? = null,
  val channelLabel: String = "In-app",
  val statusLabel: String? = null,
  val groupLabel: String = "Today"
)

data class EmailLog(
  val id: String,
  val recipient: String,
  val subject: String,
  val eventType: String,
  val status: String, // QUEUED, SENT, DELIVERED, FAILED, BOUNCED
  val timestamp: String
)

data class EmailPreferences(
  val bookingEmails: Boolean = true,
  val paymentEmails: Boolean = true,
  val serviceUpdates: Boolean = true,
  val promotionalEmails: Boolean = false,
  val newsletterEmails: Boolean = false
)

data class SupportTicket(
  val id: String,
  val userId: String,
  val userName: String,
  val subject: String,
  val message: String,
  val category: String = "General",
  val status: String = "OPEN", // OPEN, IN_PROGRESS, RESOLVED
  val createdAt: String
)

data class UserReport(
  val id: String,
  val targetType: String, // USER, JOB, SERVICE, REVIEW
  val targetId: String,
  val targetTitle: String,
  val reason: String,
  val reportedBy: String,
  val status: String = "OPEN", // OPEN, REVIEWED, RESOLVED
  val createdAt: String
)

data class EarningRecord(
  val id: String,
  val providerId: String,
  val referenceId: String,
  val title: String,
  val grossAmount: Double,
  val commission: Double,
  val netPayout: Double,
  val status: String, // SETTLED, PENDING, REFUNDED
  val date: String
)

data class ReviewItem(
  val id: String,
  val targetId: String,
  val authorName: String,
  val rating: Int,
  val comment: String,
  val date: String,
  val verifiedWork: Boolean = true
)

data class FreelanceProject(
  val id: String,
  val title: String,
  val clientName: String,
  val category: String,
  val budgetText: String,
  val duration: String,
  val description: String,
  val requiredSkills: List<String>,
  val proposalsCount: Int = 0,
  val status: String = "OPEN"
)

data class ProjectProposal(
  val id: String,
  val projectId: String,
  val projectTitle: String,
  val freelancerId: String,
  val freelancerName: String,
  val bidAmount: String,
  val message: String,
  val status: String = "SUBMITTED",
  val submittedAt: String
)

data class ServiceRequirement(
  val id: String,
  val customerId: String,
  val customerName: String,
  val serviceRequired: String,
  val expectedBudget: Double,
  val preferredDate: String,
  val preferredTime: String,
  val location: String,
  val additionalDetails: String,
  val status: String = "open",
  val createdAt: String,
  val responses: List<RequirementResponder> = emptyList(),
  val category: String = "OTHER",
  val radiusKm: Int = 25,
  val photoIds: List<String> = emptyList(),
  val selectedWorker: String? = null
)

data class RequirementResponder(
  val providerId:String, val providerName:String, val quoteId:String = "",
  val offeredPrice:Double = 0.0, val duration:String = "", val message:String = "",
  val availableDate:String = "", val availableTime:String = ""
)

