package com.example

import com.example.engine.AppleMapsErrorCode
import com.example.engine.AppleMapsLinkType
import com.example.engine.AppleMapsUrlParser
import com.example.engine.NavigationHandoff
import com.example.engine.QrCodeGenerator
import com.example.engine.ResolutionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleMapsUrlParserTest {

    @Test
    fun `parses valid place URL with coordinates, name, address, and place id`() {
        val url =
            "https://maps.apple.com/place?name=Apple%20Park&address=One%20Apple%20Park%20Way%2C%20Cupertino%2C%20CA&coordinate=37.334900,-122.009020&place-id=I1234567890"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals("apple_maps", result.provider)
        assertEquals(AppleMapsLinkType.PLACE, result.type)
        assertEquals(ResolutionStatus.PARSED, result.resolutionStatus)
        assertEquals("Apple Park", result.name)
        assertEquals("One Apple Park Way, Cupertino, CA", result.address)
        assertEquals("I1234567890", result.placeId)
        assertEquals(url, result.originalUrl)
        val coords = result.coordinates
        assertNotNull(coords)
        assertEquals(37.3349, coords!!.latitude, 0.0001)
        assertEquals(-122.00902, coords.longitude, 0.0001)
    }

    @Test
    fun `parses coordinate-only URL without fabricating name or address`() {
        val url = "https://maps.apple.com/?ll=35.6762,139.6503"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals(AppleMapsLinkType.COORDINATES, result.type)
        assertEquals(ResolutionStatus.PARSED, result.resolutionStatus)
        assertNull(result.name)
        assertNull(result.address)
        val coords = result.coordinates
        assertNotNull(coords)
        assertEquals(35.6762, coords!!.latitude, 0.0001)
        assertEquals(139.6503, coords.longitude, 0.0001)
    }

    @Test
    fun `parses search URL with encoded query parameters`() {
        val url = "https://maps.apple.com/search?query=Specialty+Coffee+%26+Bakery"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals(AppleMapsLinkType.SEARCH, result.type)
        assertEquals("Specialty Coffee & Bakery", result.name)
        assertNull(result.coordinates)
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test
    fun `parses directions URL with source, destination, and transport mode`() {
        val url =
            "https://maps.apple.com/directions?source=San%20Francisco%2C%20CA&destination=Golden%20Gate%20Bridge&mode=walking"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals(AppleMapsLinkType.DIRECTIONS, result.type)
        assertEquals("San Francisco, CA", result.source)
        assertEquals("Golden Gate Bridge", result.destination)
        assertEquals("Walking", result.transportMode)
        assertEquals(ResolutionStatus.PARSED, result.resolutionStatus)
    }

    @Test
    fun `parses legacy saddr and daddr directions URL`() {
        val url = "https://maps.apple.com/?saddr=Cupertino&daddr=San+Jose&dirflg=r"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals(AppleMapsLinkType.DIRECTIONS, result.type)
        assertEquals("Cupertino", result.source)
        assertEquals("San Jose", result.destination)
        assertEquals("Transit", result.transportMode)
    }

    @Test
    fun `parses frame URL with center and zoom`() {
        val url = "https://maps.apple.com/frame?center=48.8566,2.3522&z=15"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals(AppleMapsLinkType.FRAME, result.type)
        assertEquals(15.0, result.zoom!!, 0.01)
        assertEquals(48.8566, result.coordinates!!.latitude, 0.0001)
    }

    @Test
    fun `detects shortened maps apple URL as pending resolution`() {
        val url = "https://maps.apple/p/AbCdEf12345"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals(AppleMapsLinkType.SHORT_LINK, result.type)
        assertEquals(ResolutionStatus.SHORT_LINK_PENDING, result.resolutionStatus)
        assertEquals(url, result.originalUrl)
        assertTrue(result.isUsable)
    }

    @Test
    fun `rejects out-of-range geographic coordinates`() {
        val url = "https://maps.apple.com/?ll=95.5000,-122.0090&q=Invalid"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals(ResolutionStatus.INVALID, result.resolutionStatus)
        assertEquals(AppleMapsErrorCode.INVALID_COORDINATES, result.errorCode)
        assertFalse(result.isUsable)
    }

    @Test
    fun `handles malformed percent-encoding without crashing`() {
        val url = "https://maps.apple.com/?q=100%25+Pure+%ZZ+Coffee&ll=37.7749,-122.4194"
        val result = AppleMapsUrlParser.parse(url)

        assertEquals(ResolutionStatus.PARSED, result.resolutionStatus)
        assertNotNull(result.name)
        assertTrue(result.name!!.contains("100%"))
    }

    @Test
    fun `rejects unsupported domains and lookalike host spoofing`() {
        val spoofed = AppleMapsUrlParser.parse("https://maps.apple.com.evil.example/?ll=1,1")
        assertEquals(ResolutionStatus.UNSUPPORTED, spoofed.resolutionStatus)
        assertEquals(AppleMapsErrorCode.UNSUPPORTED_DOMAIN, spoofed.errorCode)

        val google = AppleMapsUrlParser.parse("https://maps.google.com/?q=Paris")
        assertEquals(ResolutionStatus.UNSUPPORTED, google.resolutionStatus)
        assertEquals(AppleMapsErrorCode.UNSUPPORTED_DOMAIN, google.errorCode)
    }

    @Test
    fun `rejects non-HTTPS, javascript, file, and embedded credential URLs`() {
        val http = AppleMapsUrlParser.parse("http://maps.apple.com/?ll=37.3,-122.0")
        assertEquals(AppleMapsErrorCode.INSECURE_SCHEME, http.errorCode)

        val xss = AppleMapsUrlParser.parse("javascript:alert(1)")
        assertEquals(AppleMapsErrorCode.INSECURE_SCHEME, xss.errorCode)

        val file = AppleMapsUrlParser.parse("file:///etc/passwd")
        assertEquals(AppleMapsErrorCode.INSECURE_SCHEME, file.errorCode)

        val creds = AppleMapsUrlParser.parse("https://attacker@maps.apple.com/?ll=37.3,-122.0")
        assertEquals(AppleMapsErrorCode.INVALID_URL_FORMAT, creds.errorCode)
    }

    @Test
    fun `extracts Apple Maps URL from shared chat message text`() {
        val message = "Meet us at dinner tonight! https://maps.apple.com/?ll=40.7128,-74.0060&q=Balthazar. See you at 7!"
        val extracted = AppleMapsUrlParser.extractFirstAppleMapsUrl(message)

        assertEquals("https://maps.apple.com/?ll=40.7128,-74.0060&q=Balthazar", extracted)
    }

    @Test
    fun `builds compliant geo, Google Maps, and OpenStreetMap handoff URIs`() {
        val result = AppleMapsUrlParser.parse("https://maps.apple.com/?ll=37.3349,-122.0090&q=Apple%20Park")

        val geo = NavigationHandoff.buildGeoUri(result)
        val gmaps = NavigationHandoff.buildGoogleMapsUrl(result)
        val osm = NavigationHandoff.buildOpenStreetMapUrl(result)

        assertNotNull(geo)
        assertTrue(geo!!.startsWith("geo:37.334900,-122.009000"))
        assertNotNull(gmaps)
        assertTrue(gmaps!!.startsWith("https://www.google.com/maps/search/?api=1&query="))
        assertNotNull(osm)
        assertTrue(osm!!.startsWith("https://www.openstreetmap.org/?mlat=37.334900&mlon=-122.009000"))
    }

    @Test
    fun `generates valid square QR code matrix for Apple Maps URL`() {
        val url = "https://maps.apple.com/?ll=37.3349,-122.0090&q=Apple%20Park"
        val matrix = QrCodeGenerator.generateMatrix(url)

        assertNotNull(matrix)
        assertTrue(matrix!!.size >= 21)
        assertEquals(matrix.size, matrix[0].size)
        // Top-left 7x7 finder outer border must be dark
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[6][6])
    }
}
