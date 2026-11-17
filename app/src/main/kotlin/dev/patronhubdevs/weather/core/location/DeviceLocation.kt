package dev.patronhubdevs.weather.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class DeviceFix(val latitude: Double, val longitude: Double)

/**
 * Foreground-only location. Uses BALANCED_POWER accuracy (city-level is all weather needs), so
 * approximate-only permission works. Background location is never requested.
 */
@Singleton
class DeviceLocationProvider @Inject constructor(@ApplicationContext private val context: Context) {

    fun hasPermission(): Boolean = granted(Manifest.permission.ACCESS_COARSE_LOCATION) || granted(Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasPreciseLocation(): Boolean = granted(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun currentFix(): DeviceFix? {
        if (!hasPermission()) return null
        try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val fresh = client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token).await()
            val loc = fresh ?: client.lastLocation.await()
            if (loc != null) return DeviceFix(loc.latitude, loc.longitude)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Play services missing/unavailable or a transient failure: fall back to the platform manager.
        }
        return platformLastKnown()
    }

    @SuppressLint("MissingPermission")
    private fun platformLastKnown(): DeviceFix? = try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        lm.getProviders(true)
            .mapNotNull { lm.getLastKnownLocation(it) }
            .maxByOrNull { it.time }
            ?.let { DeviceFix(it.latitude, it.longitude) }
    } catch (e: SecurityException) {
        null
    }
}

/** Best-effort place name via the platform Geocoder (may use the device's geocoding backend). */
@Singleton
class ReverseGeocoder @Inject constructor(@ApplicationContext private val context: Context) {

    /** @return (name, subtitle) or null if unavailable. */
    suspend fun lookup(latitude: Double, longitude: Double): Pair<String, String?>? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return try {
            val address = if (Build.VERSION.SDK_INT >= 33) {
                suspendCancellableCoroutine<android.location.Address?> { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) { cont.resume(addresses.firstOrNull()) }
                        override fun onError(errorMessage: String?) { cont.resume(null) }
                    })
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }
            }
            val found = address ?: return null
            val name = found.locality ?: found.subAdminArea ?: found.adminArea ?: return null
            name to found.countryName
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
}
