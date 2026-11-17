package dev.patronhubdevs.weather.domain

data class ProviderInfo(
    val name: String,
    val attributionText: String,
    val attributionUrl: String,
    val supportsAirQuality: Boolean,
    val supportsOfficialAlerts: Boolean,
)

/** Provider abstraction: swap Open-Meteo for another source by implementing this interface. */
interface WeatherProvider {
    val info: ProviderInfo

    /** @throws dev.patronhubdevs.weather.core.common.WeatherException on any failure. */
    suspend fun fetch(latitude: Double, longitude: Double): WeatherBundle
}

/** Hook so core code can refresh widgets without depending on Glance. */
interface WidgetRefresher {
    suspend fun updateAll()
}

/** Hook so core code can raise notifications without depending on the Android framework. */
interface AlertNotifier {
    /** @return true when the notification was actually posted. */
    fun notify(place: Place, alert: AlertCandidate): Boolean
}
