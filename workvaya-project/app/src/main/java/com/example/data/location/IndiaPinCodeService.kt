package com.example.data.location

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Authoritative India Post PIN code lookup + OpenStreetMap Nominatim geocoding helper
 * with local SharedPreferences caching for low-data & rural reliability.
 *
 * Never guesses exact landmarks, street names, or house numbers from a PIN code.
 */
object IndiaPinCodeService {

  private const val PREFS_NAME = "workvaya_location_cache"
  private const val KEY_PIN_PREFIX = "pin_"
  private const val KEY_PO_PREFIX = "po_"
  private val INDIAN_PIN_REGEX = Regex("^[1-9][0-9]{5}$")

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .writeTimeout(8, TimeUnit.SECONDS)
      .build()
  }

  fun isValidIndianPin(pin: String): Boolean = INDIAN_PIN_REGEX.matches(pin.trim())

  /**
   * Parses raw JSON returned by https://api.postalpincode.in/pincode/{pin}
   * and maps matching areas to official LGD codes when available.
   */
  fun parsePinLookupJson(pin: String, rawJson: String): PinLookupResult {
    val cleanedPin = pin.trim()
    val root = try {
      JSONArray(rawJson)
    } catch (_: Exception) {
      return PinLookupResult.NetworkError("Unexpected response from the postal directory.")
    }
    if (root.length() == 0) {
      return PinLookupResult.NotFound(cleanedPin, "No postal records found for PIN $cleanedPin.")
    }
    val entry = root.getJSONObject(0)
    val status = entry.optString("Status")
    val message = entry.optString("Message")
    val offices = entry.optJSONArray("PostOffice")
    if (!status.equals("Success", ignoreCase = true) || offices == null || offices.length() == 0) {
      return PinLookupResult.NotFound(
        cleanedPin,
        message.ifBlank { "No matching areas found for PIN $cleanedPin." }
      )
    }

    val matches = buildList {
      for (i in 0 until offices.length()) {
        val o = offices.getJSONObject(i)
        val stateName = o.optString("State").trim()
        val districtName = o.optString("District").trim()
        val blockRaw = o.optString("Block").trim()
        val blockName = if (blockRaw.equals("NA", ignoreCase = true) || blockRaw.equals("null", ignoreCase = true)) "" else blockRaw
        val poName = o.optString("Name").trim()
        val branchType = o.optString("BranchType").trim()
        val deliveryStatus = o.optString("DeliveryStatus").trim()
        val (lgdState, lgdDistrict, lgdSub) = IndiaLgdRepository.resolveCodes(
          stateName = stateName,
          districtName = districtName,
          subDistrictName = blockName
        )
        add(
          PinCodeMatch(
            pinCode = o.optString("Pincode").trim().ifBlank { cleanedPin },
            postOfficeName = poName,
            branchType = branchType,
            deliveryStatus = deliveryStatus,
            blockOrMandal = blockName,
            districtName = lgdDistrict?.name ?: districtName,
            stateName = lgdState?.name ?: stateName,
            stateCode = lgdState?.code.orEmpty(),
            districtCode = lgdDistrict?.code.orEmpty(),
            subDistrictCode = lgdSub?.code.orEmpty()
          )
        )
      }
    }.distinctBy { "${it.postOfficeName}|${it.blockOrMandal}|${it.districtName}|${it.pinCode}" }
      .sortedBy { it.postOfficeName.lowercase() }

    return PinLookupResult.Success(pinCode = cleanedPin, matches = matches, fromCache = false)
  }

  /**
   * Looks up a 6-digit Indian PIN code with local cache first to save mobile data.
   */
  suspend fun lookupPin(context: Context, rawPin: String): PinLookupResult = withContext(Dispatchers.IO) {
    val pin = rawPin.trim()
    if (!isValidIndianPin(pin)) {
      return@withContext PinLookupResult.InvalidPin("Enter a valid 6-digit Indian PIN code (cannot start with 0).")
    }

    IndiaLgdRepository.ensureLoaded(context)

    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val cachedJson = prefs.getString("$KEY_PIN_PREFIX$pin", null)
    if (!cachedJson.isNullOrBlank()) {
      val parsed = parsePinLookupJson(pin, cachedJson)
      if (parsed is PinLookupResult.Success) {
        return@withContext parsed.copy(fromCache = true)
      }
    }

    try {
      val req = Request.Builder()
        .url("https://api.postalpincode.in/pincode/$pin")
        .header("User-Agent", "WORKVAYA-Android/1.0")
        .get()
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) {
          return@withContext PinLookupResult.NetworkError("Postal service returned HTTP ${resp.code}. Enter address details manually.")
        }
        val body = resp.body?.string().orEmpty()
        val parsed = parsePinLookupJson(pin, body)
        if (parsed is PinLookupResult.Success) {
          prefs.edit().putString("$KEY_PIN_PREFIX$pin", body).apply()
        }
        parsed
      }
    } catch (_: Exception) {
      PinLookupResult.NetworkError("Unable to reach the postal directory. Check your connection or fill the fields manually.")
    }
  }

  /**
   * Loads authoritative India Post localities/post offices matching a selected subdistrict/mandal
   * and filters strictly to the selected state/district when available. Cached for low-data usage.
   */
  suspend fun lookupLocalitiesForSubDistrict(
    context: Context,
    stateName: String,
    districtName: String,
    subDistrictName: String
  ): List<PinCodeMatch> = withContext(Dispatchers.IO) {
    val query = subDistrictName.trim()
    if (query.length < 3) return@withContext emptyList()
    IndiaLgdRepository.ensureLoaded(context)

    val cacheKey = "$KEY_PO_PREFIX${stateName.lowercase()}|${districtName.lowercase()}|${query.lowercase()}"
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val rawBody = prefs.getString(cacheKey, null) ?: try {
      val encoded = URLEncoder.encode(query, "UTF-8")
      val req = Request.Builder()
        .url("https://api.postalpincode.in/postoffice/$encoded")
        .header("User-Agent", "WORKVAYA-Android/1.0")
        .get()
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) {
          val text = resp.body?.string().orEmpty()
          if (text.isNotBlank()) prefs.edit().putString(cacheKey, text).apply()
          text
        } else ""
      }
    } catch (_: Exception) {
      ""
    }
    if (rawBody.isBlank()) return@withContext emptyList()
    val parsed = parsePinLookupJson("", rawBody)
    if (parsed !is PinLookupResult.Success) return@withContext emptyList()

    val stateNorm = stateName.lowercase()
    val distNorm = districtName.lowercase()
    val strictlyFiltered = parsed.matches.filter { m ->
      val stateOk = stateNorm.isBlank() || m.stateName.lowercase().contains(stateNorm) || stateNorm.contains(m.stateName.lowercase())
      val distOk = distNorm.isBlank() || m.districtName.lowercase().contains(distNorm) || distNorm.contains(m.districtName.lowercase())
      stateOk && distOk
    }
    if (strictlyFiltered.isNotEmpty()) {
      strictlyFiltered.sortedBy { it.postOfficeName.lowercase() }
    } else {
      parsed.matches.filter { m ->
        stateNorm.isBlank() || m.stateName.lowercase().contains(stateNorm) || stateNorm.contains(m.stateName.lowercase())
      }.sortedBy { it.postOfficeName.lowercase() }
    }
  }

  /**
   * Reverse-geocodes coordinates via OpenStreetMap Nominatim when Android's Geocoder is unavailable.
   */
  suspend fun reverseGeocodeNominatim(lat: Double, lng: Double): GeoPointResult? = withContext(Dispatchers.IO) {
    try {
      val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lng&addressdetails=1&zoom=16"
      val req = Request.Builder()
        .url(url)
        .header("User-Agent", "WORKVAYA-Android/1.0 (https://workvaya.in)")
        .get()
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@withContext null
        val json = JSONObject(resp.body?.string().orEmpty())
        val addr = json.optJSONObject("address") ?: return@withContext null
        val locality = addr.optString("suburb")
          .ifBlank { addr.optString("neighbourhood") }
          .ifBlank { addr.optString("village") }
          .ifBlank { addr.optString("town") }
          .ifBlank { addr.optString("city") }
        val subDistrict = addr.optString("county")
          .ifBlank { addr.optString("state_district") }
          .ifBlank { addr.optString("city_district") }
        val district = addr.optString("state_district")
          .ifBlank { addr.optString("city") }
          .ifBlank { addr.optString("county") }
        val state = addr.optString("state")
        val pin = addr.optString("postcode").filter { it.isDigit() }.take(6)
        GeoPointResult(
          latitude = lat,
          longitude = lng,
          displayName = json.optString("display_name"),
          state = state,
          district = district,
          subDistrict = subDistrict,
          locality = locality,
          pinCode = pin
        )
      }
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Forward-geocodes a PIN code or area label in India via OpenStreetMap Nominatim to center MapLibre.
   */
  suspend fun forwardGeocodeIndia(query: String): GeoPointResult? = withContext(Dispatchers.IO) {
    val q = query.trim()
    if (q.isBlank()) return@withContext null
    try {
      val encoded = URLEncoder.encode("$q, India", "UTF-8")
      val url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=in&q=$encoded"
      val req = Request.Builder()
        .url(url)
        .header("User-Agent", "WORKVAYA-Android/1.0 (https://workvaya.in)")
        .get()
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@withContext null
        val arr = JSONArray(resp.body?.string().orEmpty())
        if (arr.length() == 0) return@withContext null
        val o = arr.getJSONObject(0)
        val lat = o.optString("lat").toDoubleOrNull() ?: return@withContext null
        val lon = o.optString("lon").toDoubleOrNull() ?: return@withContext null
        GeoPointResult(latitude = lat, longitude = lon, displayName = o.optString("display_name"))
      }
    } catch (_: Exception) {
      null
    }
  }
}
