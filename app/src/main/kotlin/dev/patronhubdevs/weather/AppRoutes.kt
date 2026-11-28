package dev.patronhubdevs.weather

object AppRoutes {
    const val TODAY = "today"
    const val FORECAST = "forecast"
    const val RADAR = "radar"
    const val LOCATIONS = "locations"
    const val SETTINGS = "settings"
    /** Sub-screen of Settings (Settings → About); not a top-level tab and not a deep-link target. */
    const val ABOUT = "about"
    val all = listOf(TODAY, FORECAST, RADAR, LOCATIONS, SETTINGS)
}
