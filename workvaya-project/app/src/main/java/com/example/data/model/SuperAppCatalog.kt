package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CategoryWorkflowType {
  RIDE,
  FOOD,
  GROCERY,
  DELIVERY,
  SHOPPING,
  HOME_SERVICE,
  WELLNESS,
  TRAVEL,
  JOBS,
  FREELANCE,
  EDUCATION,
  HEALTHCARE,
  EVENTS,
  BUSINESS
}

data class SuperCategory(
  val id: String,
  val slug: String,
  val name: String,
  val shortName: String,
  val description: String,
  val icon: ImageVector,
  @DrawableRes val imageResId: Int,
  val altText: String,
  val workflowType: CategoryWorkflowType,
  val services: List<String>,
  val synonyms: List<String>,
  val isPrimaryVisual: Boolean = false
)

data class CategoryOffer(
  val id: String,
  val categoryId: String,
  val title: String,
  val subtitle: String,
  val price: Double,
  val unit: String,
  val rating: Double,
  @DrawableRes val imageResId: Int
)

/**
 * Single consolidated canonical category catalogue for WORKVAYA 2.0.
 * Zero duplicate categories — all 14 approved domains mapped to real bundled photographs.
 */
object SuperAppCatalog {

  val categories: List<SuperCategory> = listOf(
    SuperCategory(
      id = "cat_transport",
      slug = "transport-mobility",
      name = "Transport & Mobility",
      shortName = "Transport",
      description = "Bikes, autos, cabs, outstation & rentals",
      icon = Icons.Filled.DirectionsCar,
      imageResId = R.drawable.img_cat_transport_1797867901693,
      altText = "Modern red car and commuter motorbike on urban road",
      workflowType = CategoryWorkflowType.RIDE,
      services = listOf(
        "Bike Rides", "Auto-Rickshaw", "Taxi & Cab", "Car Rides", "Outstation Rides",
        "Scheduled Rides", "Vehicle Rentals", "Business Transport",
        "Vehicle Servicing", "Car Washing", "Roadside Assistance", "Tyre Repair",
        "Vehicle Inspection", "Vehicle Maintenance"
      ),
      synonyms = listOf("ride", "bike", "auto", "taxi", "cab", "car", "travel", "outstation", "rental", "commute", "servicing", "car wash", "roadside", "tyre", "puncture", "mechanic", "inspection"),
      isPrimaryVisual = true
    ),
    SuperCategory(
      id = "cat_food",
      slug = "food-dining",
      name = "Food & Dining",
      shortName = "Food",
      description = "Restaurants, biryani, takeaway & tables",
      icon = Icons.Filled.Restaurant,
      imageResId = R.drawable.img_cat_food_1797867902887,
      altText = "Fresh Indian biryani, naan, and paneer tikka feast",
      workflowType = CategoryWorkflowType.FOOD,
      services = listOf("Restaurant Discovery", "Food Ordering", "Takeaway", "Table Reservations", "Restaurant Offers", "Catering Enquiries"),
      synonyms = listOf("food", "restaurant", "biryani", "dinner", "lunch", "breakfast", "meal", "takeaway", "catering", "eat"),
      isPrimaryVisual = true
    ),
    SuperCategory(
      id = "cat_grocery",
      slug = "grocery-essentials",
      name = "Grocery & Essentials",
      shortName = "Grocery",
      description = "Fresh produce, dairy & daily staples",
      icon = Icons.Filled.ShoppingBasket,
      imageResId = R.drawable.img_cat_grocery_1797867900384,
      altText = "Fresh fruits, vegetables, and pantry essentials basket",
      workflowType = CategoryWorkflowType.GROCERY,
      services = listOf("Grocery Ordering", "Fruits & Vegetables", "Supermarket Products", "Household Essentials", "Packaged Food", "Personal Care"),
      synonyms = listOf("grocery", "vegetables", "fruits", "milk", "supermarket", "essentials", "ration", "pantry"),
      isPrimaryVisual = true
    ),
    SuperCategory(
      id = "cat_delivery",
      slug = "delivery-logistics",
      name = "Delivery & Logistics",
      shortName = "Delivery",
      description = "Parcels, courier, docs & goods transport",
      icon = Icons.Filled.LocalShipping,
      imageResId = R.drawable.img_cat_delivery_1797867903366,
      altText = "Friendly courier delivery partner holding a parcel box",
      workflowType = CategoryWorkflowType.DELIVERY,
      services = listOf(
        "Local Parcel Delivery", "Courier", "Document Delivery", "Package Pickup",
        "Goods Transport", "Business Deliveries", "Scheduled Deliveries", "Bulk Requests",
        "House Relocation", "Furniture Moving", "Packing", "Loading & Unloading",
        "Storage", "Permitted Waste Collection"
      ),
      synonyms = listOf("parcel", "courier", "delivery", "package", "document", "logistics", "send", "shipping", "cargo", "relocation", "house shifting", "moving", "packers", "storage", "waste"),
      isPrimaryVisual = true
    ),
    SuperCategory(
      id = "cat_shopping",
      slug = "shopping-marketplace",
      name = "Shopping & Marketplace",
      shortName = "Shopping",
      description = "Electronics, fashion, home & local shops",
      icon = Icons.Filled.ShoppingBag,
      imageResId = R.drawable.img_cat_shopping_1797867903417,
      altText = "Wireless headphones, leather bag, watch, and lifestyle products",
      workflowType = CategoryWorkflowType.SHOPPING,
      services = listOf("Electronics", "Fashion", "Home & Kitchen", "Beauty & Care", "Accessories", "Local Shop Products"),
      synonyms = listOf("shop", "shopping", "electronics", "fashion", "clothes", "headphones", "kitchen", "buy", "store", "product"),
      isPrimaryVisual = true
    ),
    SuperCategory(
      id = "cat_home",
      slug = "home-maintenance",
      name = "Home & Maintenance",
      shortName = "Home Care",
      description = "Plumbing, AC repair, cleaning & wiring",
      icon = Icons.Filled.HomeRepairService,
      imageResId = R.drawable.img_cat_home_1797867926162,
      altText = "Technician servicing a wall-mounted air conditioner at home",
      workflowType = CategoryWorkflowType.HOME_SERVICE,
      services = listOf("Cleaning", "Plumbing", "Electrical Work", "Appliance Repair", "Painting", "Carpentry", "Pest Control", "Installation & Repair"),
      synonyms = listOf("plumber", "plumbing", "electrician", "ac", "repair", "clean", "cleaning", "paint", "carpenter", "pest", "maintenance"),
      isPrimaryVisual = true
    ),
    SuperCategory(
      id = "cat_travel",
      slug = "travel-accommodation",
      name = "Travel & Accommodation",
      shortName = "Travel",
      description = "Hotels, homestays & local experiences",
      icon = Icons.Filled.Hotel,
      imageResId = R.drawable.img_cat_travel_1797867927344,
      altText = "Scenic resort infinity pool overlooking Indian hills at sunset",
      workflowType = CategoryWorkflowType.TRAVEL,
      services = listOf("Hotel Discovery", "Accommodation", "Homestays", "Travel Experiences", "Package Enquiries", "Ticket Booking"),
      synonyms = listOf("hotel", "stay", "resort", "homestay", "vacation", "trip", "holiday", "flight", "ticket", "tour"),
      isPrimaryVisual = true
    ),
    SuperCategory(
      id = "cat_jobs",
      slug = "jobs-recruitment",
      name = "Jobs & Recruitment",
      shortName = "Jobs",
      description = "Full-time, remote, internships & hiring",
      icon = Icons.Filled.Work,
      imageResId = R.drawable.img_cat_jobs_1797867923700,
      altText = "Team of professionals collaborating in a modern sunlit office",
      workflowType = CategoryWorkflowType.JOBS,
      services = listOf("Job Search", "Full-Time", "Part-Time", "Internships", "Remote Opportunities", "Employer Hiring", "Interviews"),
      synonyms = listOf("job", "jobs", "career", "hiring", "salary", "resume", "interview", "vacancy", "work", "internship", "developer"),
      isPrimaryVisual = true
    ),
    SuperCategory(
      id = "cat_wellness",
      slug = "personal-care-wellness",
      name = "Personal Care & Wellness",
      shortName = "Wellness",
      description = "Salon, beauty, laundry, pet care & fitness",
      icon = Icons.Filled.Spa,
      imageResId = R.drawable.img_cat_wellness_1797870216081,
      altText = "Upscale modern salon and wellness spa interior with styling chair",
      workflowType = CategoryWorkflowType.WELLNESS,
      services = listOf(
        "Salon Services", "Beauty Services", "Grooming", "Fitness Training", "Wellness Appointments",
        "Laundry", "Dry Cleaning", "Pet Grooming", "Pet Boarding", "Pet Sitting", "Eligible Vet Appointments"
      ),
      synonyms = listOf("salon", "beauty", "haircut", "spa", "grooming", "fitness", "trainer", "wellness", "laundry", "dry clean", "pet", "dog", "cat", "vet", "veterinary")
    ),
    SuperCategory(
      id = "cat_freelance",
      slug = "freelance-professional",
      name = "Freelance & Professional",
      shortName = "Freelance",
      description = "Design, software, writing & advisory",
      icon = Icons.Filled.LaptopMac,
      imageResId = R.drawable.img_cat_freelance_1797870217437,
      altText = "Independent creative designer working on laptop and tablet",
      workflowType = CategoryWorkflowType.FREELANCE,
      services = listOf(
        "Graphic Design", "Web Development", "Software Development", "Video Editing",
        "Content Writing", "Digital Marketing", "Consulting", "Accounting",
        "Creative Services", "Digital Production", "Photography & Editing Projects"
      ),
      synonyms = listOf("freelance", "project", "designer", "developer", "website", "video", "writer", "marketing", "consultant", "accountant", "creative", "editing", "studio")
    ),
    SuperCategory(
      id = "cat_education",
      slug = "education-learning",
      name = "Education & Learning",
      shortName = "Education",
      description = "Tutors, coaching, skills & courses",
      icon = Icons.Filled.School,
      imageResId = R.drawable.img_cat_education_1797870216213,
      altText = "Friendly tutor guiding a student over a laptop and notebook",
      workflowType = CategoryWorkflowType.EDUCATION,
      services = listOf("Online Tutoring", "Local Tutors", "Coaching", "Skill Training", "Courses", "Study Support"),
      synonyms = listOf("tutor", "course", "class", "coaching", "learn", "education", "training", "study")
    ),
    SuperCategory(
      id = "cat_healthcare",
      slug = "healthcare-appointments",
      name = "Healthcare",
      shortName = "Health",
      description = "Doctors, clinics & diagnostics discovery",
      icon = Icons.Filled.LocalHospital,
      imageResId = R.drawable.img_cat_healthcare_1797870216431,
      altText = "Calm modern medical clinic consultation room with doctor and patient",
      workflowType = CategoryWorkflowType.HEALTHCARE,
      services = listOf("Doctor Discovery", "Clinic Discovery", "Appointment Booking", "Diagnostics", "Consultations"),
      synonyms = listOf("doctor", "clinic", "hospital", "health", "checkup", "diagnostic", "appointment")
    ),
    SuperCategory(
      id = "cat_events",
      slug = "events-entertainment",
      name = "Events & Entertainment",
      shortName = "Events",
      description = "Venues, photography, tickets & shows",
      icon = Icons.Filled.Celebration,
      imageResId = R.drawable.img_cat_events_1797870216240,
      altText = "Evening celebration venue with burgundy floral decor and event photographer",
      workflowType = CategoryWorkflowType.EVENTS,
      services = listOf(
        "Event Discovery", "Registrations", "Ticket Booking", "Venues",
        "Photography", "Wedding Photography", "Videography", "Event Management",
        "Studio Bookings", "Entertainment"
      ),
      synonyms = listOf("event", "wedding", "venue", "photo", "photographer", "wedding photography", "videography", "studio", "concert", "ticket", "party")
    ),
    SuperCategory(
      id = "cat_business",
      slug = "business-services",
      name = "Business Services",
      shortName = "Business",
      description = "B2B supplies, agriculture & equipment rentals",
      icon = Icons.Filled.BusinessCenter,
      imageResId = R.drawable.img_cat_business_1797870220366,
      altText = "Commercial supply warehouse and agricultural equipment showcase",
      workflowType = CategoryWorkflowType.BUSINESS,
      services = listOf(
        "B2B Enquiries", "Commercial Services", "Business Supplies", "Bulk Orders",
        "Consultations", "Partnerships", "Agricultural Equipment Rental",
        "Farm Machinery Services", "Commercial Equipment Rental", "Storage & Logistics Enquiries"
      ),
      synonyms = listOf("b2b", "business", "bulk", "wholesale", "commercial", "supplier", "corporate", "agriculture", "farm", "tractor", "machinery", "equipment rental")
    )
  )

  private val _recentCategoryIds = MutableStateFlow(listOf("cat_transport", "cat_food", "cat_home", "cat_jobs"))
  val recentCategoryIds: StateFlow<List<String>> = _recentCategoryIds.asStateFlow()

  fun byId(id: String): SuperCategory? = categories.find { it.id == id }

  fun markRecent(categoryId: String) {
    _recentCategoryIds.value = (listOf(categoryId) + _recentCategoryIds.value.filter { it != categoryId }).take(6)
  }

  /**
   * Intent-aware canonical search preventing duplicate/unrelated category noise.
   */
  fun searchIntent(rawQuery: String): List<SuperCategory> {
    val q = rawQuery.trim().lowercase()
    if (q.isBlank()) return categories
    val tokens = q.split(" ", ",", ".").map { it.trim() }.filter { it.length >= 2 }
    return categories.filter { cat ->
      val hay = "${cat.name} ${cat.description} ${cat.services.joinToString(" ")} ${cat.synonyms.joinToString(" ")}".lowercase()
      hay.contains(q) || tokens.any { t ->
        cat.synonyms.any { it.contains(t) } || cat.name.lowercase().contains(t) || cat.services.any { it.lowercase().contains(t) }
      }
    }
  }

  fun sampleOffersFor(category: SuperCategory): List<CategoryOffer> = when (category.workflowType) {
    CategoryWorkflowType.RIDE -> listOf(
      CategoryOffer("o_r1", category.id, "Bike Ride • Fast City Hopper", "ETA 3 mins • Helmet included", 49.0, "est.", 4.8, category.imageResId),
      CategoryOffer("o_r2", category.id, "Auto-Rickshaw • Standard", "ETA 4 mins • Meter-fair pricing", 85.0, "est.", 4.7, category.imageResId),
      CategoryOffer("o_r3", category.id, "Comfort Sedan Cab", "ETA 6 mins • AC • 4 seats", 179.0, "est.", 4.9, category.imageResId)
    )
    CategoryWorkflowType.FOOD -> listOf(
      CategoryOffer("o_f1", category.id, "Royal Hyderabadi Dum Biryani", "Spice House • 25 min delivery", 289.0, "plate", 4.9, category.imageResId),
      CategoryOffer("o_f2", category.id, "Paneer Tikka & Butter Naan Combo", "Saffron Kitchen • Serves 2", 349.0, "combo", 4.8, category.imageResId),
      CategoryOffer("o_f3", category.id, "Table Reservation • Rooftop Dining", "Reserve free • Instant confirm", 0.0, "booking", 4.7, category.imageResId)
    )
    CategoryWorkflowType.GROCERY -> listOf(
      CategoryOffer("o_g1", category.id, "Fresh Farm Veg & Fruit Box", "2.5 kg assorted seasonal produce", 249.0, "box", 4.8, category.imageResId),
      CategoryOffer("o_g2", category.id, "Daily Essentials Pantry Pack", "Rice, dal, oil & spices", 499.0, "pack", 4.7, category.imageResId)
    )
    CategoryWorkflowType.DELIVERY -> listOf(
      CategoryOffer("o_d1", category.id, "Same-Day Local Parcel", "Up to 5 kg • Doorstep pickup", 79.0, "trip", 4.8, category.imageResId),
      CategoryOffer("o_d2", category.id, "Urgent Document Courier", "Sealed envelope • Live tracking", 59.0, "trip", 4.9, category.imageResId)
    )
    CategoryWorkflowType.SHOPPING -> listOf(
      CategoryOffer("o_s1", category.id, "Wireless ANC Headphones", "Local verified electronics store", 2999.0, "unit", 4.8, category.imageResId),
      CategoryOffer("o_s2", category.id, "Handcrafted Leather Work Tote", "Everyday office carry", 1899.0, "unit", 4.7, category.imageResId)
    )
    CategoryWorkflowType.HOME_SERVICE -> listOf(
      CategoryOffer("o_h1", category.id, "Split AC Deep Foam Service", "Verified technician • 30-day warranty", 599.0, "visit", 4.9, category.imageResId),
      CategoryOffer("o_h2", category.id, "Plumbing Leak Fix & Inspection", "Fixed visit rate • Transparent quote", 299.0, "visit", 4.8, category.imageResId)
    )
    CategoryWorkflowType.TRAVEL -> listOf(
      CategoryOffer("o_t1", category.id, "Hill Station Boutique Resort", "Pool • Breakfast included • Free cancel", 4299.0, "night", 4.9, category.imageResId),
      CategoryOffer("o_t2", category.id, "Heritage Weekend Homestay", "Family-friendly • Local guide", 2199.0, "night", 4.7, category.imageResId)
    )
    else -> listOf(
      CategoryOffer("o_x1", category.id, "Top Verified ${category.shortName} Specialist", "Instant enquiry & clear pricing", 499.0, "session", 4.8, category.imageResId),
      CategoryOffer("o_x2", category.id, "Business & Custom Request", "Receive tailored quotes quickly", 999.0, "quote", 4.7, category.imageResId)
    )
  }
}
