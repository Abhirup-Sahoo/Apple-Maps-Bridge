package com.example.engine

import java.util.Locale

enum class AppleMapsLinkType(val label: String) {
    PLACE("Place"),
    SEARCH("Search"),
    DIRECTIONS("Directions"),
    FRAME("Frame"),
    COORDINATES("Coordinates"),
    SHORT_LINK("Short Link"),
    UNKNOWN("Link")
}

enum class ResolutionStatus(val label: String) {
    PARSED("Parsed"),
    SHORT_LINK_PENDING("Short Link"),
    RESOLVED("Resolved"),
    RESOLUTION_FAILED("Resolution Failed"),
    INVALID("Invalid"),
    UNSUPPORTED("Unsupported")
}

enum class AppleMapsErrorCode {
    EMPTY_INPUT,
    INVALID_URL_FORMAT,
    INSECURE_SCHEME,
    UNSUPPORTED_DOMAIN,
    INVALID_COORDINATES,
    DISALLOWED_REDIRECT_TARGET,
    PRIVATE_NETWORK_BLOCKED,
    REDIRECT_LIMIT_EXCEEDED,
    RESPONSE_TOO_LARGE,
    NETWORK_TIMEOUT,
    NETWORK_ERROR
}

data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double
) {
    fun isValid(): Boolean =
        latitude.isFinite() &&
            longitude.isFinite() &&
            latitude in -90.0..90.0 &&
            longitude in -180.0..180.0

    fun formatted(): String =
        String.format(Locale.US, "%.6f, %.6f", latitude, longitude)

    fun formatDecimal(): String = formatted()

    fun formatDms(): String {
        fun toDms(value: Double, posHem: Char, negHem: Char): String {
            val hem = if (value >= 0) posHem else negHem
            val absVal = kotlin.math.abs(value)
            val deg = absVal.toInt()
            val minFloat = (absVal - deg) * 60.0
            val min = minFloat.toInt()
            val sec = (minFloat - min) * 60.0
            return String.format(Locale.US, "%d°%02d'%04.1f\"%c", deg, min, sec, hem)
        }
        return "${toDms(latitude, 'N', 'S')} ${toDms(longitude, 'E', 'W')}"
    }
}

data class AppleMapsParseResult(
    val provider: String = "apple_maps",
    val type: AppleMapsLinkType,
    val originalUrl: String,
    val resolvedUrl: String? = null,
    val coordinates: GeoCoordinates? = null,
    val name: String? = null,
    val address: String? = null,
    val source: String? = null,
    val destination: String? = null,
    val placeId: String? = null,
    val zoom: Double? = null,
    val mapType: String? = null,
    val transportMode: String? = null,
    val resolutionStatus: ResolutionStatus,
    val errorCode: AppleMapsErrorCode? = null,
    val errorMessage: String? = null,
    val warnings: List<String> = emptyList()
) {
    val isUsable: Boolean
        get() = resolutionStatus == ResolutionStatus.PARSED ||
            resolutionStatus == ResolutionStatus.SHORT_LINK_PENDING ||
            resolutionStatus == ResolutionStatus.RESOLVED ||
            resolutionStatus == ResolutionStatus.RESOLUTION_FAILED

    val displayTitle: String
        get() = when {
            !name.isNullOrBlank() -> name
            !destination.isNullOrBlank() -> destination
            !address.isNullOrBlank() -> address
            coordinates != null -> coordinates.formatted()
            type == AppleMapsLinkType.SHORT_LINK -> "Apple Maps Short Link"
            else -> "Apple Maps Destination"
        }

    val bestUrl: String
        get() = resolvedUrl?.takeIf { it.isNotBlank() } ?: originalUrl
}

enum class HandoffPreference(
    val key: String,
    val label: String,
    val description: String
) {
    SYSTEM_CHOOSER(
        key = "system",
        label = "System Navigation App",
        description = "Launch your default Android maps app via geo: URI"
    ),
    GOOGLE_MAPS(
        key = "gmaps",
        label = "Google Maps",
        description = "Open destination directly in Google Maps"
    ),
    OPENSTREETMAP(
        key = "osm",
        label = "OpenStreetMap",
        description = "Open destination on OpenStreetMap.org"
    ),
    APPLE_MAPS_WEB(
        key = "apple_web",
        label = "Apple Maps Web",
        description = "Open the original Apple Maps link in your browser"
    );

    companion object {
        fun fromKey(key: String?): HandoffPreference =
            entries.firstOrNull { it.key == key } ?: SYSTEM_CHOOSER
    }
}

sealed class HandoffOutcome {
    data object Launched : HandoffOutcome()
    data class Failed(val message: String) : HandoffOutcome()
}
