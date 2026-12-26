package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore document model stored at /users/{userId}.
 * Strictly owner-scoped; never contains passwords or PLATFORM_STAFF self-assignment.
 */
@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String? = null,
  val languageCode: String = "EN",
  val city: String = "",
  val activeRole: String = "CUSTOMER",
  val activeWorkspace: String = "CUSTOMER",
  val authorizedWorkspaces: List<String> = listOf("CUSTOMER"),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

/**
 * Private confirmed address stored strictly at /users/{userId}/addresses/{addressId}.
 * Exact street address, landmark, and coordinates are never exposed publicly.
 */
@Keep
@IgnoreExtraProperties
data class FirestoreSavedAddress(
  @DocumentId val id: String = "",
  val userId: String = "",
  val stateCode: String = "",
  val stateName: String = "",
  val districtCode: String = "",
  val districtName: String = "",
  val subDistrictCode: String = "",
  val subDistrictName: String = "",
  val villageOrLocality: String = "",
  val postOffice: String = "",
  val pinCode: String = "",
  val landmark: String = "",
  val detailedAddress: String = "",
  val latitude: Double? = null,
  val longitude: Double? = null,
  val radiusKm: Int = 25,
  val isConfirmed: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

/**
 * Private provider service area stored strictly at /users/{userId}/serviceAreas/{areaId}.
 */
@Keep
@IgnoreExtraProperties
data class FirestoreServiceArea(
  @DocumentId val id: String = "",
  val userId: String = "",
  val label: String = "",
  val stateCode: String = "",
  val districtCode: String = "",
  val subDistrictCode: String = "",
  val pinCode: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  val radiusKm: Int = 10,
  val isPrimary: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

/**
 * Firestore document model stored at /users/{userId}/bookings/{bookingId}.
 * Status values match exact lowercase strings validated in firestore.rules.
 */
@Keep
@IgnoreExtraProperties
data class FirestoreBooking(
  @DocumentId val id: String = "",
  val userId: String = "",
  val categoryId: String = "",
  val title: String = "",
  val status: String = "pending",
  val amountInr: Double = 0.0,
  val addressLabel: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
