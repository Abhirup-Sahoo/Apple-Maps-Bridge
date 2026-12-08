package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.AppleMapsParseResult
import com.example.engine.HandoffPreference
import com.example.engine.ResolutionStatus
import com.example.ui.DestinationUiState
import com.example.ui.components.MapKitPreviewPanel
import com.example.ui.components.QrCodeBottomSheet
import com.example.ui.components.iconForLinkType
import com.example.ui.theme.BridgeMonoStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DestinationScreen(
    destinationState: DestinationUiState,
    isSaved: Boolean,
    handoffPreference: HandoffPreference,
    mapKitToken: String?,
    isDarkTheme: Boolean,
    onNavigateBack: () -> Unit,
    onToggleSave: () -> Unit,
    onRetryResolution: () -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onShare: (AppleMapsParseResult) -> Unit,
    onOpenNavigation: (AppleMapsParseResult) -> Unit,
    onOpenOriginal: (AppleMapsParseResult) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    var showQrSheet by remember { mutableStateOf(false) }

    val activeResult = when (destinationState) {
        is DestinationUiState.Ready -> destinationState.result
        is DestinationUiState.Error -> destinationState.result
        else -> null
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = "Destination Preview",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            actions = {
                if (destinationState is DestinationUiState.Ready) {
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier.testTag("save_destination_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isSaved) {
                                stringResource(R.string.action_unsave)
                            } else {
                                stringResource(R.string.action_save)
                            },
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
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
            when (destinationState) {
                DestinationUiState.Idle -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Inspect an Apple Maps link from the Bridge tab.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is DestinationUiState.Resolving -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 640.dp)
                            .padding(24.dp)
                            .testTag("resolving_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Resolving Apple Maps short link…",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = destinationState.originalUrl,
                            style = BridgeMonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                is DestinationUiState.Error -> {
                    ErrorDestinationContent(
                        result = destinationState.result,
                        onCopyText = onCopyText,
                        onNavigateBack = onNavigateBack
                    )
                }

                is DestinationUiState.Ready -> {
                    ReadyDestinationContent(
                        result = destinationState.result,
                        handoffPreference = handoffPreference,
                        mapKitToken = mapKitToken,
                        isDarkTheme = isDarkTheme,
                        onRetryResolution = onRetryResolution,
                        onCopyText = onCopyText,
                        onShare = { onShare(destinationState.result) },
                        onShowQr = { showQrSheet = true },
                        onOpenNavigation = { onOpenNavigation(destinationState.result) },
                        onOpenOriginal = { onOpenOriginal(destinationState.result) }
                    )
                }
            }
        }
    }

    if (showQrSheet && activeResult != null) {
        QrCodeBottomSheet(
            title = activeResult.displayTitle,
            url = activeResult.originalUrl,
            onCopyUrl = {
                onCopyText("Apple Maps URL", activeResult.originalUrl)
                showQrSheet = false
            },
            onDismiss = { showQrSheet = false }
        )
    }
}

@Composable
private fun ReadyDestinationContent(
    result: AppleMapsParseResult,
    handoffPreference: HandoffPreference,
    mapKitToken: String?,
    isDarkTheme: Boolean,
    onRetryResolution: () -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onShare: () -> Unit,
    onShowQr: () -> Unit,
    onOpenNavigation: () -> Unit,
    onOpenOriginal: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .testTag("destination_ready_content"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Primary title & classification header
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = iconForLinkType(result.type),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = result.type.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = result.resolutionStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        result.transportMode?.let { mode ->
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = mode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = result.displayTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("destination_title")
                    )

                    result.address?.takeIf { it.isNotBlank() && it != result.displayTitle }?.let { addr ->
                        Text(
                            text = addr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("destination_address")
                        )
                    }
                }
            }
        }

        // Resolution error or warning notice (with manual retry for failed short links)
        if (result.resolutionStatus == ResolutionStatus.RESOLUTION_FAILED && !result.errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resolution_failed_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = result.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        OutlinedButton(
                            onClick = onRetryResolution,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag("retry_resolution_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Short Link Resolution")
                        }
                    }
                }
            }
        } else if (result.warnings.isNotEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = result.warnings.first(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Primary navigation handoff CTA + Apple Maps Web fallback
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenNavigation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("open_navigation_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (handoffPreference) {
                            HandoffPreference.SYSTEM_CHOOSER -> stringResource(R.string.action_open_navigation)
                            HandoffPreference.GOOGLE_MAPS -> "Open in Google Maps"
                            HandoffPreference.OPENSTREETMAP -> "Open in OpenStreetMap"
                            HandoffPreference.APPLE_MAPS_WEB -> stringResource(R.string.action_open_original)
                        }
                    )
                }

                // Utility action row: Copy, Share, QR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopyText("Apple Maps URL", result.originalUrl) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_link_button"),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Copy", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_link_button"),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Share", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onShowQr,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("qr_code_button"),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode2,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("QR", maxLines = 1)
                    }
                }

                if (handoffPreference != HandoffPreference.APPLE_MAPS_WEB) {
                    OutlinedButton(
                        onClick = onOpenOriginal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_original_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_open_original))
                    }
                }
            }
        }

        // Permitted Apple MapKit JS preview / compliance notice
        item {
            MapKitPreviewPanel(
                coordinates = result.coordinates,
                destinationLabel = result.displayTitle,
                mapKitToken = mapKitToken,
                isDarkTheme = isDarkTheme
            )
        }

        // Structured extracted metadata card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Extracted Location Data",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )

                    result.coordinates?.let { coords ->
                        MetadataRow(
                            label = "Coordinates (WGS84)",
                            value = coords.formatDecimal(),
                            secondary = coords.formatDms(),
                            isMono = true,
                            copyTag = "copy_coords_button",
                            onCopy = { onCopyText("Coordinates", coords.formatDecimal()) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    result.source?.takeIf { it.isNotBlank() }?.let { src ->
                        MetadataRow(
                            label = "Origin",
                            value = src,
                            onCopy = { onCopyText("Origin", src) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    result.destination?.takeIf { it.isNotBlank() }?.let { dest ->
                        MetadataRow(
                            label = "Destination",
                            value = dest,
                            onCopy = { onCopyText("Destination", dest) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    result.address?.takeIf { it.isNotBlank() }?.let { addr ->
                        MetadataRow(
                            label = "Address",
                            value = addr,
                            onCopy = { onCopyText("Address", addr) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    result.placeId?.takeIf { it.isNotBlank() }?.let { pid ->
                        MetadataRow(
                            label = "Apple Place Identifier",
                            value = pid,
                            isMono = true,
                            onCopy = { onCopyText("Place ID", pid) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    MetadataRow(
                        label = "Original Apple Maps URL",
                        value = result.originalUrl,
                        isMono = true,
                        onCopy = { onCopyText("Original URL", result.originalUrl) }
                    )

                    result.resolvedUrl?.takeIf { it != result.originalUrl }?.let { resolved ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MetadataRow(
                            label = "Resolved Target URL",
                            value = resolved,
                            isMono = true,
                            onCopy = { onCopyText("Resolved URL", resolved) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorDestinationContent(
    result: AppleMapsParseResult,
    onCopyText: (label: String, value: String) -> Unit,
    onNavigateBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .padding(20.dp)
            .testTag("destination_error_content"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Unsupported or Invalid Link",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Text(
                    text = result.errorMessage ?: "This URL is not a supported HTTPS Apple Maps link.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        if (result.originalUrl.isNotBlank()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Received Input",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = result.originalUrl,
                        style = BridgeMonoStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (result.originalUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = { onCopyText("Input text", result.originalUrl) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("Copy Input")
                }
            }
            Button(
                onClick = onNavigateBack,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Back to Bridge")
            }
        }
    }
}

@Composable
private fun MetadataRow(
    label: String,
    value: String,
    secondary: String? = null,
    isMono: Boolean = false,
    copyTag: String? = null,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = if (isMono) BridgeMonoStyle else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!secondary.isNullOrBlank()) {
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(
            onClick = onCopy,
            modifier = if (copyTag != null) Modifier.testTag(copyTag) else Modifier
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Copy $label",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
