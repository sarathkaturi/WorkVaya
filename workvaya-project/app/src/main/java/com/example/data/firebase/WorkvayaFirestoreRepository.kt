package com.example.data.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val ALLOWED_ROLES = setOf("CUSTOMER", "PARTNER")
private val ALLOWED_WORKSPACES = setOf("CUSTOMER", "WORKER", "SERVICE_PROVIDER", "EMPLOYER")
private val ALLOWED_BOOKING_STATUSES = setOf("pending", "confirmed", "in_progress", "completed", "cancelled")

/**
 * Firestore repository strictly bound to R.string.firestore_database_id (never the (default) DB).
 * Authentication is managed exclusively in the UI layer; writes fail fast when signed out.
 */
class WorkvayaFirestoreRepository(private val db: FirebaseFirestore) {

  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private val auth = Firebase.auth

  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeUserProfile(): Flow<FirestoreUserProfile?> = flow {
    val uid = requireUserId()
    val path = "users/$uid"
    emitAll(
      db.collection("users").document(uid)
        .snapshots()
        .map { snap ->
          if (snap.exists()) {
            snap.toObject(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  suspend fun getUserProfile(): Result<FirestoreUserProfile?> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      val snap = docRef.get().await()
      if (snap.exists()) {
        Result.success(
          snap.toObject(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
      } else {
        Result.success(null)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docPath)
      Result.failure(e)
    }
  }

  suspend fun ensureUserProfile(
    displayName: String,
    email: String?,
    languageCode: String = "EN",
    city: String = "",
    activeRole: String = "CUSTOMER",
    activeWorkspace: String? = null,
    authorizedWorkspaces: List<String>? = null,
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      val safeName = displayName.trim().ifEmpty { "WORKVAYA User" }.take(80)
      val safeLang = languageCode.trim().ifEmpty { "EN" }.take(10)
      val safeCity = city.trim().take(80)
      val safeRole = activeRole.takeIf { it in ALLOWED_ROLES } ?: "CUSTOMER"
      val safeWorkspaces = authorizedWorkspaces
        ?.filter { it in ALLOWED_WORKSPACES }
        ?.distinct()
        ?.take(4)
        ?.takeIf { it.isNotEmpty() }
      val safeActiveWorkspace = activeWorkspace?.takeIf { it in ALLOWED_WORKSPACES }

      val existing = docRef.get().await()
      if (!existing.exists()) {
        val createPayload = mutableMapOf<String, Any?>(
          "userId" to uid,
          "displayName" to safeName,
          "email" to email?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
          "languageCode" to safeLang,
          "city" to safeCity,
          "activeRole" to safeRole,
          "activeWorkspace" to (safeActiveWorkspace ?: "CUSTOMER"),
          "authorizedWorkspaces" to (safeWorkspaces ?: listOf("CUSTOMER")),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        docRef.set(createPayload).await()
      } else {
        val updatePayload = mutableMapOf<String, Any?>(
          "displayName" to safeName,
          "email" to email?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
          "languageCode" to safeLang,
          "city" to safeCity,
          "activeRole" to safeRole,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (safeActiveWorkspace != null) updatePayload["activeWorkspace"] = safeActiveWorkspace
        if (safeWorkspaces != null) updatePayload["authorizedWorkspaces"] = safeWorkspaces
        docRef.update(updatePayload.filterValues { it != null }).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateWorkspaceSelection(
    activeRole: String,
    activeWorkspace: String,
    authorizedWorkspaces: List<String>
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val safeRole = activeRole.takeIf { it in ALLOWED_ROLES } ?: "CUSTOMER"
      val safeWorkspace = activeWorkspace.takeIf { it in ALLOWED_WORKSPACES } ?: "CUSTOMER"
      val safeList = (authorizedWorkspaces.filter { it in ALLOWED_WORKSPACES } + "CUSTOMER")
        .distinct()
        .take(4)
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "activeRole" to safeRole,
          "activeWorkspace" to safeWorkspace,
          "authorizedWorkspaces" to safeList,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun savePrimaryAddress(
    location: com.example.data.model.UserLocation,
    radiusKm: Int
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/addresses/primary"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("addresses").document("primary")
      docPath = docRef.path
      val existing = docRef.get().await()
      val safeRadius = radiusKm.coerceIn(1, 100)
      if (!existing.exists()) {
        val createPayload = mutableMapOf<String, Any?>(
          "userId" to uid,
          "stateCode" to location.stateCode.take(16),
          "stateName" to location.state.take(80),
          "districtCode" to location.districtCode.take(16),
          "districtName" to location.district.take(80),
          "subDistrictCode" to location.subDistrictCode.take(16),
          "subDistrictName" to location.mandalOrTaluk.take(80),
          "villageOrLocality" to location.cityOrVillage.take(120),
          "postOffice" to location.postOffice.take(120),
          "pinCode" to location.pinCode.filter { it.isDigit() }.take(6),
          "landmark" to location.landmark.take(160),
          "detailedAddress" to location.detailedAddress.take(240),
          "latitude" to location.latitude,
          "longitude" to location.longitude,
          "radiusKm" to safeRadius,
          "isConfirmed" to location.isConfirmed,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        docRef.set(createPayload).await()
      } else {
        val updatePayload = mutableMapOf<String, Any?>(
          "stateCode" to location.stateCode.take(16),
          "stateName" to location.state.take(80),
          "districtCode" to location.districtCode.take(16),
          "districtName" to location.district.take(80),
          "subDistrictCode" to location.subDistrictCode.take(16),
          "subDistrictName" to location.mandalOrTaluk.take(80),
          "villageOrLocality" to location.cityOrVillage.take(120),
          "postOffice" to location.postOffice.take(120),
          "pinCode" to location.pinCode.filter { it.isDigit() }.take(6),
          "landmark" to location.landmark.take(160),
          "detailedAddress" to location.detailedAddress.take(240),
          "latitude" to location.latitude,
          "longitude" to location.longitude,
          "radiusKm" to safeRadius,
          "isConfirmed" to location.isConfirmed,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        docRef.update(updatePayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun getPrimaryAddress(): Result<FirestoreSavedAddress?> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/addresses/primary"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("addresses").document("primary")
      docPath = docRef.path
      val snap = docRef.get().await()
      if (snap.exists()) {
        Result.success(snap.toObject(FirestoreSavedAddress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
      } else {
        Result.success(null)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docPath)
      Result.failure(e)
    }
  }

  suspend fun saveServiceArea(
    area: com.example.data.model.ServiceArea,
    stateCode: String = "",
    districtCode: String = "",
    subDistrictCode: String = "",
    pinCode: String = ""
  ): Result<Unit> {
    val safeId = area.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "area_default" }
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/serviceAreas/$safeId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("serviceAreas").document(safeId)
      docPath = docRef.path
      val existing = docRef.get().await()
      val safeRadius = area.radiusKm.coerceIn(1, 100)
      val payload = mutableMapOf<String, Any?>(
        "label" to area.label.trim().ifEmpty { "Service Area" }.take(100),
        "stateCode" to stateCode.take(16),
        "districtCode" to districtCode.take(16),
        "subDistrictCode" to subDistrictCode.take(16),
        "pinCode" to pinCode.filter { it.isDigit() }.take(6),
        "latitude" to area.latitude.coerceIn(-90.0, 90.0),
        "longitude" to area.longitude.coerceIn(-180.0, 180.0),
        "radiusKm" to safeRadius,
        "isPrimary" to area.isPrimary,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!existing.exists()) {
        payload["userId"] = uid
        payload["createdAt"] = FieldValue.serverTimestamp()
        docRef.set(payload.filterValues { it != null }).await()
      } else {
        docRef.update(payload.filterValues { it != null }).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun getServiceAreas(): Result<List<FirestoreServiceArea>> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/serviceAreas"
    return try {
      val uid = requireUserId()
      val col = db.collection("users").document(uid).collection("serviceAreas")
      docPath = col.path
      val snap = col.get().await()
      Result.success(snap.toObjects(FirestoreServiceArea::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteServiceArea(areaId: String): Result<Unit> {
    val safeId = areaId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/serviceAreas/$safeId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("serviceAreas").document(safeId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  fun observeBookings(): Flow<List<FirestoreBooking>> = flow {
    val uid = requireUserId()
    val path = "users/$uid/bookings"
    emitAll(
      db.collection("users").document(uid).collection("bookings")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(FirestoreBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun createBooking(
    categoryId: String,
    title: String,
    amountInr: Double,
    addressLabel: String? = null,
  ): Result<String> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookings"
    return try {
      val uid = requireUserId()
      val safeTitle = title.trim()
      val safeCategory = categoryId.trim()
      require(safeCategory.isNotEmpty() && safeCategory.length <= 64) { "Invalid categoryId" }
      require(safeTitle.isNotEmpty() && safeTitle.length <= 140) { "Booking title must be 1–140 characters" }
      require(amountInr >= 0.0 && amountInr <= 10_000_000.0) { "Invalid booking amount" }

      val docRef = db.collection("users").document(uid).collection("bookings").document()
      docPath = docRef.path
      val payload = mutableMapOf<String, Any?>(
        "userId" to uid,
        "categoryId" to safeCategory,
        "title" to safeTitle,
        "status" to "pending",
        "amountInr" to amountInr,
        "addressLabel" to addressLabel?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateBookingStatus(bookingId: String, newStatus: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookings/$bookingId"
    return try {
      val uid = requireUserId()
      require(bookingId.isNotBlank()) { "Booking ID must not be blank" }
      require(newStatus in ALLOWED_BOOKING_STATUSES) { "Unsupported booking status: $newStatus" }

      val docRef = db.collection("users").document(uid).collection("bookings").document(bookingId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "status" to newStatus,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteBooking(bookingId: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookings/$bookingId"
    return try {
      val uid = requireUserId()
      require(bookingId.isNotBlank()) { "Booking ID must not be blank" }
      val docRef = db.collection("users").document(uid).collection("bookings").document(bookingId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
