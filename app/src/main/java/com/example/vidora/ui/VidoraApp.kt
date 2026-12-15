package com.example.vidora.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.vidora.ui.components.DownloadConfirmationDialog
import com.example.vidora.ui.components.MediaQualityBottomSheet
import com.example.vidora.ui.screens.BrowserScreen
import com.example.vidora.ui.screens.DownloadsAndAdaptersScreen
import com.example.vidora.ui.screens.QaLabScreen
import com.example.vidora.ui.theme.CyanContainer
import com.example.vidora.ui.theme.ElectricCyan
import com.example.vidora.ui.theme.MidnightSurface
import com.example.vidora.ui.theme.ObsidianVoid
import com.example.vidora.ui.theme.TextSecondary

const val ROUTE_BROWSER = "browser"
const val ROUTE_QA_LAB = "qa_lab"
const val ROUTE_DOWNLOADS = "downloads"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

@Composable
fun VidoraApp(
    viewModel: VidoraViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_BROWSER

    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val detectedMedia by viewModel.detectedMedia.collectAsStateWithLifecycle()
    val activeMedia by viewModel.activeMedia.collectAsStateWithLifecycle()
    val smartButtonState by viewModel.smartButtonState.collectAsStateWithLifecycle()
    val bannerNotification by viewModel.bannerNotification.collectAsStateWithLifecycle()
    val sessionDownloads by viewModel.sessionDownloads.collectAsStateWithLifecycle()
    val qaRecords by viewModel.qaRecords.collectAsStateWithLifecycle()
    val adapters by viewModel.adapters.collectAsStateWithLifecycle()
    val isQualitySheetOpen by viewModel.isQualitySheetOpen.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusToast) {
        val msg = statusToast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusToast()
        }
    }

    val tabs = listOf(
        NavTab(
            route = ROUTE_BROWSER,
            labelRes = R.string.nav_browser,
            selectedIcon = Icons.Filled.Language,
            unselectedIcon = Icons.Outlined.Language,
            tag = "tab_browser",
        ),
        NavTab(
            route = ROUTE_QA_LAB,
            labelRes = R.string.nav_qa_lab,
            selectedIcon = Icons.Filled.Science,
            unselectedIcon = Icons.Outlined.Science,
            tag = "tab_qa_lab",
        ),
        NavTab(
            route = ROUTE_DOWNLOADS,
            labelRes = R.string.nav_downloads_adapters,
            selectedIcon = Icons.Filled.CloudDownload,
            unselectedIcon = Icons.Outlined.CloudDownload,
            tag = "tab_downloads",
        ),
    )

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MidnightSurface,
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val badgeCount = if (tab.route == ROUTE_DOWNLOADS) sessionDownloads.size else 0
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateTab(tab.route) },
                        icon = {
                            if (badgeCount > 0) {
                                BadgedBox(badge = { Badge { Text("$badgeCount") } }) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(tab.labelRes),
                                maxLines = 1,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ElectricCyan,
                            selectedTextColor = ElectricCyan,
                            indicatorColor = CyanContainer,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                        ),
                        modifier = Modifier.testTag(tab.tag),
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_BROWSER,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable(ROUTE_BROWSER) {
                BrowserScreen(
                    browserState = browserState,
                    detectedMedia = detectedMedia,
                    activeMedia = activeMedia,
                    smartButtonState = smartButtonState,
                    bannerNotification = bannerNotification,
                    onAddressChange = viewModel::onAddressInputChanged,
                    onNavigateInput = viewModel::navigateToInputUrl,
                    onBack = viewModel::goBack,
                    onForward = viewModel::goForward,
                    onReload = viewModel::reload,
                    onRescan = viewModel::rescanPage,
                    onAttachWebActions = viewModel::attachWebActions,
                    onPageStarted = viewModel::onPageStarted,
                    onPageFinished = viewModel::onPageFinished,
                    onProgressChanged = viewModel::onProgressChanged,
                    onJsMediaSnapshot = viewModel::onJsMediaSnapshot,
                    onSmartButtonClick = viewModel::openQualitySheet,
                    onDismissBanner = viewModel::dismissBanner,
                    onLaunchQaScenario = { scenario ->
                        viewModel.openQaScenarioInBrowser(scenario)
                    },
                    onNavigateToQaLab = { navigateTab(ROUTE_QA_LAB) },
                )
            }
            composable(ROUTE_QA_LAB) {
                QaLabScreen(
                    qaRecords = qaRecords,
                    onRunComprehensiveVerification = viewModel::runComprehensiveQaVerification,
                    onOpenScenarioInBrowser = { scenario ->
                        navigateTab(ROUTE_BROWSER)
                        viewModel.openQaScenarioInBrowser(scenario)
                    },
                )
            }
            composable(ROUTE_DOWNLOADS) {
                DownloadsAndAdaptersScreen(
                    downloads = sessionDownloads,
                    adapters = adapters,
                    onToggleAdapter = viewModel::toggleAdapterEnabled,
                    onRegisterDynamicAdapter = viewModel::registerDynamicAdapter,
                )
            }
        }
    }

    if (isQualitySheetOpen) {
        MediaQualityBottomSheet(
            detectedMediaList = detectedMedia,
            activeMedia = activeMedia,
            onSelectMedia = viewModel::selectDetectedMedia,
            onDismiss = viewModel::closeQualitySheet,
            onRequestDownload = viewModel::requestDownloadConfirmation,
        )
    }

    DownloadConfirmationDialog(
        pending = pendingConfirmation,
        onConfirm = viewModel::confirmAndStartDownload,
        onDismiss = viewModel::cancelDownloadConfirmation,
    )
}
