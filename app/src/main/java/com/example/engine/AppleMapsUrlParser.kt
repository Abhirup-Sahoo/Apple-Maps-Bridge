package com.example.engine

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin Apple Maps URL Intelligence Engine.
 *
 * Detects, validates, decodes, and normalizes documented Apple Maps HTTPS URLs
 * without fabricating missing location details or making network calls.
 */
object AppleMapsUrlParser {

    val ALLOWED_HOSTS: Set<String> = setOf(
        "maps.apple.com",
        "maps.apple"
    )

    val SHORT_LINK_HOSTS: Set<String> = setOf(
        "maps.apple"
    )

    private val URL_REGEX = Regex(
        pattern = """https://maps\.apple(?:\.com)?(?:/[^\s<>"{}|\\^`\[\]]*)?""",
        option = RegexOption.IGNORE_CASE
    )

    /**
     * Extracts the first HTTPS Apple Maps URL from arbitrary shared text
     * (e.g., an Android ACTION_SEND text payload from Messages or WhatsApp).
     */
    fun extractFirstAppleMapsUrl(sharedText: String?): String? {
        if (sharedText.isNullOrBlank()) return null
        val trimmed = sharedText.trim()
        // Direct URL check first
        if (trimmed.startsWith("https://", ignoreCase = true) && !trimmed.contains(' ')) {
            return trimTrailingPunctuation(trimmed)
        }
        val match = URL_REGEX.find(trimmed) ?: return null
        return trimTrailingPunctuation(match.value)
    }

    private fun trimTrailingPunctuation(raw: String): String {
        var result = raw
        while (result.isNotEmpty() && result.last() in charArrayOf('.', ',', ')', ']', ';', '!', '?')) {
            // Preserve balanced closing parenthesis if opened earlier in URL
            if (result.last() == ')' && result.count { it == '(' } >= result.count { it == ')' }) {
                break
            }
            result = result.dropLast(1)
        }
        return result
    }

    /**
     * Parses and validates an Apple Maps URL into a normalized [AppleMapsParseResult].
     */
    fun parse(rawInput: String?): AppleMapsParseResult {
        val original = rawInput?.trim().orEmpty()
        if (original.isEmpty()) {
            return invalidResult(
                originalUrl = original,
                status = ResolutionStatus.INVALID,
                errorCode = AppleMapsErrorCode.EMPTY_INPUT,
                errorMessage = "Enter or paste an Apple Maps link to inspect."
            )
        }

        if (original.length > 4096) {
            return invalidResult(
                originalUrl = original.take(256),
                status = ResolutionStatus.INVALID,
                errorCode = AppleMapsErrorCode.INVALID_URL_FORMAT,
                errorMessage = "URL exceeds the maximum supported length."
            )
        }

        // Block control characters / whitespace injection
        if (original.any { it.code < 0x20 || it.code == 0x7F }) {
            return invalidResult(
                originalUrl = original,
                status = ResolutionStatus.INVALID,
                errorCode = AppleMapsErrorCode.INVALID_URL_FORMAT,
                errorMessage = "URL contains invalid control characters."
            )
        }

        val uri = try {
            URI(original)
        } catch (_: Exception) {
            val qIdx = original.indexOf('?')
            if (qIdx > 0) {
                val base = original.substring(0, qIdx + 1)
                val sanitizedQuery = original.substring(qIdx + 1)
                    .replace(Regex("%(?![0-9A-Fa-f]{2})"), "%25")
                try {
                    URI(base + sanitizedQuery)
                } catch (_: Exception) {
                    return invalidResult(
                        originalUrl = original,
                        status = ResolutionStatus.INVALID,
                        errorCode = AppleMapsErrorCode.INVALID_URL_FORMAT,
                        errorMessage = "This does not appear to be a valid web URL."
                    )
                }
            } else {
                return invalidResult(
                    originalUrl = original,
                    status = ResolutionStatus.INVALID,
                    errorCode = AppleMapsErrorCode.INVALID_URL_FORMAT,
                    errorMessage = "This does not appear to be a valid web URL."
                )
            }
        }

        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return invalidResult(
                originalUrl = original,
                status = ResolutionStatus.INVALID,
                errorCode = AppleMapsErrorCode.INSECURE_SCHEME,
                errorMessage = if (scheme == "http") {
                    "Only HTTPS Apple Maps links are supported for security."
                } else {
                    "Unsupported URL scheme (${scheme ?: "missing"}). Use an https:// Apple Maps link."
                }
            )
        }

        // Reject embedded credentials (e.g. https://user@maps.apple.com)
        if (!uri.rawUserInfo.isNullOrEmpty()) {
            return invalidResult(
                originalUrl = original,
                status = ResolutionStatus.INVALID,
                errorCode = AppleMapsErrorCode.INVALID_URL_FORMAT,
                errorMessage = "URLs containing embedded user credentials are not allowed."
            )
        }

        // Reject non-standard ports
        if (uri.port != -1 && uri.port != 443) {
            return invalidResult(
                originalUrl = original,
                status = ResolutionStatus.UNSUPPORTED,
                errorCode = AppleMapsErrorCode.UNSUPPORTED_DOMAIN,
                errorMessage = "Custom ports are not supported for Apple Maps links."
            )
        }

        val host = uri.host?.lowercase()
        if (host == null || host !in ALLOWED_HOSTS) {
            return invalidResult(
                originalUrl = original,
                status = ResolutionStatus.UNSUPPORTED,
                errorCode = AppleMapsErrorCode.UNSUPPORTED_DOMAIN,
                errorMessage = "Unsupported domain (${host ?: "unknown"}). Supported domains: maps.apple.com and maps.apple."
            )
        }

        val path = (uri.rawPath ?: "/").trimEnd('/').ifEmpty { "/" }
        val normalizedPath = path.lowercase()
        val queryParams = parseQueryParameters(uri.rawQuery)
        val warnings = mutableListOf<String>()

        // Detect shortened Apple Maps URLs: https://maps.apple/p/... or https://maps.apple/...
        if (host in SHORT_LINK_HOSTS || normalizedPath.startsWith("/p/")) {
            return AppleMapsParseResult(
                type = AppleMapsLinkType.SHORT_LINK,
                originalUrl = original,
                resolutionStatus = ResolutionStatus.SHORT_LINK_PENDING,
                warnings = listOf("Shortened Apple Maps link detected. Resolve safely over HTTPS to inspect full destination metadata.")
            )
        }

        // Extract coordinates from documented parameters (coordinate, ll, center, sll)
        val rawCoordCandidates = listOfNotNull(
            queryParams["coordinate"],
            queryParams["ll"],
            queryParams["center"],
            queryParams["sll"]
        )
        var parsedCoordinates: GeoCoordinates? = null
        var hadInvalidCoordinates = false

        for (candidate in rawCoordCandidates) {
            val coords = parseCoordinates(candidate)
            if (coords != null) {
                parsedCoordinates = coords
                break
            } else {
                hadInvalidCoordinates = true
            }
        }

        if (hadInvalidCoordinates && parsedCoordinates == null) {
            return invalidResult(
                originalUrl = original,
                status = ResolutionStatus.INVALID,
                errorCode = AppleMapsErrorCode.INVALID_COORDINATES,
                errorMessage = "Geographic coordinates in this URL are invalid or out of range (latitude -90..90, longitude -180..180)."
            )
        }

        // Extract semantic fields without fabricating anything
        val name = firstNonBlank(
            queryParams["name"],
            queryParams["q"],
            queryParams["query"]
        )
        val address = firstNonBlank(
            queryParams["address"],
            queryParams["near"]
        )
        val source = firstNonBlank(
            queryParams["source"],
            queryParams["saddr"]
        )
        val destination = firstNonBlank(
            queryParams["destination"],
            queryParams["daddr"]
        )
        val placeId = firstNonBlank(
            queryParams["place-id"],
            queryParams["auid"],
            queryParams["lsp"]
        )
        val zoom = queryParams["z"]?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..24.0 }
        val mapType = normalizeMapType(queryParams["t"])
        val transportMode = normalizeTransportMode(firstNonBlank(queryParams["mode"], queryParams["dirflg"]))

        // Classify Apple Maps URL structure
        val linkType = when {
            normalizedPath == "/directions" || !source.isNullOrBlank() || !destination.isNullOrBlank() ->
                AppleMapsLinkType.DIRECTIONS
            normalizedPath == "/place" ->
                AppleMapsLinkType.PLACE
            normalizedPath == "/search" ->
                AppleMapsLinkType.SEARCH
            normalizedPath == "/frame" ->
                AppleMapsLinkType.FRAME
            !placeId.isNullOrBlank() || (!name.isNullOrBlank() && parsedCoordinates != null) ->
                AppleMapsLinkType.PLACE
            !name.isNullOrBlank() && !address.isNullOrBlank() ->
                AppleMapsLinkType.PLACE
            parsedCoordinates != null && name.isNullOrBlank() && address.isNullOrBlank() ->
                AppleMapsLinkType.COORDINATES
            !name.isNullOrBlank() ->
                AppleMapsLinkType.SEARCH
            !address.isNullOrBlank() ->
                AppleMapsLinkType.PLACE
            else ->
                AppleMapsLinkType.UNKNOWN
        }

        if (parsedCoordinates == null) {
            warnings += "No explicit coordinates were included in this link. Navigation handoff will use the destination query or address."
        }
        if (linkType == AppleMapsLinkType.UNKNOWN && queryParams.isEmpty()) {
            warnings += "This link points to Apple Maps without specific location parameters."
        }

        return AppleMapsParseResult(
            type = linkType,
            originalUrl = original,
            coordinates = parsedCoordinates,
            name = name,
            address = address,
            source = source,
            destination = destination,
            placeId = placeId,
            zoom = zoom,
            mapType = mapType,
            transportMode = transportMode,
            resolutionStatus = ResolutionStatus.PARSED,
            warnings = warnings
        )
    }

    /**
     * Parses a "lat,lon" coordinate string and validates geographic bounds.
     */
    fun parseCoordinates(raw: String?): GeoCoordinates? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(",")
        if (parts.size != 2) return null
        val lat = parts[0].trim().toDoubleOrNull() ?: return null
        val lon = parts[1].trim().toDoubleOrNull() ?: return null
        val coords = GeoCoordinates(lat, lon)
        return if (coords.isValid()) coords else null
    }

    /**
     * Safely parses raw query parameters without throwing on malformed percent-encodings.
     */
    fun parseQueryParameters(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split("&")) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            val rawKey = if (idx >= 0) pair.substring(0, idx) else pair
            val rawVal = if (idx >= 0) pair.substring(idx + 1) else ""
            val key = safeUrlDecode(rawKey).trim().lowercase()
            val value = safeUrlDecode(rawVal).trim()
            if (key.isNotEmpty() && !result.containsKey(key)) {
                result[key] = value
            }
        }
        return result
    }

    /**
     * Decodes a URL component safely, falling back gracefully on malformed `%` sequences.
     */
    fun safeUrlDecode(value: String): String {
        if (value.isEmpty()) return ""
        return try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: IllegalArgumentException) {
            // Replace malformed % sequences so valid portions still decode cleanly
            val sanitized = value.replace(Regex("%(?![0-9A-Fa-f]{2})"), "%25")
            try {
                URLDecoder.decode(sanitized, StandardCharsets.UTF_8.name())
            } catch (_: Exception) {
                value
            }
        }
    }

    private fun normalizeMapType(raw: String?): String? = when (raw?.lowercase()) {
        "m" -> "Standard"
        "k" -> "Satellite"
        "h" -> "Hybrid"
        "r" -> "Transit"
        else -> null
    }

    private fun normalizeTransportMode(raw: String?): String? = when (raw?.lowercase()) {
        "d", "driving" -> "Driving"
        "w", "walking" -> "Walking"
        "r", "transit" -> "Transit"
        "c", "cycling" -> "Cycling"
        else -> null
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }

    private fun invalidResult(
        originalUrl: String,
        status: ResolutionStatus,
        errorCode: AppleMapsErrorCode,
        errorMessage: String
    ): AppleMapsParseResult = AppleMapsParseResult(
        type = AppleMapsLinkType.UNKNOWN,
        originalUrl = originalUrl,
        resolutionStatus = status,
        errorCode = errorCode,
        errorMessage = errorMessage
    )
}
