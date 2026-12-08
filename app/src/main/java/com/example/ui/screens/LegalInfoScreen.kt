package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.LegalDocumentType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalInfoScreen(
    documentType: LegalDocumentType,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val sections: List<Pair<String, String>> = when (documentType) {
        LegalDocumentType.ABOUT -> listOf(
            "Purpose" to "Apple Maps Bridge is an interoperability utility that parses shared HTTPS Apple Maps links on Android so you can inspect destination metadata, copy coordinates, share links or QR codes, and hand off destinations to your preferred navigation app.",
            "Not a Replacement Mapping Service" to "This application does not attempt to replace or replicate Apple's proprietary Maps application. It operates strictly as a link inspection and handoff bridge.",
            "Supported Link Types" to "Supports HTTPS links on maps.apple.com (/place, /search, /directions, /frame, coordinate and address queries) as well as controlled HTTPS short-link resolution on maps.apple.",
            "Version" to "Apple Maps Bridge 1.0.0 — Android Native Edition (Kotlin + Jetpack Compose)."
        )
        LegalDocumentType.PRIVACY -> listOf(
            "Local-First Architecture" to "URL parsing, QR code generation, recent link history, and saved bookmarks run entirely on your Android device. No user account or cloud server is required.",
            "Zero Location Permissions" to "Apple Maps Bridge does not request GPS, coarse location, or background location permissions. It only processes the links you explicitly paste or share into the app.",
            "Controlled Short-Link Resolution" to "When you inspect a shortened maps.apple link, the app performs an HTTPS-only redirect check strictly allowlisted to maps.apple and maps.apple.com while blocking private/internal network targets.",
            "Data Retention" to "You can disable local recent-link storage or clear your unsaved link history at any time in Settings."
        )
        LegalDocumentType.TERMS -> listOf(
            "Non-Affiliation & Trademarks" to "Apple Maps Bridge is an independent interoperability utility and is not affiliated with, endorsed by, or sponsored by Apple Inc. Apple, Apple Maps, and MapKit are trademarks of Apple Inc.",
            "Apple MapKit JS Compliance" to "Optional interactive map previews use official Apple MapKit JS only when authorized by a valid developer token, preserve Apple attribution, avoid persistent tile/data caching, and do not provide turn-by-turn navigation.",
            "External Navigation Handoff" to "Opening a destination in Google Maps, OpenStreetMap, Apple Maps Web, or another installed Android maps application hands control over to that service under its own terms and privacy policy.",
            "As-Is Utility" to "Location metadata is displayed strictly as encoded in the shared URL without fabrication. Always verify addresses and routes before traveling."
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = documentType.title,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("legal_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("legal_info_screen"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(sections.size) { idx ->
                    val (heading, body) = sections[idx]
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
