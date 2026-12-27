package com.example.ui.common

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.location.IndiaLgdRepository
import com.example.data.location.IndiaPinCodeService
import com.example.data.location.PinCodeMatch
import com.example.data.location.PinLookupResult
import com.example.data.model.ServiceArea
import com.example.data.model.UserLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

data class MapPin(
  val id: String,
  val title: String,
  val latitude: Double,
  val longitude: Double
)

sealed class LocationDetectResult {
  data class Success(val location: UserLocation) : LocationDetectResult()
  data object PermissionDenied : LocationDetectResult()
  data object LocationServicesDisabled : LocationDetectResult()
  data class Unavailable(val message: String) : LocationDetectResult()
}

/**
 * Checks runtime location permissions, verifies device location services are enabled,
 * requests a fresh GPS/network fix (using FusedLocationProviderClient with Android
 * LocationManager fallback and retry), and reverse-geocodes into [UserLocation].
 */
suspend fun detectCurrentLocationDetailed(context: Context): LocationDetectResult = withContext(Dispatchers.IO) {
  val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
  val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
  if (!fineGranted && !coarseGranted) return@withContext LocationDetectResult.PermissionDenied

  val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    ?: return@withContext LocationDetectResult.Unavailable("Location service is unavailable on this device.")

  if (!LocationManagerCompat.isLocationEnabled(manager)) {
    return@withContext LocationDetectResult.LocationServicesDisabled
  }

  val loc = acquireFreshLocation(context, manager, fineGranted)
    ?: return@withContext LocationDetectResult.Unavailable(
      "Could not obtain a GPS fix in time. Move to an open area, or use PIN code / map selection."
    )

  var city = ""
  var district = ""
  var state = ""
  var pin = ""
  var mandal = ""

  val addr = reverseGeocodeAndroid(context, loc.latitude, loc.longitude)
  if (addr != null) {
    city = addr.subLocality ?: addr.locality ?: ""
    district = addr.subAdminArea ?: addr.locality ?: ""
    mandal = addr.subLocality ?: ""
    state = addr.adminArea ?: ""
    pin = addr.postalCode?.filter { it.isDigit() }?.take(6) ?: ""
  }

  if (state.isBlank() || district.isBlank() || mandal.isBlank() || city.isBlank() || pin.isBlank()) {
    val nom = IndiaPinCodeService.reverseGeocodeNominatim(loc.latitude, loc.longitude)
    if (nom != null) {
      if (state.isBlank()) state = nom.state
      if (district.isBlank()) district = nom.district
      if (mandal.isBlank()) mandal = nom.subDistrict
      if (city.isBlank()) city = nom.locality
      if (pin.isBlank()) pin = nom.pinCode
    }
  }

  IndiaLgdRepository.ensureLoaded(context)
  val (lgdState, lgdDist, lgdSub) = IndiaLgdRepository.resolveCodes(
    stateName = state,
    districtName = district,
    subDistrictName = mandal
  )

  LocationDetectResult.Success(
    UserLocation(
      country = "India",
      state = lgdState?.name ?: state,
      district = lgdDist?.name ?: district,
      cityOrVillage = city.ifBlank { if (state.isBlank()) "Current GPS Area" else district },
      mandalOrTaluk = lgdSub?.name ?: mandal,
      pinCode = pin,
      stateCode = lgdState?.code.orEmpty(),
      districtCode = lgdDist?.code.orEmpty(),
      subDistrictCode = lgdSub?.code.orEmpty(),
      latitude = loc.latitude,
      longitude = loc.longitude,
      isConfirmed = true
    )
  )
}

suspend fun detectCurrentLocation(context: Context): UserLocation? {
  return (detectCurrentLocationDetailed(context) as? LocationDetectResult.Success)?.location
}

@SuppressLint("MissingPermission")
private suspend fun acquireFreshLocation(
  context: Context,
  manager: LocationManager,
  fineGranted: Boolean
): Location? {
  val playServicesAvailable = runCatching {
    GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
  }.getOrDefault(false)

  // Attempt 1 & 2 via FusedLocationProviderClient when available
  if (playServicesAvailable) {
    val primaryPriority = if (fineGranted) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
    fetchFusedCurrentLocation(context, primaryPriority, timeoutMs = 7_000L)?.let { return it }

    // Retry with balanced power accuracy (faster network/cell/Wi-Fi fix if GPS indoors timed out)
    if (fineGranted) {
      fetchFusedCurrentLocation(context, Priority.PRIORITY_BALANCED_POWER_ACCURACY, timeoutMs = 5_000L)?.let { return it }
    }
  }

  // Fallback to Android LocationManager active updates (GPS first if fine, then Network)
  val activeProviders = buildList {
    if (fineGranted && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
      add(LocationManager.GPS_PROVIDER)
    }
    if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
      add(LocationManager.NETWORK_PROVIDER)
    }
  }
  for (provider in activeProviders) {
    fetchLocationManagerUpdate(manager, provider, timeoutMs = 6_000L)?.let { return it }
  }

  // Final fallback: most recent cached fix only if fresh methods returned nothing
  val allProviders = buildList {
    if (fineGranted) add(LocationManager.GPS_PROVIDER)
    add(LocationManager.NETWORK_PROVIDER)
    add(LocationManager.PASSIVE_PROVIDER)
  }
  var best: Location? = null
  for (provider in allProviders) {
    try {
      if (manager.isProviderEnabled(provider)) {
        val loc = manager.getLastKnownLocation(provider)
        if (loc != null && (best == null || loc.time > best.time || (loc.time == best.time && loc.accuracy < best.accuracy))) {
          best = loc
        }
      }
    } catch (_: SecurityException) {
      // Ignore unauthorized provider
    }
  }
  return best
}

@SuppressLint("MissingPermission")
private suspend fun fetchFusedCurrentLocation(
  context: Context,
  priority: Int,
  timeoutMs: Long
): Location? = withTimeoutOrNull(timeoutMs) {
  val client = LocationServices.getFusedLocationProviderClient(context)
  val cts = CancellationTokenSource()
  val request = CurrentLocationRequest.Builder()
    .setPriority(priority)
    .setMaxUpdateAgeMillis(0L)
    .setDurationMillis(timeoutMs - 500L)
    .build()

  val direct = suspendCancellableCoroutine<Location?> { cont ->
    cont.invokeOnCancellation { cts.cancel() }
    client.getCurrentLocation(request, cts.token)
      .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
      .addOnFailureListener { if (cont.isActive) cont.resume(null) }
  }
  if (direct != null) return@withTimeoutOrNull direct

  // Secondary fused attempt using single-update LocationRequest
  suspendCancellableCoroutine<Location?> { cont ->
    val req = LocationRequest.Builder(priority, 1_000L)
      .setMaxUpdates(1)
      .setDurationMillis(timeoutMs - 500L)
      .build()
    val callback = object : LocationCallback() {
      override fun onLocationResult(result: LocationResult) {
        client.removeLocationUpdates(this)
        if (cont.isActive) cont.resume(result.lastLocation)
      }
    }
    cont.invokeOnCancellation { client.removeLocationUpdates(callback) }
    try {
      client.requestLocationUpdates(req, callback, Looper.getMainLooper())
        .addOnFailureListener {
          client.removeLocationUpdates(callback)
          if (cont.isActive) cont.resume(null)
        }
    } catch (_: Exception) {
      if (cont.isActive) cont.resume(null)
    }
  }
}

@SuppressLint("MissingPermission")
private suspend fun fetchLocationManagerUpdate(
  manager: LocationManager,
  provider: String,
  timeoutMs: Long
): Location? = withTimeoutOrNull(timeoutMs) {
  suspendCancellableCoroutine { cont ->
    val listener = object : LocationListener {
      override fun onLocationChanged(location: Location) {
        manager.removeUpdates(this)
        if (cont.isActive) cont.resume(location)
      }
      override fun onProviderDisabled(provider: String) {
        manager.removeUpdates(this)
        if (cont.isActive) cont.resume(null)
      }
    }
    cont.invokeOnCancellation { manager.removeUpdates(listener) }
    try {
      manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
    } catch (_: Exception) {
      if (cont.isActive) cont.resume(null)
    }
  }
}

private suspend fun reverseGeocodeAndroid(context: Context, lat: Double, lng: Double): Address? {
  if (!Geocoder.isPresent()) return null
  val geocoder = Geocoder(context, Locale.getDefault())
  return try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      withTimeoutOrNull(4_000L) {
        suspendCancellableCoroutine { cont ->
          geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
            override fun onGeocode(addresses: MutableList<Address>) {
              if (cont.isActive) cont.resume(addresses.firstOrNull())
            }
            override fun onError(errorMessage: String?) {
              if (cont.isActive) cont.resume(null)
            }
          })
        }
      }
    } else {
      @Suppress("DEPRECATION")
      geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
    }
  } catch (_: Exception) {
    null
  }
}

/**
 * Generates a geodesic circle polygon approximating [radiusKm] around ([lat], [lng]).
 */
private fun circlePolygon(lat: Double, lng: Double, radiusKm: Int, segments: Int = 48): Polygon {
  val earthRadiusKm = 6371.0
  val dLat = (radiusKm / earthRadiusKm) * (180.0 / PI)
  val dLng = dLat / cos(lat * PI / 180.0).coerceAtLeast(0.1)
  val ring = mutableListOf<Point>()
  for (i in 0..segments) {
    val angle = 2.0 * PI * i / segments
    ring.add(Point.fromLngLat(lng + dLng * cos(angle), lat + dLat * sin(angle)))
  }
  return Polygon.fromLngLats(listOf(ring))
}

/**
 * MapLibre + OpenStreetMap (OpenFreeMap) interactive map view.
 * No Google Maps API key or billing required; includes required OSM attribution.
 */
@Composable
fun WorkvayaMapLibreView(
  centerLatitude: Double?,
  centerLongitude: Double?,
  radiusKm: Int? = null,
  pins: List<MapPin> = emptyList(),
  modifier: Modifier = Modifier,
  onLocationPicked: ((Double, Double) -> Unit)? = null
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var mapError by remember { mutableStateOf(false) }
  var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }

  // World-safe center fallback to geographic center of India ONLY for viewport framing when unset
  val frameLat = centerLatitude ?: 20.5937
  val frameLng = centerLongitude ?: 78.9629
  val hasExplicitCenter = centerLatitude != null && centerLongitude != null

  val mapView = remember {
    try {
      MapLibre.getInstance(context.applicationContext)
      MapView(context).apply { onCreate(null) }
    } catch (_: Throwable) {
      mapError = true
      null
    }
  }

  DisposableEffect(lifecycleOwner, mapView) {
    if (mapView == null) return@DisposableEffect onDispose { }
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> mapView.onStart()
        Lifecycle.Event.ON_RESUME -> mapView.onResume()
        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
        Lifecycle.Event.ON_STOP -> mapView.onStop()
        Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      try {
        mapView.onDestroy()
      } catch (_: Throwable) {
      }
    }
  }

  LaunchedEffect(mapInstance, centerLatitude, centerLongitude, radiusKm, pins) {
    val map = mapInstance ?: return@LaunchedEffect
    val style = map.style ?: return@LaunchedEffect
    updateOverlays(style, centerLatitude, centerLongitude, radiusKm, pins)
    val zoom = when {
      !hasExplicitCenter -> 4.2
      radiusKm != null && radiusKm <= 5 -> 12.2
      radiusKm != null && radiusKm <= 15 -> 10.6
      radiusKm != null && radiusKm <= 30 -> 9.6
      else -> 11.2
    }
    map.animateCamera(
      CameraUpdateFactory.newCameraPosition(
        CameraPosition.Builder()
          .target(LatLng(frameLat, frameLng))
          .zoom(zoom)
          .build()
      )
    )
  }

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant)
  ) {
    if (mapError || mapView == null) {
      Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Icon(Icons.Filled.Map, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text("Map preview unavailable offline", style = MaterialTheme.typography.titleSmall)
        Text(
          "You can still select your city, area, and service radius manually.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    } else {
      AndroidView(
        factory = {
          mapView.apply {
            getMapAsync { map ->
              mapInstance = map
              map.uiSettings.isAttributionEnabled = false
              map.uiSettings.isLogoEnabled = false
              map.setStyle(Style.Builder().fromUri(OPENFREEMAP_STYLE_URL)) { style ->
                updateOverlays(style, centerLatitude, centerLongitude, radiusKm, pins)
              }
              map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                  CameraPosition.Builder()
                    .target(LatLng(frameLat, frameLng))
                    .zoom(if (hasExplicitCenter) 11.0 else 4.2)
                    .build()
                )
              )
              if (onLocationPicked != null) {
                map.addOnMapClickListener { latLng ->
                  onLocationPicked(latLng.latitude, latLng.longitude)
                  true
                }
              }
            }
          }
        },
        modifier = Modifier.fillMaxSize()
      )
    }

    // Required OpenStreetMap attribution
    Surface(
      shape = RoundedCornerShape(topStart = 8.dp),
      color = Color.White.copy(alpha = 0.88f),
      modifier = Modifier.align(Alignment.BottomEnd)
    ) {
      Text(
        "© OpenStreetMap",
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFF333333),
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
      )
    }
  }
}

private fun updateOverlays(
  style: Style,
  centerLat: Double?,
  centerLng: Double?,
  radiusKm: Int?,
  pins: List<MapPin>
) {
  val radiusSourceId = "workvaya-radius-src"
  val radiusFillId = "workvaya-radius-fill"
  val radiusLineId = "workvaya-radius-line"
  val pinsSourceId = "workvaya-pins-src"
  val pinsLayerId = "workvaya-pins-layer"
  val centerSourceId = "workvaya-center-src"
  val centerLayerId = "workvaya-center-layer"

  val radiusFc = if (centerLat != null && centerLng != null && radiusKm != null && radiusKm > 0) {
    FeatureCollection.fromFeature(Feature.fromGeometry(circlePolygon(centerLat, centerLng, radiusKm)))
  } else {
    FeatureCollection.fromFeatures(emptyList())
  }
  val existingRadius = style.getSourceAs<GeoJsonSource>(radiusSourceId)
  if (existingRadius == null) {
    style.addSource(GeoJsonSource(radiusSourceId, radiusFc))
    style.addLayer(
      FillLayer(radiusFillId, radiusSourceId).withProperties(
        PropertyFactory.fillColor("#9C27B0"),
        PropertyFactory.fillOpacity(0.14f)
      )
    )
    style.addLayer(
      LineLayer(radiusLineId, radiusSourceId).withProperties(
        PropertyFactory.lineColor("#C62828"),
        PropertyFactory.lineWidth(2.0f)
      )
    )
  } else {
    existingRadius.setGeoJson(radiusFc)
  }

  val pinsFc = FeatureCollection.fromFeatures(
    pins.map { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) }
  )
  val existingPins = style.getSourceAs<GeoJsonSource>(pinsSourceId)
  if (existingPins == null) {
    style.addSource(GeoJsonSource(pinsSourceId, pinsFc))
    style.addLayer(
      CircleLayer(pinsLayerId, pinsSourceId).withProperties(
        PropertyFactory.circleRadius(6.5f),
        PropertyFactory.circleColor("#7B1FA2"),
        PropertyFactory.circleStrokeColor("#FFFFFF"),
        PropertyFactory.circleStrokeWidth(1.5f)
      )
    )
  } else {
    existingPins.setGeoJson(pinsFc)
  }

  val centerFc = if (centerLat != null && centerLng != null) {
    FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(centerLng, centerLat)))
  } else {
    FeatureCollection.fromFeatures(emptyList())
  }
  val existingCenter = style.getSourceAs<GeoJsonSource>(centerSourceId)
  if (existingCenter == null) {
    style.addSource(GeoJsonSource(centerSourceId, centerFc))
    style.addLayer(
      CircleLayer(centerLayerId, centerSourceId).withProperties(
        PropertyFactory.circleRadius(8.0f),
        PropertyFactory.circleColor("#C62828"),
        PropertyFactory.circleStrokeColor("#FFFFFF"),
        PropertyFactory.circleStrokeWidth(2.5f)
      )
    )
  } else {
    existingCenter.setGeoJson(centerFc)
  }
}

/**
 * Unified MapLibre + LGD Authoritative India Location & Service Area Dialog.
 * Supports:
 * - Complete LGD hierarchy (36 States/UTs -> 790 Districts -> 7,112 Sub-districts/Mandals/Taluks/Tehsils)
 * - Authoritative 6-digit India Post PIN lookup with multi-match picker & local cache
 * - Landmark & detailed address entry (never guessed from PIN code)
 * - GPS detection + manual MapLibre pin pick + OpenStreetMap Nominatim reverse/forward geocoding
 * - Provider service radius slider & multi-area management
 */
@Composable
fun LocationAndRadiusDialog(
  initialLocation: UserLocation,
  initialRadiusKm: Int = 25,
  isProviderMode: Boolean = false,
  existingServiceAreas: List<ServiceArea> = emptyList(),
  onSaveCustomerLocation: (UserLocation, Int) -> Unit,
  onAddServiceArea: ((ServiceArea) -> Unit)? = null,
  onRemoveServiceArea: ((String) -> Unit)? = null,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var lgdReady by remember { mutableStateOf(IndiaLgdRepository.isReady()) }
  var stateCode by remember { mutableStateOf(initialLocation.stateCode) }
  var stateName by remember { mutableStateOf(initialLocation.state) }
  var districtCode by remember { mutableStateOf(initialLocation.districtCode) }
  var districtName by remember { mutableStateOf(initialLocation.district) }
  var subDistrictCode by remember { mutableStateOf(initialLocation.subDistrictCode) }
  var subDistrictName by remember { mutableStateOf(initialLocation.mandalOrTaluk) }
  var locality by remember { mutableStateOf(initialLocation.cityOrVillage) }
  var postOffice by remember { mutableStateOf(initialLocation.postOffice) }
  var pin by remember { mutableStateOf(initialLocation.pinCode) }
  var landmark by remember { mutableStateOf(initialLocation.landmark) }
  var detailedAddress by remember { mutableStateOf(initialLocation.detailedAddress) }
  var latitude by remember { mutableStateOf(initialLocation.latitude) }
  var longitude by remember { mutableStateOf(initialLocation.longitude) }
  var radiusKm by remember { mutableIntStateOf(initialRadiusKm.coerceIn(2, 50)) }
  var areaLabel by remember { mutableStateOf("") }

  var statusMsg by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf("") }
  var detecting by remember { mutableStateOf(false) }
  var pinLoading by remember { mutableStateOf(false) }
  var pinMatches by remember { mutableStateOf<List<PinCodeMatch>>(emptyList()) }
  var localitiesLoading by remember { mutableStateOf(false) }
  var localitySuggestions by remember { mutableStateOf<List<PinCodeMatch>>(emptyList()) }

  LaunchedEffect(Unit) {
    IndiaLgdRepository.ensureLoaded(context)
    lgdReady = IndiaLgdRepository.isReady()
    if (stateCode.isBlank() && stateName.isNotBlank()) {
      val (st, dist, sub) = IndiaLgdRepository.resolveCodes(stateName, districtName, subDistrictName)
      if (st != null) { stateCode = st.code; stateName = st.name }
      if (dist != null) { districtCode = dist.code; districtName = dist.name }
      if (sub != null) { subDistrictCode = sub.code; subDistrictName = sub.name }
    }
  }

  LaunchedEffect(stateName, districtName, subDistrictName) {
    if (subDistrictName.length >= 3 && stateName.isNotBlank()) {
      localitiesLoading = true
      localitySuggestions = IndiaPinCodeService.lookupLocalitiesForSubDistrict(
        context = context,
        stateName = stateName,
        districtName = districtName,
        subDistrictName = subDistrictName
      )
      localitiesLoading = false
    } else {
      localitySuggestions = emptyList()
    }
  }

  val stateOptions = remember(lgdReady) {
    IndiaLgdRepository.allStates().map {
      SearchableOption(
        id = it.code,
        label = it.name,
        subtitle = buildString {
          append(if (it.isUnionTerritory) "Union Territory" else "State")
          if (it.localName.isNotBlank() && !it.localName.equals(it.name, ignoreCase = true)) {
            append(" • ${it.localName}")
          }
          append(" • LGD ${it.code}")
        }
      )
    }
  }

  val districtOptions = remember(lgdReady, stateCode) {
    IndiaLgdRepository.districtsForState(stateCode).map {
      SearchableOption(id = it.code, label = it.name, subtitle = "LGD ${it.code}")
    }
  }

  val subDistrictOptions = remember(lgdReady, districtCode) {
    IndiaLgdRepository.subDistrictsForDistrict(districtCode).map {
      SearchableOption(id = it.code, label = it.name, subtitle = "LGD ${it.code}")
    }
  }

  val localityOptions = remember(localitySuggestions) {
    localitySuggestions.map {
      SearchableOption(
        id = "${it.postOfficeName}|${it.pinCode}",
        label = it.postOfficeName,
        subtitle = listOfNotNull(
          it.blockOrMandal.takeIf { b -> b.isNotBlank() },
          it.pinCode.takeIf { p -> p.isNotBlank() }?.let { p -> "PIN $p" }
        ).joinToString(" • ")
      )
    }
  }

  fun applyPinMatch(match: PinCodeMatch) {
    if (match.stateName.isNotBlank()) stateName = match.stateName
    stateCode = match.stateCode
    if (match.districtName.isNotBlank()) districtName = match.districtName
    districtCode = match.districtCode
    if (match.blockOrMandal.isNotBlank()) {
      subDistrictName = match.blockOrMandal
      subDistrictCode = match.subDistrictCode
    }
    if (match.postOfficeName.isNotBlank()) {
      postOffice = match.postOfficeName
      locality = match.postOfficeName
    }
    pin = match.pinCode
    pinMatches = emptyList()
    errorMsg = ""
    statusMsg = "Applied ${match.postOfficeName} (${match.pinCode}). Enter landmark/street manually if needed."
    scope.launch {
      val geo = IndiaPinCodeService.forwardGeocodeIndia("${match.postOfficeName}, ${match.districtName}, ${match.pinCode}")
        ?: IndiaPinCodeService.forwardGeocodeIndia(match.pinCode)
      if (geo != null) {
        latitude = geo.latitude
        longitude = geo.longitude
      }
    }
  }

  fun runPinLookup() {
    errorMsg = ""
    statusMsg = ""
    pinMatches = emptyList()
    pinLoading = true
    scope.launch {
      when (val res = IndiaPinCodeService.lookupPin(context, pin)) {
        is PinLookupResult.Success -> {
          val src = if (res.fromCache) " (cached)" else ""
          if (res.matches.size == 1) {
            applyPinMatch(res.matches.first())
            statusMsg = "Auto-filled from India Post$src. Please confirm exact street/landmark."
          } else {
            pinMatches = res.matches
            statusMsg = "Found ${res.matches.size} areas for PIN ${res.pinCode}$src. Select your area below."
          }
        }
        is PinLookupResult.InvalidPin -> errorMsg = res.message
        is PinLookupResult.NotFound -> errorMsg = res.message
        is PinLookupResult.NetworkError -> errorMsg = res.message
      }
      pinLoading = false
    }
  }

  fun runDetect() {
    detecting = true
    statusMsg = ""
    errorMsg = ""
    scope.launch {
      when (val result = detectCurrentLocationDetailed(context)) {
        is LocationDetectResult.Success -> {
          val detected = result.location
          stateName = detected.state
          stateCode = detected.stateCode
          districtName = detected.district
          districtCode = detected.districtCode
          subDistrictName = detected.mandalOrTaluk
          subDistrictCode = detected.subDistrictCode
          locality = detected.cityOrVillage
          if (detected.pinCode.isNotBlank()) pin = detected.pinCode
          latitude = detected.latitude
          longitude = detected.longitude
          statusMsg = "GPS location detected. Verify fields and tap Save."
        }
        LocationDetectResult.PermissionDenied -> {
          errorMsg = "Location permission denied. Select your area manually or use PIN lookup."
        }
        LocationDetectResult.LocationServicesDisabled -> {
          errorMsg = "Device location services (GPS) are turned off. Enable Location in device settings, or enter a PIN code below."
        }
        is LocationDetectResult.Unavailable -> {
          errorMsg = result.message
        }
      }
      detecting = false
    }
  }

  val permLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { res ->
    val ok = res[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      res[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (ok) runDetect() else errorMsg = "Location permission denied. Select your area manually below."
  }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 660.dp)
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            if (isProviderMode) "Service Coverage Areas" else "India Location & Address",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }

        WorkvayaMapLibreView(
          centerLatitude = latitude,
          centerLongitude = longitude,
          radiusKm = radiusKm,
          modifier = Modifier.fillMaxWidth().height(165.dp),
          onLocationPicked = { lat, lng ->
            latitude = lat
            longitude = lng
            statusMsg = "Pinned: ${String.format(Locale.US, "%.4f, %.4f", lat, lng)}. Looking up area..."
            errorMsg = ""
            scope.launch {
              val rev = IndiaPinCodeService.reverseGeocodeNominatim(lat, lng)
              if (rev != null) {
                val (st, dist, sub) = IndiaLgdRepository.resolveCodes(rev.state, rev.district, rev.subDistrict)
                if (st != null) { stateCode = st.code; stateName = st.name } else if (rev.state.isNotBlank()) stateName = rev.state
                if (dist != null) { districtCode = dist.code; districtName = dist.name } else if (rev.district.isNotBlank()) districtName = rev.district
                if (sub != null) { subDistrictCode = sub.code; subDistrictName = sub.name } else if (rev.subDistrict.isNotBlank()) subDistrictName = rev.subDistrict
                if (rev.locality.isNotBlank()) locality = rev.locality
                if (rev.pinCode.isNotBlank()) pin = rev.pinCode
                statusMsg = "Map pin updated. Review and confirm your full address."
              }
            }
          }
        )

        OutlinedButton(
          onClick = {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (fine || coarse) runDetect()
            else permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
          },
          enabled = !detecting,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dialog_detect_location"),
          shape = RoundedCornerShape(12.dp)
        ) {
          if (detecting) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Detecting GPS...")
          } else {
            Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Detect Current GPS Location")
          }
        }

        // 6-digit Indian PIN code auto-fill
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = pin,
            onValueChange = {
              pin = it.filter { c -> c.isDigit() }.take(6)
              pinMatches = emptyList()
              errorMsg = ""
            },
            label = { Text("6-digit PIN Code") },
            modifier = Modifier.weight(1f).testTag("dialog_pin_input"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
          )
          Button(
            onClick = { runPinLookup() },
            enabled = !pinLoading && pin.length == 6,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(52.dp).testTag("dialog_pin_lookup")
          ) {
            if (pinLoading) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
              Text("Find")
            }
          }
        }

        if (pinMatches.size > 1) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                "Multiple areas share PIN $pin — choose one:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
              )
              pinMatches.forEach { m ->
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surface,
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { applyPinMatch(m) }
                ) {
                  Column(modifier = Modifier.padding(10.dp)) {
                    Text(m.postOfficeName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                      listOfNotNull(
                        m.blockOrMandal.takeIf { it.isNotBlank() },
                        m.districtName.takeIf { it.isNotBlank() },
                        m.stateName.takeIf { it.isNotBlank() },
                        m.branchType.takeIf { it.isNotBlank() }
                      ).joinToString(" • "),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }
        }

        if (statusMsg.isNotBlank()) {
          Text(statusMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        if (errorMsg.isNotBlank()) {
          Text(errorMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        // Complete LGD hierarchical cascading dropdowns
        SearchablePickerField(
          title = "State / Union Territory",
          selectedLabel = stateName,
          placeholder = "Select State / UT (36)",
          options = stateOptions,
          isLoading = !lgdReady,
          testTag = "picker_state",
          onSelected = { opt ->
            if (opt.id != stateCode) {
              stateCode = opt.id
              stateName = opt.label
              districtCode = ""
              districtName = ""
              subDistrictCode = ""
              subDistrictName = ""
              locality = ""
              postOffice = ""
            }
          }
        )

        SearchablePickerField(
          title = "District",
          selectedLabel = districtName,
          placeholder = if (stateCode.isBlank()) "Select a State first" else "Select District (${districtOptions.size})",
          options = districtOptions,
          enabled = stateCode.isNotBlank(),
          emptyMessage = "No districts found for this state.",
          testTag = "picker_district",
          onSelected = { opt ->
            if (opt.id != districtCode) {
              districtCode = opt.id
              districtName = opt.label
              subDistrictCode = ""
              subDistrictName = ""
              locality = ""
              postOffice = ""
            }
          }
        )

        SearchablePickerField(
          title = "Sub-district / Mandal / Taluk / Tehsil",
          selectedLabel = subDistrictName,
          placeholder = if (districtCode.isBlank()) "Select a District first" else "Select Mandal / Taluk (${subDistrictOptions.size})",
          options = subDistrictOptions,
          enabled = districtCode.isNotBlank(),
          emptyMessage = "No sub-districts listed for this district.",
          testTag = "picker_subdistrict",
          onSelected = { opt ->
            if (opt.id != subDistrictCode) {
              subDistrictCode = opt.id
              subDistrictName = opt.label
              locality = ""
              postOffice = ""
            }
          }
        )

        if (localityOptions.isNotEmpty() || localitiesLoading) {
          SearchablePickerField(
            title = "Post Office / Village / Town",
            selectedLabel = postOffice,
            placeholder = "Choose matching locality (${localityOptions.size})",
            options = localityOptions,
            isLoading = localitiesLoading,
            emptyMessage = "No postal localities found — type below.",
            testTag = "picker_locality",
            onSelected = { opt ->
              val picked = localitySuggestions.firstOrNull { "${it.postOfficeName}|${it.pinCode}" == opt.id }
              if (picked != null) {
                postOffice = picked.postOfficeName
                locality = picked.postOfficeName
                if (picked.pinCode.isNotBlank() && pin.isBlank()) pin = picked.pinCode
              }
            }
          )
        }

        OutlinedTextField(
          value = locality,
          onValueChange = { locality = it },
          label = { Text("Village / Town / Locality") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          singleLine = true
        )

        OutlinedTextField(
          value = landmark,
          onValueChange = { landmark = it },
          label = { Text("Landmark (optional, manual)") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          singleLine = true
        )

        OutlinedTextField(
          value = detailedAddress,
          onValueChange = { detailedAddress = it },
          label = { Text("House No. / Street / Detailed Address (private)") },
          supportingText = { Text("Stored privately under your account only.") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          minLines = 2
        )

        if (isProviderMode) {
          Text(
            "Service radius: $radiusKm km",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
          )
          Slider(
            value = radiusKm.toFloat(),
            onValueChange = { radiusKm = it.toInt().coerceIn(2, 50) },
            valueRange = 2f..50f
          )
        } else {
          Text("Search distance", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(5, 10, 25, 50)) { km ->
              FilterChip(
                selected = radiusKm == km,
                onClick = { radiusKm = km },
                label = { Text("$km km") },
                modifier = Modifier.heightIn(min = 48.dp)
              )
            }
          }
        }

        if (isProviderMode && onAddServiceArea != null) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          Text("Saved Service Areas (${existingServiceAreas.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          OutlinedTextField(
            value = areaLabel,
            onValueChange = { areaLabel = it },
            label = { Text("Area nickname (e.g., Madhapur Zone)") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
          )
          OutlinedButton(
            onClick = {
              val label = areaLabel.ifBlank { locality.ifBlank { subDistrictName.ifBlank { "Service Area" } } }
              onAddServiceArea(
                ServiceArea(
                  id = "area_${System.currentTimeMillis()}",
                  label = label,
                  latitude = latitude ?: 0.0,
                  longitude = longitude ?: 0.0,
                  radiusKm = radiusKm,
                  isPrimary = existingServiceAreas.isEmpty()
                )
              )
              areaLabel = ""
              statusMsg = "Added service area: $label ($radiusKm km)"
            },
            enabled = (locality.isNotBlank() || areaLabel.isNotBlank() || latitude != null),
            modifier = Modifier.fillMaxWidth().height(48.dp)
          ) {
            Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Service Area ($radiusKm km)")
          }

          existingServiceAreas.forEach { area ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(area.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                  Text("Radius: ${area.radiusKm} km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onRemoveServiceArea != null) {
                  IconButton(onClick = { onRemoveServiceArea(area.id) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove area", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }

        Text(
          "Directory: LGD (lgdirectory.gov.in) • Postal: India Post • Map: © OpenStreetMap",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp)
          ) { Text("Cancel") }
          Button(
            onClick = {
              val confirmed = locality.isNotBlank() || stateName.isNotBlank() || (latitude != null && longitude != null)
              onSaveCustomerLocation(
                UserLocation(
                  country = "India",
                  state = stateName,
                  district = districtName,
                  cityOrVillage = locality,
                  mandalOrTaluk = subDistrictName,
                  pinCode = pin,
                  stateCode = stateCode,
                  districtCode = districtCode,
                  subDistrictCode = subDistrictCode,
                  postOffice = postOffice,
                  landmark = landmark.trim(),
                  detailedAddress = detailedAddress.trim(),
                  latitude = latitude,
                  longitude = longitude,
                  isConfirmed = confirmed
                ),
                radiusKm
              )
              onDismiss()
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("dialog_save_location"),
            shape = RoundedCornerShape(12.dp)
          ) { Text("Confirm & Save") }
        }
      }
    }
  }
}
