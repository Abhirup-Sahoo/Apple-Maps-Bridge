package com.example

import com.example.engine.AppleMapsErrorCode
import com.example.engine.NetworkSecurityValidator
import com.example.engine.ResolutionStatus
import com.example.engine.ShortLinkResolver
import java.net.InetAddress
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortLinkResolverSecurityTest {

    @Test
    fun `blocks private, loopback, link-local, metadata, and IPv6 ULA addresses`() {
        val blockedIps = listOf(
            "127.0.0.1",
            "10.0.0.1",
            "172.16.5.4",
            "192.168.1.100",
            "169.254.169.254",
            "100.64.0.1",
            "0.0.0.0",
            "::1",
            "fc00::1",
            "fd12:3456::1",
            "fe80::1",
            "::ffff:127.0.0.1",
            "::ffff:10.0.0.5"
        )
        for (ip in blockedIps) {
            val addr = InetAddress.getByName(ip)
            assertFalse("Expected $ip to be blocked", NetworkSecurityValidator.isPublicRoutableAddress(addr))
        }

        // Public IPv4 (Apple 17.253.144.10) should be permitted
        assertTrue(NetworkSecurityValidator.isPublicRoutableAddress(InetAddress.getByName("17.253.144.10")))
    }

    @Test
    fun `rejects localhost, internal hosts, non-HTTPS, and arbitrary external domains`() {
        assertFalse(NetworkSecurityValidator.isAllowedResolutionUrl("https://localhost/p/123").first)
        assertFalse(NetworkSecurityValidator.isAllowedResolutionUrl("https://metadata.google.internal/").first)
        assertFalse(NetworkSecurityValidator.isAllowedResolutionUrl("http://maps.apple/p/123").first)
        assertFalse(NetworkSecurityValidator.isAllowedResolutionUrl("https://evil.example/p/123").first)
        assertFalse(NetworkSecurityValidator.isAllowedResolutionUrl("https://maps.apple.com:8443/p/123").first)

        assertTrue(NetworkSecurityValidator.isAllowedResolutionUrl("https://maps.apple/p/AbCdEf").first)
        assertTrue(NetworkSecurityValidator.isAllowedResolutionUrl("https://maps.apple.com/place?ll=1,1").first)
    }

    @Test
    fun `resolves allowlisted redirect chain and preserves original URL`() = runTest {
        val mockClient = OkHttpClient.Builder()
            .followRedirects(false)
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                if (req.url.host == "maps.apple") {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(302)
                        .message("Found")
                        .header("Location", "https://maps.apple.com/place?name=Cupertino&coordinate=37.3230,-122.0322")
                        .body("".toResponseBody())
                        .build()
                } else {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("".toResponseBody())
                        .build()
                }
            })
            .build()

        val resolver = ShortLinkResolver(baseClient = mockClient)
        val result = resolver.resolve("https://maps.apple/p/test123")

        assertEquals(ResolutionStatus.RESOLVED, result.resolutionStatus)
        assertEquals("https://maps.apple/p/test123", result.originalUrl)
        assertEquals("Cupertino", result.name)
        assertEquals(37.323, result.coordinates!!.latitude, 0.0001)
    }

    @Test
    fun `blocks malicious redirect to external domain or HTTP downgrade`() = runTest {
        val maliciousClient = OkHttpClient.Builder()
            .followRedirects(false)
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(302)
                    .message("Found")
                    .header("Location", "https://attacker.example/phish")
                    .body("".toResponseBody())
                    .build()
            })
            .build()

        val resolver = ShortLinkResolver(baseClient = maliciousClient)
        val result = resolver.resolve("https://maps.apple/p/malicious")

        assertEquals(ResolutionStatus.RESOLUTION_FAILED, result.resolutionStatus)
        assertEquals(AppleMapsErrorCode.DISALLOWED_REDIRECT_TARGET, result.errorCode)
        assertEquals("https://maps.apple/p/malicious", result.originalUrl)
    }

    @Test
    fun `enforces maximum 5 redirect hops`() = runTest {
        var hop = 0
        val loopClient = OkHttpClient.Builder()
            .followRedirects(false)
            .addInterceptor(Interceptor { chain ->
                hop++
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(302)
                    .message("Found")
                    .header("Location", "https://maps.apple/p/hop$hop")
                    .body("".toResponseBody())
                    .build()
            })
            .build()

        val resolver = ShortLinkResolver(baseClient = loopClient)
        val result = resolver.resolve("https://maps.apple/p/loop")

        assertEquals(ResolutionStatus.RESOLUTION_FAILED, result.resolutionStatus)
        assertEquals(AppleMapsErrorCode.REDIRECT_LIMIT_EXCEEDED, result.errorCode)
    }
}
