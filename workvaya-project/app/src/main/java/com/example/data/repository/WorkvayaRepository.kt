package com.example.data.repository

import com.example.data.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

  private val defaultUsers = listOf(
    User(
      id = "u_1",
      workVayaId = "WVY-IN-2026-0001",
      name = "Rahul Sharma",
      headline = "Skilled Electrician & Home Tech Specialist",
      email = "rahul.sharma@workvaya.in",
      phone = "+919876543210",
      roles = listOf(
        UserRole.CUSTOMER,
        UserRole.PARTNER,
        UserRole.PLATFORM_STAFF
      ),
      activeRole = UserRole.CUSTOMER,
      partnerCapabilities = listOf("Service Provider", "Employer", "Freelancer"),
      staffProfile = "Super Admin",
      language = AppLanguage.EN,
      location = UserLocation("India", "Telangana", "Hyderabad", "Hyderabad", "Secunderabad", "500003"),
      education = "ITI Electrical & Diploma",
      experienceSummary = "5+ years residential wiring, solar inverter & AC setup.",
      expectedSalary = "₹28,000 / month",
      availability = "Immediate",
      companyName = "Sharma Tech Works",
      businessCategory = "Electrical & Maintenance",
      phoneVerified = true,
      emailVerified = true,
      idVerificationStatus = VerificationStatus.VERIFIED,
      businessVerificationStatus = VerificationStatus.VERIFIED,
      maskedIdRef = "ID-VERIFIED-••••4821",
      googleLinked = true,
      onboardingCompleted = true,
      skills = listOf(
        UserSkill("sk_1", "Residential Wiring", "Electrical", "Expert", 5, true, 14),
        UserSkill("sk_2", "Solar Inverter Setup", "Electrical", "Intermediate", 3, true, 8),
        UserSkill("sk_3", "AC Diagnostics", "Technical", "Intermediate", 2, false, 4)
      ),
      certificates = listOf(
        CertificateItem("cert_1", "ITI Electrician Trade Certificate", "NCVT India", "2020", true),
        CertificateItem("cert_2", "Safety & High-Voltage Compliance", "Skill India", "2023", true)
      ),
      portfolio = listOf(
        PortfolioItem("pf_1", "3BHK Smart Switchboard Upgrade", "Electrical", "Installed modular surge-protected panels with zero downtime.", "Nov 2026"),
        PortfolioItem("pf_2", "Office 5kW Solar Backup", "Electrical", "End-to-end rooftop inverter wiring and load balancing.", "Sep 2026")
      ),
      rating = 4.9,
      completedJobsCount = 47,
      referralCode = "RAHUL2026",
      referralCount = 6,
      bio = "Dedicated certified technician focused on safe, punctual, and transparent workmanship."
    ),
    User(
      id = "u_2",
      workVayaId = "WVY-IN-2026-0002",
      name = "Priya Verma",
      headline = "Verified Home Services & Plumbing Pro",
      email = "priya.verma@workvaya.in",
      phone = "+919123456789",
      roles = listOf(UserRole.PARTNER, UserRole.CUSTOMER),
      activeRole = UserRole.PARTNER,
      partnerCapabilities = listOf("Service Provider", "Home Care"),
      location = UserLocation("India", "Maharashtra", "Mumbai Suburban", "Mumbai", "Andheri", "400053"),
      companyName = "Verma Rapid Home Care",
      phoneVerified = true,
      emailVerified = true,
      idVerificationStatus = VerificationStatus.VERIFIED,
      maskedIdRef = "ID-VERIFIED-••••9104",
      onboardingCompleted = true,
      skills = listOf(
        UserSkill("sk_4", "Plumbing & Pipe Fitting", "Plumbing", "Expert", 6, true, 22),
        UserSkill("sk_5", "AC Servicing", "Technical", "Expert", 4, true, 16)
      ),
      rating = 4.8,
      completedJobsCount = 128
    ),
    User(
      id = "u_3",
      workVayaId = "WVY-IN-2026-0003",
      name = "Arjun Reddy",
      headline = "Site Operations Manager • BuildRight Infra",
      email = "arjun.hiring@buildright.in",
      phone = "+919900112233",
      roles = listOf(UserRole.PARTNER, UserRole.CUSTOMER),
      activeRole = UserRole.PARTNER,
      partnerCapabilities = listOf("Employer", "Business"),
      location = UserLocation("India", "Telangana", "Hyderabad", "Hyderabad", "Gachibowli", "500032"),
      companyName = "BuildRight Infra Pvt Ltd",
      businessCategory = "Construction & Engineering",
      phoneVerified = true,
      emailVerified = true,
      idVerificationStatus = VerificationStatus.VERIFIED,
      businessVerificationStatus = VerificationStatus.PENDING,
      onboardingCompleted = true,
      rating = 4.7,
      completedJobsCount = 34
    ),
    User(
      id = "u_4",
      workVayaId = "WVY-IN-2026-0004",
      name = "Ananya Nair",
      headline = "Senior UI/UX & Flutter Freelancer",
      email = "ananya.design@workvaya.in",
      phone = "+919845098450",
      roles = listOf(UserRole.PARTNER, UserRole.CUSTOMER),
      activeRole = UserRole.PARTNER,
      partnerCapabilities = listOf("Freelancer", "Creative"),
      location = UserLocation("India", "Kerala", "Kochi", "Ernakulam", "Kanayannur", "682011"),
      phoneVerified = true,
      emailVerified = true,
      idVerificationStatus = VerificationStatus.PENDING,
      onboardingCompleted = true,
      skills = listOf(
        UserSkill("sk_6", "UI/UX Design", "Creative", "Expert", 5, true, 19),
        UserSkill("sk_7", "Flutter Mobile Dev", "Technology", "Expert", 4, true, 11)
      ),
      rating = 5.0,
      completedJobsCount = 29
    )
  )

  private val _currentUser = MutableStateFlow<User?>(defaultUsers.first())
  val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

  private val _users = MutableStateFlow(defaultUsers)
  val users: StateFlow<List<User>> = _users.asStateFlow()

  private val _jobs = MutableStateFlow(
    listOf(
      JobListing(
        id = "j_1",
        title = "Senior Electrician - Commercial Tower",
        employerId = "u_3",
        employerName = "BuildRight Infra Pvt Ltd",
        employerVerified = true,
        category = JobCategory.ELECTRICAL,
        description = "Maintain LT/HT panels, distribution boards, and backup generators across a 12-floor tech park.",
        requiredSkills = listOf("Residential Wiring", "Solar Inverter Setup", "Safety Compliance"),
        salaryText = "₹28,000 - ₹36,000 / mo",
        salaryAmount = 32000.0,
        paymentType = "Monthly",
        location = "Gachibowli, Hyderabad",
        distanceKm = 4.5,
        workMode = WorkMode.ONSITE,
        workType = WorkType.FULL_TIME,
        vacancies = 3,
        experienceRequired = "2-5 years",
        isUrgent = true,
        postedDate = "Today",
        applicantCount = 12
      ),
      JobListing(
        id = "j_2",
        title = "Daily-Wage Mason & Painter Crew",
        employerId = "u_3",
        employerName = "BuildRight Infra Pvt Ltd",
        employerVerified = true,
        category = JobCategory.CONSTRUCTION,
        description = "Interior plastering, putty finish, and exterior weather-coat painting. Same-day digital payout.",
        requiredSkills = listOf("Painting", "Masonry", "Site Safety"),
        salaryText = "₹950 / day",
        salaryAmount = 950.0,
        paymentType = "Daily",
        location = "Secunderabad, Telangana",
        distanceKm = 1.8,
        workMode = WorkMode.ONSITE,
        workType = WorkType.DAILY_WAGE,
        vacancies = 6,
        experienceRequired = "0-3 years",
        isUrgent = true,
        postedDate = "Today",
        applicantCount = 8
      ),
      JobListing(
        id = "j_3",
        title = "Remote Android / Kotlin UI Developer",
        employerId = "u_3",
        employerName = "Kaveri Digital Labs",
        employerVerified = true,
        category = JobCategory.TECHNOLOGY,
        description = "Build clean Jetpack Compose screens and integrate REST APIs for a pan-India commerce app.",
        requiredSkills = listOf("Kotlin", "Jetpack Compose", "REST API"),
        salaryText = "₹65,000 / project",
        salaryAmount = 65000.0,
        paymentType = "Project",
        location = "Remote, India",
        distanceKm = 0.0,
        workMode = WorkMode.REMOTE,
        workType = WorkType.FREELANCE,
        vacancies = 1,
        experienceRequired = "1-3 years",
        isUrgent = false,
        postedDate = "1 day ago",
        applicantCount = 19
      ),
      JobListing(
        id = "j_4",
        title = "Two-Wheeler Delivery Partner",
        employerId = "u_3",
        employerName = "QuickKart Logistics",
        employerVerified = true,
        category = JobCategory.TRANSPORTATION,
        description = "Flexible morning or evening shifts delivering daily essentials with weekly fuel allowance.",
        requiredSkills = listOf("Driving", "Navigation", "Customer Service"),
        salaryText = "₹22,000 / mo + incentives",
        salaryAmount = 22000.0,
        paymentType = "Monthly",
        location = "Banjara Hills, Hyderabad",
        distanceKm = 3.1,
        workMode = WorkMode.ONSITE,
        workType = WorkType.PART_TIME,
        vacancies = 10,
        experienceRequired = "Fresher welcome",
        isUrgent = true,
        postedDate = "Today",
        applicantCount = 24
      ),
      JobListing(
        id = "j_5",
        title = "Telugu & Hindi Voice Translator",
        employerId = "u_3",
        employerName = "Bhasha AI Studio",
        employerVerified = true,
        category = JobCategory.FREELANCE,
        description = "Translate short instructional audio scripts accurately for rural skill-training modules.",
        requiredSkills = listOf("Telugu", "Hindi", "Translation"),
        salaryText = "₹1,200 / hr",
        salaryAmount = 1200.0,
        paymentType = "Hourly",
        location = "Remote, India",
        distanceKm = 0.0,
        workMode = WorkMode.REMOTE,
        workType = WorkType.FREELANCE,
        vacancies = 4,
        experienceRequired = "1+ year",
        isUrgent = false,
        postedDate = "3 days ago",
        applicantCount = 15
      ),
      JobListing(
        id = "j_6",
        title = "Solar Pump & Agri Machine Operator",
        employerId = "u_3",
        employerName = "GreenHarvest Co-op",
        employerVerified = true,
        category = JobCategory.AGRICULTURE,
        description = "Install and service solar irrigation pumps across nearby mandals and villages.",
        requiredSkills = listOf("Solar Inverter Setup", "Pump Repair"),
        salaryText = "₹24,000 / mo",
        salaryAmount = 24000.0,
        paymentType = "Monthly",
        location = "Warangal, Telangana",
        distanceKm = 8.4,
        workMode = WorkMode.HYBRID,
        workType = WorkType.CONTRACT,
        vacancies = 2,
        experienceRequired = "1-2 years",
        isUrgent = false,
        postedDate = "4 days ago",
        applicantCount = 6
      )
    )
  )
  val jobs: StateFlow<List<JobListing>> = _jobs.asStateFlow()

  private val _applications = MutableStateFlow(
    listOf(
      JobApplication(
        id = "app_1",
        jobId = "j_1",
        jobTitle = "Senior Electrician - Commercial Tower",
        employerId = "u_3",
        employerName = "BuildRight Infra Pvt Ltd",
        applicantId = "u_1",
        applicantName = "Rahul Sharma",
        applicantWorkVayaId = "WVY-IN-2026-0001",
        applicantSkills = listOf("Residential Wiring", "Solar Inverter Setup"),
        coverMessage = "5+ years certified ITI electrician ready to join immediately.",
        stage = ApplicationStage.INTERVIEW_SCHEDULED,
        interviewDate = "24 Dec 2026, 11:00 AM",
        appliedDate = "19 Dec 2026"
      ),
      JobApplication(
        id = "app_2",
        jobId = "j_6",
        jobTitle = "Solar Pump & Agri Machine Operator",
        employerId = "u_3",
        employerName = "GreenHarvest Co-op",
        applicantId = "u_1",
        applicantName = "Rahul Sharma",
        applicantWorkVayaId = "WVY-IN-2026-0001",
        applicantSkills = listOf("Solar Inverter Setup"),
        coverMessage = "Experienced in rooftop and farm solar inverter wiring.",
        stage = ApplicationStage.SHORTLISTED,
        appliedDate = "18 Dec 2026"
      )
    )
  )
  val applications: StateFlow<List<JobApplication>> = _applications.asStateFlow()

  private val _savedJobIds = MutableStateFlow(setOf("j_3"))
  val savedJobIds: StateFlow<Set<String>> = _savedJobIds.asStateFlow()

  private val _savedServiceIds = MutableStateFlow(setOf("s_1"))
  val savedServiceIds: StateFlow<Set<String>> = _savedServiceIds.asStateFlow()

  private val _listings = MutableStateFlow(
    listOf(
      ServiceListing("s_1", "Expert Switchboard & Wiring Repair", ServiceCategory.ELECTRICAL_REPAIR, "Certified fault detection, MCB replacement, and full safety earthing check.", 499.0, "Starting at", 4.9, 182, "u_1", "Rahul Sharma", true, "Secunderabad, Telangana", 1.2, "45-60 mins"),
      ServiceListing("s_2", "Plumbing & Pipe Leak Fix", ServiceCategory.PLUMBING_REPAIR, "Concealed leak repair, tap replacement, and motor fitting with 6-month warranty.", 449.0, "Fixed", 4.8, 124, "u_2", "Priya Verma", true, "Mumbai, Maharashtra", 2.1, "60 mins"),
      ServiceListing("s_3", "AC Deep Servicing & Gas Top-up", ServiceCategory.AC_APPLIANCE, "Foam-jet coil wash, pressure check, and cooling efficiency diagnostics.", 899.0, "Fixed", 4.9, 310, "u_2", "Priya Verma", true, "Hyderabad, Telangana", 2.9, "90 mins"),
      ServiceListing("s_4", "Full Home Deep Cleaning", ServiceCategory.CLEANING, "Eco-friendly kitchen, bathroom, sofa, and balcony sanitization.", 1999.0, "Fixed", 4.7, 215, "u_2", "Priya Verma", true, "Hyderabad, Telangana", 3.4, "3-4 hrs"),
      ServiceListing("s_5", "Carpentry & Door Lock Repair", ServiceCategory.CARPENTRY, "Modular hinge fixing, custom shelving, and smart lock fitting.", 599.0, "Hourly", 4.8, 94, "u_2", "Priya Verma", true, "Pune, Maharashtra", 4.0, "60-90 mins"),
      ServiceListing("s_6", "Mobile & Laptop Repair at Doorstep", ServiceCategory.COMPUTER_REPAIR, "Screen, battery, SSD upgrade, and OS recovery by trained engineers.", 699.0, "Starting at", 4.9, 150, "u_4", "Ananya Nair", true, "Bengaluru, Karnataka", 2.7, "60 mins"),
      ServiceListing("s_7", "Web, Logo & Digital Marketing Pack", ServiceCategory.PROFESSIONAL, "Complete business landing page, brand kit, and Google profile setup.", 4999.0, "Fixed", 5.0, 48, "u_4", "Ananya Nair", true, "Remote, India", 0.0, "3-5 days"),
      ServiceListing("s_8", "Event & Product Photography", ServiceCategory.PHOTOGRAPHY, "High-res indoor/outdoor shoots with edited album delivery within 48 hrs.", 3499.0, "Fixed", 4.8, 76, "u_4", "Ananya Nair", true, "Chennai, Tamil Nadu", 5.2, "4 hrs")
    )
  )
  val listings: StateFlow<List<ServiceListing>> = _listings.asStateFlow()

  private val _bookings = MutableStateFlow(
    listOf(
      Booking("b_101", "s_2", "Plumbing & Pipe Leak Fix", "u_1", "Rahul Sharma", "u_2", "Priya Verma", 449.0, BookingStatus.SCHEDULED, "2026-12-23", "10:30 AM", "Flat 402, Secunderabad, Hyderabad", "Kitchen sink valve dripping.", "pay_rzp_89234", "UPI", "INV-WVY-2026-101"),
      Booking("b_102", "s_3", "AC Deep Servicing & Gas Top-up", "u_1", "Rahul Sharma", "u_2", "Priya Verma", 899.0, BookingStatus.COMPLETED, "2026-12-18", "02:00 PM", "Flat 402, Secunderabad, Hyderabad", "Split AC foam service done.", "pay_rzp_89235", "Card", "INV-WVY-2026-102", 5, "Quick arrival and spotless work!")
    )
  )
  val bookings: StateFlow<List<Booking>> = _bookings.asStateFlow()

  private val _courses = MutableStateFlow(
    listOf(
      CourseItem("c_1", "Solar Panel Installation Basics", "Electrical", "Skill India Certified", "4 hrs", 12, 0.0, 4.9, 65, true, false),
      CourseItem("c_2", "Spoken English for Workplace", "Communication", "Meera Krishnan", "6 hrs", 18, 0.0, 4.8, 100, true, true),
      CourseItem("c_3", "Digital Accounting & GST Billing", "Business", "CA Vikram Joshi", "5 hrs", 15, 499.0, 4.7, 0, false, false),
      CourseItem("c_4", "Smartphone Repair & Diagnostics", "Mechanical", "TechVaya Academy", "8 hrs", 22, 799.0, 4.9, 0, false, false)
    )
  )
  val courses: StateFlow<List<CourseItem>> = _courses.asStateFlow()

  private val _attendance = MutableStateFlow(
    listOf(
      AttendanceRecord("att_1", "u_1", "Commercial Tower Maintenance", "2026-12-20", "09:05 AM", "06:10 PM", 9.0, "APPROVED"),
      AttendanceRecord("att_2", "u_1", "Commercial Tower Maintenance", "2026-12-19", "09:00 AM", "05:45 PM", 8.75, "APPROVED"),
      AttendanceRecord("att_3", "u_1", "Smart Switchboard Upgrade", "2026-12-18", "10:00 AM", "04:30 PM", 6.5, "PENDING")
    )
  )
  val attendance: StateFlow<List<AttendanceRecord>> = _attendance.asStateFlow()

  private val _conversations = MutableStateFlow(
    listOf(
      Conversation(
        id = "conv_1",
        peerName = "BuildRight Infra HR",
        peerRole = "Employer • Verified",
        contextTitle = "Senior Electrician Interview",
        lastMessage = "Your interview is confirmed for 24 Dec at 11:00 AM.",
        lastTimestamp = "10:15 AM",
        unreadCount = 1,
        isOnline = true,
        messages = listOf(
          ChatMessage("m_1", "u_3", "BuildRight Infra HR", "Hello Rahul, we shortlisted your WorkVaya profile!", "Yesterday"),
          ChatMessage("m_2", "u_1", "You", "Thank you! I am available for an interview anytime this week.", "Yesterday"),
          ChatMessage("m_3", "u_3", "BuildRight Infra HR", "Your interview is confirmed for 24 Dec at 11:00 AM.", "10:15 AM", isRead = false)
        )
      ),
      Conversation(
        id = "conv_2",
        peerName = "Priya Verma",
        peerRole = "Service Provider • 4.8★",
        contextTitle = "Plumbing & Pipe Leak Fix",
        lastMessage = "I will reach by 10:30 AM with the replacement valve.",
        lastTimestamp = "09:40 AM",
        unreadCount = 0,
        isOnline = true,
        messages = listOf(
          ChatMessage("m_4", "u_2", "Priya Verma", "I accepted your booking for 23 Dec.", "09:20 AM"),
          ChatMessage("m_5", "u_1", "You", "Thanks! Please call when near the gate.", "09:32 AM"),
          ChatMessage("m_6", "u_2", "Priya Verma", "I will reach by 10:30 AM with the replacement valve.", "09:40 AM")
        )
      )
    )
  )
  val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

  private val _notifications = MutableStateFlow(
    listOf(
      AppNotification("n_1", "Interview Scheduled", "BuildRight Infra invited you on 24 Dec, 11:00 AM.", "JOB", "10:15 AM", false),
      AppNotification("n_2", "Booking Confirmed", "Priya Verma accepted Plumbing & Pipe Leak Fix (#b_101).", "BOOKING", "09:20 AM", false),
      AppNotification("n_3", "Payment Receipt Sent", "Invoice INV-WVY-2026-102 emailed to your verified address.", "PAYMENT", "Yesterday", true),
      AppNotification("n_4", "Verification Complete", "Your WorkVaya ID WVY-IN-2026-0001 is active and verified.", "VERIFICATION", "2 days ago", true)
    )
  )
  val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

  private val _emailLogs = MutableStateFlow(
    listOf(
      EmailLog("e_1", "rahul.sharma@workvaya.in", "Welcome to WorkVaya • ID WVY-IN-2026-0001 Created", "Registration", "DELIVERED", "15 Dec 2026, 09:00 AM"),
      EmailLog("e_2", "rahul.sharma@workvaya.in", "Interview Invitation: Senior Electrician", "Interview", "DELIVERED", "21 Dec 2026, 10:15 AM"),
      EmailLog("e_3", "priya.verma@workvaya.in", "New Service Booking #b_101 Assigned", "Provider Request", "DELIVERED", "21 Dec 2026, 09:20 AM"),
      EmailLog("e_4", "rahul.sharma@workvaya.in", "Payment Receipt • ₹449.00 (INV-WVY-2026-101)", "Payment Receipt", "SENT", "21 Dec 2026, 09:18 AM"),
      EmailLog("e_5", "arjun.hiring@buildright.in", "Verification Pending: Business GST Document", "Admin Alert", "FAILED", "20 Dec 2026, 04:12 PM")
    )
  )
  val emailLogs: StateFlow<List<EmailLog>> = _emailLogs.asStateFlow()

  private val _emailPreferences = MutableStateFlow(EmailPreferences())
  val emailPreferences: StateFlow<EmailPreferences> = _emailPreferences.asStateFlow()

  private val _supportTickets = MutableStateFlow(
    listOf(
      SupportTicket("t_1", "u_1", "Rahul Sharma", "Invoice GST formatting help", "Could you confirm my company GST line on invoice INV-WVY-2026-102?", "Billing", "OPEN", "20 Dec 2026"),
      SupportTicket("t_2", "u_4", "Ananya Nair", "Identity review turnaround", "Submitted my verification document yesterday, waiting for status.", "Verification", "IN_PROGRESS", "19 Dec 2026")
    )
  )
  val supportTickets: StateFlow<List<SupportTicket>> = _supportTickets.asStateFlow()

  private val _reports = MutableStateFlow(
    listOf(
      UserReport("rep_1", "JOB", "j_4", "Two-Wheeler Delivery Partner", "Requested salary clarification before applying", "Priya Verma", "OPEN", "20 Dec 2026")
    )
  )
  val reports: StateFlow<List<UserReport>> = _reports.asStateFlow()

  private val _earnings = MutableStateFlow(
    listOf(
      EarningRecord("ern_1", "u_1", "INV-WVY-2026-101", "Switchboard Upgrade", 2400.0, 240.0, 2160.0, "SETTLED", "2026-12-19"),
      EarningRecord("ern_2", "u_1", "INV-WVY-2026-102", "Solar Inverter Check", 1800.0, 180.0, 1620.0, "SETTLED", "2026-12-16"),
      EarningRecord("ern_3", "u_1", "b_101", "AC Diagnostics", 899.0, 89.9, 809.1, "PENDING", "2026-12-21")
    )
  )
  val earnings: StateFlow<List<EarningRecord>> = _earnings.asStateFlow()

  private val _reviews = MutableStateFlow(
    listOf(
      ReviewItem("rev_1", "s_2", "Rahul Sharma", 5, "Arrived on time and fixed the leak cleanly. Transparent pricing.", "18 Dec 2026"),
      ReviewItem("rev_2", "s_1", "Arjun Reddy", 5, "Safe wiring work and clean documentation.", "12 Dec 2026")
    )
  )
  val reviews: StateFlow<List<ReviewItem>> = _reviews.asStateFlow()

  // ---------------- Identity & Auth ----------------

  fun loginWithEmail(email: String): Result<User> {
    val normalized = email.trim().lowercase(Locale.ROOT)
    val found = _users.value.find { it.email.lowercase(Locale.ROOT) == normalized }
      ?: return Result.failure(IllegalArgumentException("No WorkVaya account found for this email. Create a unified account instead."))
    if (found.isSuspended) return Result.failure(IllegalStateException("This account is suspended. Contact WorkVaya Support."))
    _currentUser.value = found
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

  fun loginWithGoogle(email: String, name: String): User {
    val normalized = email.trim().lowercase(Locale.ROOT)
    val existing = _users.value.find { it.email.lowercase(Locale.ROOT) == normalized }
    if (existing != null) {
      val linked = existing.copy(googleLinked = true, emailVerified = true)
      replaceUser(linked)
      _currentUser.value = linked
      logEmail(linked.email, "Google Sign-In Linked to ${linked.workVayaId}", "Account Linking", "DELIVERED")
      return linked
    }
    val nextNum = _users.value.size + 1
    val newUser = User(
      id = "u_${System.currentTimeMillis()}",
      workVayaId = "WVY-IN-2026-${nextNum.toString().padStart(4, '0')}",
      name = name,
      email = normalized,
      phone = "",
      roles = emptyList(),
      activeRole = UserRole.CUSTOMER,
      emailVerified = true,
      googleLinked = true,
      onboardingCompleted = false
    )
    _users.value = _users.value + newUser
    _currentUser.value = newUser
    logEmail(normalized, "Welcome to WorkVaya • Account Created", "Registration", "DELIVERED")
    return newUser
  }

  fun registerAccount(name: String, email: String, phone: String): Result<User> {
    val normEmail = email.trim().lowercase(Locale.ROOT)
    val normPhone = normalizePhone(phone)
    val duplicate = _users.value.find {
      (normEmail.isNotBlank() && it.email.lowercase(Locale.ROOT) == normEmail) ||
        (normPhone.length >= 10 && normalizePhone(it.phone) == normPhone)
    }
    if (duplicate != null) {
      return Result.failure(IllegalStateException("Account already exists (${duplicate.workVayaId}). One person = one unified WorkVaya account."))
    }
    val nextNum = _users.value.size + 1
    val user = User(
      id = "u_${System.currentTimeMillis()}",
      workVayaId = "WVY-IN-2026-${nextNum.toString().padStart(4, '0')}",
      name = name.trim(),
      email = normEmail,
      phone = normPhone,
      roles = emptyList(),
      activeRole = UserRole.CUSTOMER,
      phoneVerified = true,
      emailVerified = normEmail.isNotBlank(),
      onboardingCompleted = false
    )
    _users.value = _users.value + user
    _currentUser.value = user
    logEmail(normEmail, "Welcome to WorkVaya • Your ID is ${user.workVayaId}", "Registration", "DELIVERED")
    pushNotification("Welcome to WorkVaya!", "Complete onboarding to unlock all features.", "VERIFICATION")
    return Result.success(user)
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
      val updated = user.copy(activeRole = role)
      replaceUser(updated)
      _currentUser.value = updated
    }
  }

  fun addRoleToCurrentUser(role: UserRole) {
    val user = _currentUser.value ?: return
    if (role == UserRole.PLATFORM_STAFF && !user.roles.contains(UserRole.PLATFORM_STAFF)) {
      pushNotification("Restricted Access", "Platform Staff permissions can only be assigned by a Super Admin.", "SECURITY")
      return
    }
    if (!user.roles.contains(role)) {
      val updated = user.copy(roles = user.roles + role, activeRole = role)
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
    _currentUser.value = null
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

  fun addServiceListing(
    title: String,
    category: ServiceCategory,
    description: String,
    price: Double,
    pricingType: String,
    photoPaths: List<String> = emptyList()
  ) {
    val user = _currentUser.value ?: return
    val listing = ServiceListing(
      id = "s_${System.currentTimeMillis().toString().takeLast(5)}",
      title = title.trim(),
      category = category,
      description = description.trim(),
      price = price,
      pricingType = pricingType,
      rating = 5.0,
      reviewCount = 0,
      providerId = user.id,
      providerName = user.name,
      providerVerified = user.isVerified,
      location = user.location.shortLabel(),
      distanceKm = 0.5,
      isApproved = true,
      photoPaths = photoPaths
    )
    _listings.value = listOf(listing) + _listings.value
    logEmail(user.email.ifBlank { user.phone }, "Service Listing Submitted: ${listing.title}", "Service Listing", "DELIVERED")
  }

  fun createBooking(
    service: ServiceListing,
    date: String,
    time: String,
    address: String,
    notes: String,
    paymentMethod: String = "UPI",
    isQuotation: Boolean = false,
    attachmentPaths: List<String> = emptyList()
  ): Booking {
    val user = _currentUser.value ?: defaultUsers.first()
    val id = "b_${System.currentTimeMillis().toString().takeLast(5)}"
    val inv = "INV-WVY-2026-${(200..999).random()}"
    val payId = if (isQuotation) "" else "pay_rzp_${System.currentTimeMillis().toString().takeLast(6)}"
    val booking = Booking(
      id = id,
      serviceId = service.id,
      serviceTitle = service.title,
      customerId = user.id,
      customerName = user.name,
      providerId = service.providerId,
      providerName = service.providerName,
      amount = service.price,
      status = if (isQuotation) BookingStatus.REQUESTED else BookingStatus.ACCEPTED,
      date = date,
      time = time,
      address = address,
      notes = notes,
      paymentId = payId,
      paymentMethod = paymentMethod,
      invoiceNumber = inv,
      isQuotationRequest = isQuotation,
      attachmentPaths = attachmentPaths
    )
    _bookings.value = listOf(booking) + _bookings.value

    if (!isQuotation) {
      val comm = service.price * 0.10
      _earnings.value = listOf(
        EarningRecord("ern_${System.currentTimeMillis()}", service.providerId, inv, service.title, service.price, comm, service.price - comm, "SETTLED", todayDate())
      ) + _earnings.value
      logEmail(user.email.ifBlank { user.phone }, "Payment Receipt • ₹${service.price} ($inv)", "Payment Receipt", "DELIVERED")
    }
    logEmail(user.email.ifBlank { user.phone }, if (isQuotation) "Quotation Requested: ${service.title}" else "Booking Confirmed: ${service.title}", "Booking", "DELIVERED")
    pushNotification(if (isQuotation) "Quote Sent" else "Booking Confirmed", "${service.title} with ${service.providerName}", "BOOKING")
    return booking
  }

  fun updateBookingStatus(bookingId: String, status: BookingStatus) {
    var updatedBooking: Booking? = null
    _bookings.value = _bookings.value.map {
      if (it.id == bookingId) {
        val next = it.copy(status = status)
        updatedBooking = next
        next
      } else it
    }
    updatedBooking?.let {
      logEmail("customer@workvaya.in", "Booking #${it.id} is now ${status.label}", "Booking Update", "DELIVERED")
      pushNotification("Booking ${status.label}", "${it.serviceTitle} updated to ${status.label}.", "BOOKING")
    }
  }

  fun submitReview(bookingId: String, rating: Int, comment: String) {
    val user = _currentUser.value ?: return
    var target: Booking? = null
    _bookings.value = _bookings.value.map {
      if (it.id == bookingId) {
        val next = it.copy(status = BookingStatus.REVIEWED, reviewRating = rating, reviewText = comment)
        target = next
        next
      } else it
    }
    target?.let {
      _reviews.value = listOf(
        ReviewItem("rev_${System.currentTimeMillis()}", it.serviceId, user.name, rating, comment, todayDate())
      ) + _reviews.value
      logEmail(user.email.ifBlank { user.phone }, "Review Published for ${it.serviceTitle}", "Review", "DELIVERED")
    }
  }

  // ---------------- Courses & Attendance ----------------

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

  fun markAllNotificationsRead() {
    _notifications.value = _notifications.value.map { it.copy(isRead = true) }
  }

  fun pushNotification(title: String, body: String, type: String) {
    _notifications.value = listOf(
      AppNotification("n_${System.currentTimeMillis()}", title, body, type, "Just now", false)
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
      status = status,
      timestamp = nowStamp()
    )
    _emailLogs.value = listOf(log) + _emailLogs.value
  }

  fun retryEmail(emailId: String) {
    _emailLogs.value = _emailLogs.value.map {
      if (it.id == emailId) it.copy(status = "DELIVERED", timestamp = nowStamp()) else it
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
    _earnings.value = _earnings.value.map {
      if (it.status == "PENDING") it.copy(status = "SETTLED") else it
    }
    logEmail("finance@workvaya.in", "Batch Provider Settlement Completed", "Settlement", "DELIVERED")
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
}
