package com.example.data.model

import com.example.data.location.IndiaLgdRepository

/**
 * Compatibility facade backed exclusively by authoritative LGD datasets
 * (Ministry of Panchayati Raj — https://lgdirectory.gov.in/) loaded via [IndiaLgdRepository].
 * Never fabricates district or mandal lists.
 */
object IndiaLocations {
  val allStates: List<String>
    get() = IndiaLgdRepository.allStates().map { it.name }

  fun districtsFor(state: String): List<String> {
    val st = IndiaLgdRepository.findStateByName(state) ?: return emptyList()
    return IndiaLgdRepository.districtsForState(st.code).map { it.name }
  }

  fun subDistrictsFor(state: String, district: String): List<String> {
    val (_, dist, _) = IndiaLgdRepository.resolveCodes(stateName = state, districtName = district)
    return if (dist == null) emptyList() else IndiaLgdRepository.subDistrictsForDistrict(dist.code).map { it.name }
  }
}
