package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.GeoCoordinates
import org.json.JSONObject

private val ALLOWED_MAPKIT_HOSTS = setOf(
    "bridge.local",
    "cdn.apple-mapkit.com"
)

fun isAllowedMapKitHost(uri: Uri?): Boolean {
    if (uri == null) return false
    if (uri.scheme?.lowercase() != "https") return false
    val host = uri.host?.lowercase() ?: return false
    return host in ALLOWED_MAPKIT_HOSTS || host.endsWith(".apple-mapkit.com")
}

@Composable
fun MapKitPreviewPanel(
    coordinates: GeoCoordinates?,
    destinationLabel: String,
    mapKitToken: String?,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val hasValidToken = !mapKitToken.isNullOrBlank() &&
        mapKitToken != "AWAITING_APPLE_DEVELOPER_TOKEN"
    var previewRequested by remember(coordinates, mapKitToken) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Map,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Apple MapKit JS Preview",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (!hasValidToken) {
                Text(
                    text = "Awaiting Credentials: Configure APPLE_MAPS_TOKEN to enable read-only Apple MapKit JS previews. External navigation handoff works offline and without a token.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("mapkit_awaiting_credentials")
                )
            } else if (coordinates == null) {
                Text(
                    text = "No explicit coordinates in this link. Use Navigation Handoff above to search by destination name or address.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!previewRequested) {
                Text(
                    text = "Lazy-loaded read-only Apple MapKit JS preview. Map tiles are not cached persistently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { previewRequested = true },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.testTag("load_mapkit_preview_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Load Interactive Map Preview")
                }
            } else {
                SandboxedMapKitWebView(
                    coordinates = coordinates,
                    destinationLabel = destinationLabel,
                    token = mapKitToken!!,
                    isDarkTheme = isDarkTheme
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedMapKitWebView(
    coordinates: GeoCoordinates,
    destinationLabel: String,
    token: String,
    isDarkTheme: Boolean
) {
    val payloadJson = remember(coordinates, destinationLabel, token, isDarkTheme) {
        JSONObject().apply {
            put("lat", coordinates.latitude)
            put("lon", coordinates.longitude)
            put("title", destinationLabel)
            put("subtitle", coordinates.formatted())
            put("token", token)
            put("dark", isDarkTheme)
        }.toString()
    }

    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .testTag("mapkit_webview"),
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    cacheMode = WebSettings.LOAD_NO_CACHE
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        return !isAllowedMapKitHost(request?.url)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript(
                            "window.renderAppleMapsPreview($payloadJson);",
                            null
                        )
                    }
                }
                loadUrl("file:///android_asset/mapkit_preview.html")
            }
        }
    )
}
