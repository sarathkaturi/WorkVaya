package com.example.data.location

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.Locale

/**
 * Lightweight, indexed offline-first repository backed by official LGD JSON assets
 * (app/src/main/assets/lgd/) originating from Ministry of Panchayati Raj (lgdirectory.gov.in).
 *
 * Uses stable LGD numeric codes for all parent-child relationships so duplicate names
 * across states or districts never collide.
 */
object IndiaLgdRepository {

  private val loadMutex = Mutex()
  @Volatile
  private var isLoaded = false

  private var statesList: List<LgdState> = emptyList()
  private var stateByCode: Map<String, LgdState> = emptyMap()
  private var districtsByState: Map<String, List<LgdDistrict>> = emptyMap()
  private var districtByCode: Map<String, LgdDistrict> = emptyMap()
  private var subDistrictsByDistrict: Map<String, List<LgdSubDistrict>> = emptyMap()
  private var metaInfo: LgdDatasetMeta? = null

  /**
   * Loads and indexes all LGD JSON files off the main thread once per process.
   */
  suspend fun ensureLoaded(context: Context): Unit = withContext(Dispatchers.IO) {
    if (isLoaded) return@withContext
    loadMutex.withLock {
      if (isLoaded) return@withLock
      val assets = context.applicationContext.assets
      val parsedStates = assets.open("lgd/states.json").use { parseStates(it) }
      val parsedDistricts = assets.open("lgd/districts.json").use { parseDistricts(it) }
      val parsedSubDistricts = assets.open("lgd/subdistricts.json").use { parseSubDistricts(it) }
      val parsedMeta = try {
        assets.open("lgd/meta.json").use { parseMeta(it) }
      } catch (_: Exception) {
        null
      }
      applyParsedData(parsedStates, parsedDistricts, parsedSubDistricts, parsedMeta)
    }
  }

  /**
   * Allows JVM unit tests to load the exact bundled LGD JSON streams without an Android Context.
   */
  fun loadFromStreamsForTest(
    statesStream: InputStream,
    districtsStream: InputStream,
    subDistrictsStream: InputStream,
    metaStream: InputStream? = null
  ) {
    val parsedStates = statesStream.use { parseStates(it) }
    val parsedDistricts = districtsStream.use { parseDistricts(it) }
    val parsedSubDistricts = subDistrictsStream.use { parseSubDistricts(it) }
    val parsedMeta = metaStream?.use { parseMeta(it) }
    applyParsedData(parsedStates, parsedDistricts, parsedSubDistricts, parsedMeta)
  }

  private fun applyParsedData(
    states: List<LgdState>,
    districts: List<LgdDistrict>,
    subDistricts: List<LgdSubDistrict>,
    meta: LgdDatasetMeta?
  ) {
    statesList = states.sortedBy { it.name.lowercase(Locale.ROOT) }
    stateByCode = statesList.associateBy { it.code }
    districtsByState = districts
      .groupBy { it.stateCode }
      .mapValues { (_, list) -> list.sortedBy { it.name.lowercase(Locale.ROOT) } }
    districtByCode = districts.associateBy { it.code }
    subDistrictsByDistrict = subDistricts
      .groupBy { it.districtCode }
      .mapValues { (_, list) -> list.sortedBy { it.name.lowercase(Locale.ROOT) } }
    metaInfo = meta
    isLoaded = true
  }

  fun isReady(): Boolean = isLoaded
  fun meta(): LgdDatasetMeta? = metaInfo

  fun allStates(): List<LgdState> = statesList

  fun stateByCode(code: String): LgdState? = stateByCode[code]

  fun districtsForState(stateCode: String): List<LgdDistrict> =
    if (stateCode.isBlank()) emptyList() else districtsByState[stateCode].orEmpty()

  fun districtByCode(code: String): LgdDistrict? = districtByCode[code]

  fun subDistrictsForDistrict(districtCode: String): List<LgdSubDistrict> =
    if (districtCode.isBlank()) emptyList() else subDistrictsByDistrict[districtCode].orEmpty()

  fun findStateByName(rawName: String): LgdState? {
    val norm = normalizeName(rawName)
    if (norm.isBlank()) return null
    return statesList.firstOrNull { normalizeName(it.name) == norm }
      ?: statesList.firstOrNull {
        val candidate = normalizeName(it.name)
        candidate.contains(norm) || norm.contains(candidate)
      }
      ?: aliasStateCode(norm)?.let { stateByCode[it] }
  }

  fun findDistrictByName(stateCode: String, rawName: String): LgdDistrict? {
    val norm = normalizeName(rawName)
    if (norm.isBlank() || stateCode.isBlank()) return null
    val list = districtsForState(stateCode)
    return list.firstOrNull { normalizeName(it.name) == norm }
      ?: list.firstOrNull {
        val candidate = normalizeName(it.name)
        (candidate.length >= 4 && norm.contains(candidate)) || (norm.length >= 4 && candidate.contains(norm))
      }
  }

  fun findSubDistrictByName(districtCode: String, rawName: String): LgdSubDistrict? {
    val norm = normalizeName(rawName)
    if (norm.isBlank() || districtCode.isBlank()) return null
    val list = subDistrictsForDistrict(districtCode)
    return list.firstOrNull { normalizeName(it.name) == norm }
      ?: list.firstOrNull {
        val candidate = normalizeName(it.name)
        (candidate.length >= 4 && norm.contains(candidate)) || (norm.length >= 4 && candidate.contains(norm))
      }
  }

  /**
   * Resolves stable LGD codes for a human-readable state/district/subdistrict tuple.
   */
  fun resolveCodes(
    stateName: String,
    districtName: String = "",
    subDistrictName: String = ""
  ): Triple<LgdState?, LgdDistrict?, LgdSubDistrict?> {
    val state = findStateByName(stateName)
    val district = if (state != null && districtName.isNotBlank()) findDistrictByName(state.code, districtName) else null
    val subDistrict = if (district != null && subDistrictName.isNotBlank()) findSubDistrictByName(district.code, subDistrictName) else null
    return Triple(state, district, subDistrict)
  }

  private fun normalizeName(input: String): String {
    return input
      .lowercase(Locale.ROOT)
      .replace("(ut)", "")
      .replace("(nct)", "")
      .replace("mandal", "")
      .replace("taluk", "")
      .replace("taluka", "")
      .replace("tehsil", "")
      .replace("district", "")
      .replace("nct of ", "")
      .replace("&", "and")
      .replace(Regex("[^a-z0-9\\s]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  private fun aliasStateCode(norm: String): String? = when (norm) {
    "delhi", "new delhi" -> statesList.firstOrNull { it.name.contains("Delhi", ignoreCase = true) }?.code
    "odisha", "orissa" -> statesList.firstOrNull { it.name.equals("Odisha", ignoreCase = true) }?.code
    "uttarakhand", "uttaranchal" -> statesList.firstOrNull { it.name.equals("Uttarakhand", ignoreCase = true) }?.code
    "pondicherry", "puducherry" -> statesList.firstOrNull { it.name.equals("Puducherry", ignoreCase = true) }?.code
    "daman and diu", "dadra and nagar haveli" -> statesList.firstOrNull { it.name.contains("Dadra", ignoreCase = true) }?.code
    "jammu and kashmir", "j and k" -> statesList.firstOrNull { it.name.contains("Jammu", ignoreCase = true) }?.code
    "andaman and nicobar" -> statesList.firstOrNull { it.name.contains("Andaman", ignoreCase = true) }?.code
    else -> null
  }

  private fun parseStates(stream: InputStream): List<LgdState> {
    val arr = JSONArray(stream.bufferedReader().use { it.readText() })
    return buildList(arr.length()) {
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        add(
          LgdState(
            code = o.optString("code"),
            name = o.optString("name"),
            localName = o.optString("name_local"),
            type = o.optString("type", "S"),
            census2011Code = o.optString("census_2011_code")
          )
        )
      }
    }
  }

  private fun parseDistricts(stream: InputStream): List<LgdDistrict> {
    val arr = JSONArray(stream.bufferedReader().use { it.readText() })
    return buildList(arr.length()) {
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        add(
          LgdDistrict(
            code = o.optString("code"),
            name = o.optString("name"),
            stateCode = o.optString("state_code")
          )
        )
      }
    }
  }

  private fun parseSubDistricts(stream: InputStream): List<LgdSubDistrict> {
    val arr = JSONArray(stream.bufferedReader().use { it.readText() })
    return buildList(arr.length()) {
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        add(
          LgdSubDistrict(
            code = o.optString("code"),
            name = o.optString("name"),
            stateCode = o.optString("state_code"),
            districtCode = o.optString("district_code")
          )
        )
      }
    }
  }

  private fun parseMeta(stream: InputStream): LgdDatasetMeta {
    val o = JSONObject(stream.bufferedReader().use { it.readText() })
    val counts = o.optJSONObject("row_counts")
    return LgdDatasetMeta(
      sourceDate = o.optString("source_date"),
      sourceName = o.optString("source"),
      lgdUrl = o.optString("lgd_url"),
      license = o.optString("license"),
      stateCount = counts?.optInt("states") ?: 0,
      districtCount = counts?.optInt("districts") ?: 0,
      subDistrictCount = counts?.optInt("subdistricts") ?: 0
    )
  }
}
