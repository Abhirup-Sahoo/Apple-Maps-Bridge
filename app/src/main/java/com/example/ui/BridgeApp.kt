package com.example.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.ThemeMode
import com.example.engine.HandoffOutcome
import com.example.engine.NavigationHandoff
import com.example.ui.screens.DestinationScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LegalInfoScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AppleMapsBridgeTheme

object BridgeRoutes {
    const val HOME = "bridge_home"
    const val SAVED = "bridge_saved"
    const val SETTINGS = "bridge_settings"
    const val DESTINATION = "bridge_destination"
    const val LEGAL_BASE = "bridge_legal"
    const val LEGAL_PATTERN = "$LEGAL_BASE/{docType}"

    fun legalRoute(type: LegalDocumentType): String = "$LEGAL_BASE/${type.name}"
}

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelTab(
        route = BridgeRoutes.HOME,
        labelRes = R.string.nav_bridge,
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_bridge"
    ),
    TopLevelTab(
        route = BridgeRoutes.SAVED,
        labelRes = R.string.nav_saved,
        selectedIcon = Icons.Filled.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder,
        testTag = "nav_saved"
    ),
    TopLevelTab(
        route = BridgeRoutes.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun AppleMapsBridgeApp(viewModel: BridgeViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val destinationTrigger by viewModel.openDestinationTrigger.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isTopLevelRoute = currentRoute in setOf(
        BridgeRoutes.HOME,
        BridgeRoutes.SAVED,
        BridgeRoutes.SETTINGS
    )

    // Navigate smoothly to Destination Preview whenever a link is inspected or received via Intent
    LaunchedEffect(destinationTrigger) {
        if (destinationTrigger > 0L) {
            if (navController.currentDestination?.route != BridgeRoutes.DESTINATION) {
                navController.navigate(BridgeRoutes.DESTINATION) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    AppleMapsBridgeTheme(themeMode = uiState.preferences.themeMode) {
        val isDark = when (uiState.preferences.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (isTopLevelRoute && !useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            TOP_LEVEL_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isTopLevelRoute && useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            TOP_LEVEL_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = BridgeRoutes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(BridgeRoutes.HOME) {
                            HomeScreen(
                                inputUrl = uiState.inputUrl,
                                inputError = uiState.inputError,
                                recentLinks = uiState.recentLinks,
                                onInputChanged = viewModel::onInputChanged,
                                onClearInput = viewModel::clearInput,
                                onPasteClicked = {
                                    val pasted = NavigationHandoff.readClipboardText(context)
                                    if (pasted.isNullOrBlank()) {
                                        viewModel.showMessage("Clipboard is empty")
                                    } else {
                                        viewModel.onInputChanged(pasted)
                                    }
                                },
                                onInspectClicked = {
                                    viewModel.inspectInput(uiState.inputUrl)
                                },
                                onOpenRecent = viewModel::openStoredEntry,
                                onRemoveRecent = viewModel::deleteHistoryEntry,
                                onClearRecents = viewModel::clearUnsavedRecents
                            )
                        }

                        composable(BridgeRoutes.SAVED) {
                            SavedScreen(
                                savedLinks = uiState.savedLinks,
                                onOpenSaved = viewModel::openStoredEntry,
                                onRemoveSaved = viewModel::removeSaved
                            )
                        }

                        composable(BridgeRoutes.SETTINGS) {
                            SettingsScreen(
                                preferences = uiState.preferences,
                                isMapKitConfigured = uiState.isMapKitTokenConfigured,
                                recentCount = uiState.recentLinks.size,
                                onSelectTheme = viewModel::setThemeMode,
                                onSelectHandoff = viewModel::setHandoffPreference,
                                onToggleSaveRecents = viewModel::setSaveRecentHistory,
                                onClearUnsavedRecents = viewModel::clearUnsavedRecents,
                                onOpenLegalDocument = { doc ->
                                    navController.navigate(BridgeRoutes.legalRoute(doc))
                                }
                            )
                        }

                        composable(BridgeRoutes.DESTINATION) {
                            DestinationScreen(
                                destinationState = uiState.destinationState,
                                isSaved = uiState.isActiveDestinationSaved,
                                handoffPreference = uiState.preferences.handoffPreference,
                                mapKitToken = viewModel.mapKitTokenForPreview,
                                isDarkTheme = isDark,
                                onNavigateBack = {
                                    if (!navController.popBackStack()) {
                                        navController.navigate(BridgeRoutes.HOME) {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onToggleSave = viewModel::toggleSaveActiveDestination,
                                onRetryResolution = viewModel::retryShortLinkResolution,
                                onCopyText = { label, value ->
                                    val copied = NavigationHandoff.copyToClipboard(context, label, value)
                                    viewModel.showMessage(
                                        if (copied) "Copied $label" else "Unable to access clipboard"
                                    )
                                },
                                onShare = { result ->
                                    val outcome = NavigationHandoff.shareDestination(context, result)
                                    if (outcome is HandoffOutcome.Failed) {
                                        viewModel.showMessage(outcome.message)
                                    }
                                },
                                onOpenNavigation = { result ->
                                    val outcome = NavigationHandoff.openNavigation(
                                        context = context,
                                        result = result,
                                        preference = uiState.preferences.handoffPreference
                                    )
                                    if (outcome is HandoffOutcome.Failed) {
                                        viewModel.showMessage(outcome.message)
                                    }
                                },
                                onOpenOriginal = { result ->
                                    val outcome = NavigationHandoff.openOriginalAppleMaps(context, result)
                                    if (outcome is HandoffOutcome.Failed) {
                                        viewModel.showMessage(outcome.message)
                                    }
                                }
                            )
                        }

                        composable(
                            route = BridgeRoutes.LEGAL_PATTERN,
                            arguments = listOf(navArgument("docType") { type = NavType.StringType })
                        ) { entry ->
                            val rawType = entry.arguments?.getString("docType")
                            val docType = LegalDocumentType.entries.firstOrNull { it.name == rawType }
                                ?: LegalDocumentType.ABOUT
                            LegalInfoScreen(
                                documentType = docType,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
