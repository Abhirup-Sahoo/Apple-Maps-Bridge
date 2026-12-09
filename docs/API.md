# Apple Maps Bridge — API & Apple MapKit JS Integration

## 1. Apple Maps Terms & Compliance Review
Before enabling embedded Apple Maps previews, review the current **Apple Developer Program License Agreement** and **Apple MapKit JS Terms**:
- **Permitted Use**: Displaying a read-only location preview with official Apple Maps attribution using an authorized MapKit JS token.
- **Prohibited Use**: Building a substitute mapping or turn-by-turn navigation service, scraping Apple Maps web endpoints, removing Apple attribution, or caching/storing Apple map tiles or place data outside permitted temporary rendering.
- **Bridge Design**: Apple Maps Bridge operates primarily as a URL parser and external handoff utility (`geo:`, Google Maps, OpenStreetMap, or Apple Maps Web). Optional MapKit JS preview is strictly read-only, lazy-loaded on user request, preserves Apple attribution, and disables persistent WebView caching (`LOAD_NO_CACHE`).

## 2. Normalized URL Intelligence Data Model (`AppleMapsParseResult`)
```kotlin
data class AppleMapsParseResult(
    val provider: String = "apple_maps",
    val type: AppleMapsLinkType,         // PLACE | SEARCH | DIRECTIONS | FRAME | COORDINATES | SHORT_LINK | UNKNOWN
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
)
```
