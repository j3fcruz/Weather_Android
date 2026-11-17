package kotlinx.serialization
annotation class Serializable
annotation class SerialName(val value: String)
open class SerializationException(message: String? = null, cause: Throwable? = null) : IllegalArgumentException(message, cause)
