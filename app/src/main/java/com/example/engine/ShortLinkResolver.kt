package com.example.engine

import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Security validator enforcing strict allowlisting and SSRF protection
 * before any outbound network hop is made during short-link resolution.
 */
object NetworkSecurityValidator {

    val ALLOWED_RESOLUTION_HOSTS: Set<String> = setOf(
        "maps.apple",
        "maps.apple.com"
    )

    private val BLOCKED_HOSTNAMES: Set<String> = setOf(
        "localhost",
        "localhost.localdomain",
        "ip6-localhost",
        "ip6-loopback",
        "metadata.google.internal"
    )

    fun isAllowedResolutionUrl(url: String): Pair<Boolean, AppleMapsErrorCode?> {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return false to AppleMapsErrorCode.INVALID_URL_FORMAT
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return false to AppleMapsErrorCode.INSECURE_SCHEME
        }
        if (!uri.rawUserInfo.isNullOrEmpty()) {
            return false to AppleMapsErrorCode.INVALID_URL_FORMAT
        }
        if (uri.port != -1 && uri.port != 443) {
            return false to AppleMapsErrorCode.DISALLOWED_REDIRECT_TARGET
        }
        val host = uri.host?.lowercase() ?: return false to AppleMapsErrorCode.DISALLOWED_REDIRECT_TARGET
        if (host in BLOCKED_HOSTNAMES || host.endsWith(".local") || host.endsWith(".internal")) {
            return false to AppleMapsErrorCode.PRIVATE_NETWORK_BLOCKED
        }
        if (host !in ALLOWED_RESOLUTION_HOSTS) {
            return false to AppleMapsErrorCode.DISALLOWED_REDIRECT_TARGET
        }
        return true to null
    }

    /**
     * Rejects loopback, private RFC1918, link-local (including cloud metadata 169.254.169.254),
     * CGNAT (100.64.0.0/10), multicast, unspecified, and IPv6 ULA / mapped private addresses.
     */
    fun isPublicRoutableAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return false
        }

        val bytes = address.address
        if (address is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // 0.0.0.0/8 (this network)
            if (b0 == 0) return false
            // 10.0.0.0/8 (RFC1918)
            if (b0 == 10) return false
            // 100.64.0.0/10 (CGNAT)
            if (b0 == 100 && (b1 in 64..127)) return false
            // 127.0.0.0/8 (loopback)
            if (b0 == 127) return false
            // 169.254.0.0/16 (link-local / cloud metadata)
            if (b0 == 169 && b1 == 254) return false
            // 172.16.0.0/12 (RFC1918)
            if (b0 == 172 && (b1 in 16..31)) return false
            // 192.0.0.0/24, 192.0.2.0/24 (IETF / TEST-NET-1)
            if (b0 == 192 && b1 == 0) return false
            // 192.168.0.0/16 (RFC1918)
            if (b0 == 192 && b1 == 168) return false
            // 198.18.0.0/15 (benchmarking)
            if (b0 == 198 && (b1 == 18 || b1 == 19)) return false
            // 224.0.0.0/4+ (multicast & reserved)
            if (b0 >= 224) return false
            return true
        }

        if (address is Inet6Address && bytes.size == 16) {
            val firstByte = bytes[0].toInt() and 0xFF
            // Unique local addresses fc00::/7
            if ((firstByte and 0xFE) == 0xFC) return false
            // Link-local fe80::/10
            if (firstByte == 0xFE && ((bytes[1].toInt() and 0xC0) == 0x80)) return false
            // IPv4-mapped IPv6 ::ffff:0:0/96
            val isIpv4Mapped = (0..9).all { bytes[it].toInt() == 0 } &&
                (bytes[10].toInt() and 0xFF) == 0xFF &&
                (bytes[11].toInt() and 0xFF) == 0xFF
            if (isIpv4Mapped) {
                val ipv4 = InetAddress.getByAddress(bytes.copyOfRange(12, 16))
                return isPublicRoutableAddress(ipv4)
            }
            return true
        }

        return false
    }
}

class SsrfBlockedException(message: String) : IOException(message)

/**
 * Controlled Apple Maps short-link resolver with strict allowlisting,
 * HTTPS-only redirect validation, bounded hops, timeouts, and SSRF protection.
 */
class ShortLinkResolver(
    private val baseClient: OkHttpClient = createDefaultSafeClient()
) {

    companion object {
        const val MAX_REDIRECTS = 5
        const val MAX_RESPONSE_BYTES = 65_536L
        private const val CONNECT_TIMEOUT_SEC = 5L
        private const val READ_TIMEOUT_SEC = 5L
        private const val CALL_TIMEOUT_SEC = 10L

        fun createDefaultSafeClient(dnsDelegate: Dns = Dns.SYSTEM): OkHttpClient {
            val safeDns = object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    val lower = hostname.lowercase()
                    if (lower !in NetworkSecurityValidator.ALLOWED_RESOLUTION_HOSTS) {
                        throw SsrfBlockedException("Blocked DNS resolution for non-allowlisted host: $hostname")
                    }
                    val resolved = dnsDelegate.lookup(hostname)
                    if (resolved.isEmpty() || resolved.any { !NetworkSecurityValidator.isPublicRoutableAddress(it) }) {
                        throw SsrfBlockedException("Blocked private or internal IP address for host: $hostname")
                    }
                    return resolved
                }
            }

            return OkHttpClient.Builder()
                .dns(safeDns)
                .followRedirects(false)
                .followSslRedirects(false)
                .connectTimeout(CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
                .readTimeout(READ_TIMEOUT_SEC, TimeUnit.SECONDS)
                .callTimeout(CALL_TIMEOUT_SEC, TimeUnit.SECONDS)
                .build()
        }
    }

    /**
     * Resolves an allowlisted Apple Maps short link safely and returns an enriched
     * [AppleMapsParseResult] preserving [originalUrl].
     */
    suspend fun resolve(originalUrl: String): AppleMapsParseResult = withContext(Dispatchers.IO) {
        val initialCheck = NetworkSecurityValidator.isAllowedResolutionUrl(originalUrl)
        if (!initialCheck.first) {
            return@withContext resolutionFailure(
                originalUrl = originalUrl,
                errorCode = initialCheck.second ?: AppleMapsErrorCode.DISALLOWED_REDIRECT_TARGET,
                message = "This URL is not an allowlisted HTTPS Apple Maps short link."
            )
        }

        var currentUrl = originalUrl
        var redirectsFollowed = 0

        try {
            while (redirectsFollowed <= MAX_REDIRECTS) {
                val hopCheck = NetworkSecurityValidator.isAllowedResolutionUrl(currentUrl)
                if (!hopCheck.first) {
                    return@withContext resolutionFailure(
                        originalUrl = originalUrl,
                        errorCode = hopCheck.second ?: AppleMapsErrorCode.DISALLOWED_REDIRECT_TARGET,
                        message = "Redirect blocked: target host is outside Apple Maps allowlist. You can still open the original link manually."
                    )
                }

                val request = Request.Builder()
                    .url(currentUrl)
                    .head()
                    .header("User-Agent", "AppleMapsBridge/1.0 (Android)")
                    .build()

                val response = baseClient.newCall(request).execute()
                response.use { res ->
                    // Enforce response size bound even if a server sends unexpected body
                    val contentLength = res.body?.contentLength() ?: 0L
                    if (contentLength > MAX_RESPONSE_BYTES) {
                        return@withContext resolutionFailure(
                            originalUrl = originalUrl,
                            errorCode = AppleMapsErrorCode.RESPONSE_TOO_LARGE,
                            message = "Server response exceeded safety limit. Open the original link directly instead."
                        )
                    }

                    val code = res.code
                    val locationHeader = res.header("Location")
                    if (code in 300..399 && !locationHeader.isNullOrBlank()) {
                        if (redirectsFollowed >= MAX_REDIRECTS) {
                            return@withContext resolutionFailure(
                                originalUrl = originalUrl,
                                errorCode = AppleMapsErrorCode.REDIRECT_LIMIT_EXCEEDED,
                                message = "Short link exceeded the maximum of $MAX_REDIRECTS redirects. Open the original link manually."
                            )
                        }
                        val nextUrl = resolveRedirectTarget(currentUrl, locationHeader)
                            ?: return@withContext resolutionFailure(
                                originalUrl = originalUrl,
                                errorCode = AppleMapsErrorCode.DISALLOWED_REDIRECT_TARGET,
                                message = "Malformed redirect target received. Open the original link manually."
                            )
                        val targetCheck = NetworkSecurityValidator.isAllowedResolutionUrl(nextUrl)
                        if (!targetCheck.first) {
                            return@withContext resolutionFailure(
                                originalUrl = originalUrl,
                                errorCode = targetCheck.second ?: AppleMapsErrorCode.DISALLOWED_REDIRECT_TARGET,
                                message = "Redirect to non-Apple or non-HTTPS destination was blocked for your security."
                            )
                        }
                        currentUrl = nextUrl
                        redirectsFollowed++
                    } else {
                        // Reached final URL without further redirects
                        val parsedFinal = AppleMapsUrlParser.parse(currentUrl)
                        return@withContext if (parsedFinal.resolutionStatus == ResolutionStatus.PARSED) {
                            parsedFinal.copy(
                                originalUrl = originalUrl,
                                resolvedUrl = currentUrl,
                                resolutionStatus = ResolutionStatus.RESOLVED
                            )
                        } else {
                            resolutionFailure(
                                originalUrl = originalUrl,
                                errorCode = AppleMapsErrorCode.NETWORK_ERROR,
                                message = "Short link did not resolve to a detailed Apple Maps destination. Open the original link in your browser instead."
                            )
                        }
                    }
                }
            }

            resolutionFailure(
                originalUrl = originalUrl,
                errorCode = AppleMapsErrorCode.REDIRECT_LIMIT_EXCEEDED,
                message = "Short link exceeded redirect safety limit."
            )
        } catch (e: SsrfBlockedException) {
            resolutionFailure(
                originalUrl = originalUrl,
                errorCode = AppleMapsErrorCode.PRIVATE_NETWORK_BLOCKED,
                message = "Blocked connection to a restricted or internal network address."
            )
        } catch (_: SocketTimeoutException) {
            resolutionFailure(
                originalUrl = originalUrl,
                errorCode = AppleMapsErrorCode.NETWORK_TIMEOUT,
                message = "Short-link resolution timed out. Check your connection or open the original Apple Maps link directly."
            )
        } catch (_: IOException) {
            resolutionFailure(
                originalUrl = originalUrl,
                errorCode = AppleMapsErrorCode.NETWORK_ERROR,
                message = "Could not reach Apple Maps while offline or disconnected. You can still copy, share, or open the original link."
            )
        }
    }

    internal fun resolveRedirectTarget(baseUrl: String, location: String): String? {
        return try {
            URI(baseUrl).resolve(location.trim()).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun resolutionFailure(
        originalUrl: String,
        errorCode: AppleMapsErrorCode,
        message: String
    ): AppleMapsParseResult = AppleMapsParseResult(
        type = AppleMapsLinkType.SHORT_LINK,
        originalUrl = originalUrl,
        resolutionStatus = ResolutionStatus.RESOLUTION_FAILED,
        errorCode = errorCode,
        errorMessage = message,
        warnings = listOf("Manual fallback available: copy, share, or open the original link directly.")
    )
}
