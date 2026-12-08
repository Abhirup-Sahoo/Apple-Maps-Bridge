package com.example.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object NavigationHandoff {

    fun buildGeoUri(result: AppleMapsParseResult): String? {
        val coords = result.coordinates
        val queryLabel = result.name ?: result.destination ?: result.address
        return when {
            coords != null -> {
                val latLon = String.format(Locale.US, "%.6f,%.6f", coords.latitude, coords.longitude)
                if (!queryLabel.isNullOrBlank()) {
                    val encoded = urlEncode("$latLon($queryLabel)")
                    "geo:$latLon?q=$encoded"
                } else {
                    "geo:$latLon?q=$latLon"
                }
            }
            !queryLabel.isNullOrBlank() -> "geo:0,0?q=${urlEncode(queryLabel)}"
            else -> null
        }
    }

    fun buildGoogleMapsUrl(result: AppleMapsParseResult): String? {
        val coords = result.coordinates
        val queryLabel = result.name ?: result.destination ?: result.address
        return when {
            coords != null -> {
                val latLon = String.format(Locale.US, "%.6f,%.6f", coords.latitude, coords.longitude)
                "https://www.google.com/maps/search/?api=1&query=${urlEncode(latLon)}"
            }
            !queryLabel.isNullOrBlank() ->
                "https://www.google.com/maps/search/?api=1&query=${urlEncode(queryLabel)}"
            else -> null
        }
    }

    fun buildOpenStreetMapUrl(result: AppleMapsParseResult): String? {
        val coords = result.coordinates
        val queryLabel = result.name ?: result.destination ?: result.address
        return when {
            coords != null -> {
                val lat = String.format(Locale.US, "%.6f", coords.latitude)
                val lon = String.format(Locale.US, "%.6f", coords.longitude)
                val zoom = result.zoom?.toInt()?.coerceIn(3, 19) ?: 16
                "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=$zoom/$lat/$lon"
            }
            !queryLabel.isNullOrBlank() ->
                "https://www.openstreetmap.org/search?query=${urlEncode(queryLabel)}"
            else -> null
        }
    }

    fun readClipboardText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun copyToClipboard(context: Context, label: String, value: String): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val clip = ClipData.newPlainText(label, value)
        clipboard.setPrimaryClip(clip)
        return true
    }

    fun shareDestination(context: Context, result: AppleMapsParseResult): HandoffOutcome {
        val shareText = buildString {
            append(result.displayTitle)
            result.coordinates?.let {
                append("\n")
                append(it.formatted())
            }
            append("\n")
            append(result.bestUrl)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, result.displayTitle)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        return launchIntent(
            context,
            Intent.createChooser(intent, "Share Apple Maps Link"),
            "No app available to share this link."
        )
    }

    fun openNavigation(
        context: Context,
        result: AppleMapsParseResult,
        preference: HandoffPreference
    ): HandoffOutcome {
        val targetUri: String? = when (preference) {
            HandoffPreference.SYSTEM_CHOOSER -> buildGeoUri(result) ?: result.bestUrl
            HandoffPreference.GOOGLE_MAPS -> buildGoogleMapsUrl(result) ?: result.bestUrl
            HandoffPreference.OPENSTREETMAP -> buildOpenStreetMapUrl(result) ?: result.bestUrl
            HandoffPreference.APPLE_MAPS_WEB -> result.bestUrl
        }
        if (targetUri.isNullOrBlank()) {
            return HandoffOutcome.Failed("No navigation target available for this link.")
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntent(
            context,
            intent,
            "No navigation or browser app installed to open this destination."
        )
    }

    fun openOriginalAppleMaps(context: Context, result: AppleMapsParseResult): HandoffOutcome {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(result.originalUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntent(
            context,
            intent,
            "No browser app installed to open the Apple Maps link."
        )
    }

    private fun launchIntent(
        context: Context,
        intent: Intent,
        fallbackError: String
    ): HandoffOutcome {
        return try {
            context.startActivity(intent)
            HandoffOutcome.Launched
        } catch (_: Exception) {
            HandoffOutcome.Failed(fallbackError)
        }
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}
