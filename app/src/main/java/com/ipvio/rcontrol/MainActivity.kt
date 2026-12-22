package com.ipvio.rcontrol

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.ipvio.rcontrol.ui.components.PinEntryDialog
import com.ipvio.rcontrol.ui.components.TopStatusBar
import com.ipvio.rcontrol.ui.i18n.resolveStrings
import com.ipvio.rcontrol.ui.screens.ConnectScreen
import com.ipvio.rcontrol.ui.screens.MediaDetailSheet
import com.ipvio.rcontrol.ui.screens.RemoteScreen
import com.ipvio.rcontrol.ui.screens.SearchScreen
import com.ipvio.rcontrol.ui.screens.SettingsScreen
import com.ipvio.rcontrol.ui.theme.IpvioRControlTheme
import com.ipvio.rcontrol.ui.theme.RControlTheme
import com.ipvio.rcontrol.vm.AppTab
import com.ipvio.rcontrol.vm.RemoteViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleDeepLink(intent?.dataString)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val strings = resolveStrings(state.appLanguage)
            val layoutDirection = if (strings.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            IpvioRControlTheme(themeMode = state.themeMode) {
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    RControlScaffold(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.handleDeepLink(intent.dataString)
    }
}

@Composable
private fun RControlScaffold(viewModel: RemoteViewModel) {
    val state by viewModel.uiState.collectAsState()
    val strings = resolveStrings(state.appLanguage)
    val colors = RControlTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = colors.surface) {
                NavigationBarItem(
                    selected = state.activeTab == AppTab.REMOTE,
                    onClick = { viewModel.selectTab(AppTab.REMOTE) },
                    icon = { Icon(Icons.Rounded.SettingsRemote, contentDescription = strings.tabRemote) },
                    label = { Text(strings.tabRemote, maxLines = 1) }
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.SEARCH,
                    onClick = { viewModel.selectTab(AppTab.SEARCH) },
                    icon = { Icon(Icons.Rounded.Movie, contentDescription = strings.tabSearch) },
                    label = { Text(strings.movies, maxLines = 1) }
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.CONNECT,
                    onClick = { viewModel.selectTab(AppTab.CONNECT) },
                    icon = { Icon(Icons.Rounded.Radar, contentDescription = strings.tabConnect) },
                    label = { Text(strings.tabConnect, maxLines = 1) }
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.SETTINGS,
                    onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = strings.tabSettings) },
                    label = { Text(strings.tabSettings, maxLines = 1) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TopStatusBar(
                connectionState = state.connectionState,
                deviceLabel = state.connectedDevice?.let { "${it.host}:${it.port}" },
                latencyMs = state.latencyMs,
                isScanning = state.isScanning,
                strings = strings,
                onStatusClick = { viewModel.selectTab(AppTab.CONNECT) },
                onRescan = {
                    viewModel.selectTab(AppTab.CONNECT)
                    viewModel.startScan(autoConnectIfSingle = false)
                }
            )

            Box(modifier = Modifier.weight(1f)) {
                when (state.activeTab) {
                    AppTab.REMOTE -> RemoteScreen(
                        playback = state.playback,
                        colourKeys = state.colourKeys,
                        hapticsEnabled = state.hapticsEnabled,
                        strings = strings,
                        onKey = { key, hold -> viewModel.sendKey(key, hold) },
                        onControl = { cmd, value -> viewModel.control(cmd, value) }
                    )
                    AppTab.SEARCH -> SearchScreen(
                        query = state.searchQuery,
                        filter = state.searchFilter,
                        loading = state.searchLoading,
                        response = state.searchResponse,
                        movieCategories = state.movieCategories,
                        browseCategory = state.browseCategory,
                        browseItems = state.browseItems,
                        browseLoading = state.browseLoading,
                        strings = strings,
                        onQueryChange = viewModel::onSearchQueryChange,
                        onFilterChange = viewModel::setSearchFilter,
                        onOpenCategory = viewModel::openMovieCategory,
                        onOpenDetail = viewModel::openMediaDetail,
                        onQuickPlay = { item -> viewModel.playMedia(item) }
                    )
                    AppTab.CONNECT -> ConnectScreen(
                        discoveredDevices = state.discoveredDevices,
                        savedDevices = state.savedDevices,
                        isScanning = state.isScanning,
                        scanProgress = state.scanProgress,
                        scanTotal = state.scanTotal,
                        scanSubnet = state.scanSubnet,
                        strings = strings,
                        onStartScan = { viewModel.startScan(autoConnectIfSingle = false) },
                        onSelectDiscovered = { d ->
                            val saved = state.savedDevices.firstOrNull { it.host == d.host }
                            if (saved != null && saved.code.isNotBlank()) {
                                viewModel.connect(d.host, d.port, saved.code, label = saved.label)
                            } else {
                                viewModel.promptForPin(d.host, d.port)
                            }
                        },
                        onSelectSaved = { d -> viewModel.connect(d.host, d.port, d.code, label = d.label) },
                        onRemoveSaved = viewModel::removeSavedDevice,
                        onManualConnect = { host, port, code -> viewModel.connect(host, port, code) }
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        connectedDevice = state.connectedDevice,
                        playlists = state.playlists,
                        playlistsLoading = state.playlistsLoading,
                        autoConnect = state.autoConnect,
                        hapticsEnabled = state.hapticsEnabled,
                        themeMode = state.themeMode,
                        appLanguage = state.appLanguage,
                        strings = strings,
                        onRefreshPlaylists = viewModel::loadPlaylists,
                        onSetActivePlaylist = viewModel::setMainPlaylist,
                        onRenamePlaylist = viewModel::renamePlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onAutoConnectChange = viewModel::setAutoConnect,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onThemeChange = viewModel::setThemeMode,
                        onLanguageChange = viewModel::setAppLanguage,
                        onSendM3u = { url, name ->
                            viewModel.sendM3uPlaylist(
                                url = url,
                                name = name,
                                successMsg = strings.m3uSentSuccess,
                                invalidMsg = strings.m3uInvalidUrl
                            )
                        },
                        onDisconnect = viewModel::disconnect
                    )
                }
            }
        }
    }

    state.selectedItem?.let { item ->
        MediaDetailSheet(
            item = item,
            info = state.selectedInfo,
            episodes = state.selectedEpisodes,
            loading = state.detailLoading,
            strings = strings,
            onDismiss = viewModel::closeMediaDetail,
            onPlay = { season, episode ->
                viewModel.playMedia(item, season, episode)
                viewModel.closeMediaDetail()
            },
            onToggleFav = { viewModel.toggleFavorite(item.id) }
        )
    }

    if (state.showPinDialog) {
        PinEntryDialog(
            host = state.pendingHost,
            port = state.pendingPort,
            errorCode = state.pinDialogError,
            strings = strings,
            onDismiss = viewModel::dismissPinDialog,
            onSubmit = { code -> viewModel.connect(state.pendingHost, state.pendingPort, code) }
        )
    }
}
