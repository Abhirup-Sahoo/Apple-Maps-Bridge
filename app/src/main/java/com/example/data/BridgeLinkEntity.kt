package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.engine.AppleMapsLinkType
import com.example.engine.AppleMapsParseResult
import com.example.engine.GeoCoordinates
import com.example.engine.ResolutionStatus

@Entity(
    tableName = "bridge_links",
    indices = [Index(value = ["originalUrl"], unique = true)]
)
data class BridgeLinkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val originalUrl: String,
    val resolvedUrl: String? = null,
    val linkType: String,
    val title: String,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val source: String? = null,
    val destination: String? = null,
    val placeId: String? = null,
    val zoom: Double? = null,
    val mapType: String? = null,
    val transportMode: String? = null,
    val isSaved: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toParseResult(): AppleMapsParseResult {
        val coords = if (latitude != null && longitude != null) {
            GeoCoordinates(latitude, longitude).takeIf { it.isValid() }
        } else {
            null
        }
        val parsedType = AppleMapsLinkType.entries.firstOrNull { it.name == linkType }
            ?: AppleMapsLinkType.UNKNOWN
        val status = if (!resolvedUrl.isNullOrBlank()) {
            ResolutionStatus.RESOLVED
        } else if (parsedType == AppleMapsLinkType.SHORT_LINK) {
            ResolutionStatus.SHORT_LINK_PENDING
        } else {
            ResolutionStatus.PARSED
        }
        return AppleMapsParseResult(
            type = parsedType,
            originalUrl = originalUrl,
            resolvedUrl = resolvedUrl,
            coordinates = coords,
            name = title.takeIf { it != "Apple Maps Destination" && it != "Apple Maps Short Link" },
            address = address,
            source = source,
            destination = destination,
            placeId = placeId,
            zoom = zoom,
            mapType = mapType,
            transportMode = transportMode,
            resolutionStatus = status
        )
    }

    companion object {
        fun fromParseResult(
            result: AppleMapsParseResult,
            isSaved: Boolean,
            existingId: Long = 0L
        ): BridgeLinkEntity = BridgeLinkEntity(
            id = existingId,
            originalUrl = result.originalUrl,
            resolvedUrl = result.resolvedUrl,
            linkType = result.type.name,
            title = result.displayTitle,
            address = result.address,
            latitude = result.coordinates?.latitude,
            longitude = result.coordinates?.longitude,
            source = result.source,
            destination = result.destination,
            placeId = result.placeId,
            zoom = result.zoom,
            mapType = result.mapType,
            transportMode = result.transportMode,
            isSaved = isSaved,
            updatedAt = System.currentTimeMillis()
        )
    }
}
