package dev.patronhubdevs.weather.core.common

class WeatherException(val kind: Kind, message: String, cause: Throwable? = null) : Exception(message, cause) {
    enum class Kind { NETWORK, SERVER, INVALID_DATA, UNKNOWN }
}
