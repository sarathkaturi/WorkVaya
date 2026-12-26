package com.example.data.location

/**
 * Authoritative Local Government Directory (LGD) administrative units.
 * Source: Ministry of Panchayati Raj — https://lgdirectory.gov.in/ (GODL-India).
 */
data class LgdState(
  val code: String,
  val name: String,
  val localName: String = "",
  val type: String = "S", // S = State, U = Union Territory
  val census2011Code: String = ""
) {
  val isUnionTerritory: Boolean get() = type.equals("U", ignoreCase = true)
  val displayLabel: String get() = if (isUnionTerritory && !name.contains("UT")) "$name (UT)" else name
}

data class LgdDistrict(
  val code: String,
  val name: String,
  val stateCode: String
)

data class LgdSubDistrict(
  val code: String,
  val name: String,
  val stateCode: String,
  val districtCode: String
)

/**
 * Post office / village / locality match returned by the authoritative India Post PIN directory.
 * Never fabricates street address, house number, or landmark.
 */
data class PinCodeMatch(
  val pinCode: String,
  val postOfficeName: String,
  val branchType: String = "",
  val deliveryStatus: String = "",
  val blockOrMandal: String = "",
  val districtName: String = "",
  val stateName: String = "",
  val stateCode: String = "",
  val districtCode: String = "",
  val subDistrictCode: String = ""
) {
  val areaLabel: String
    get() = listOfNotNull(
      postOfficeName.takeIf { it.isNotBlank() },
      blockOrMandal.takeIf { it.isNotBlank() && !it.equals(postOfficeName, ignoreCase = true) }
    ).joinToString(", ")
}

sealed interface PinLookupResult {
  data class Success(
    val pinCode: String,
    val matches: List<PinCodeMatch>,
    val fromCache: Boolean = false
  ) : PinLookupResult

  data class InvalidPin(val message: String) : PinLookupResult
  data class NotFound(val pinCode: String, val message: String) : PinLookupResult
  data class NetworkError(val message: String) : PinLookupResult
}

data class GeoPointResult(
  val latitude: Double,
  val longitude: Double,
  val displayName: String = "",
  val state: String = "",
  val district: String = "",
  val subDistrict: String = "",
  val locality: String = "",
  val pinCode: String = ""
)

data class LgdDatasetMeta(
  val sourceDate: String,
  val sourceName: String,
  val lgdUrl: String,
  val license: String,
  val stateCount: Int,
  val districtCount: Int,
  val subDistrictCount: Int
)
