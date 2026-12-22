package com.ipvio.rcontrol.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ipvio.rcontrol.data.ApiResult
import com.ipvio.rcontrol.data.AppLanguage
import com.ipvio.rcontrol.data.AppThemeMode
import com.ipvio.rcontrol.data.CategoryItem
import com.ipvio.rcontrol.data.ColourKeysConfig
import com.ipvio.rcontrol.data.ConnectionState
import com.ipvio.rcontrol.data.DeviceStore
import com.ipvio.rcontrol.data.DiscoveredDevice
import com.ipvio.rcontrol.data.EpisodeItem
import com.ipvio.rcontrol.data.MediaItem
import com.ipvio.rcontrol.data.PlaybackState
import com.ipvio.rcontrol.data.PlaylistItem
import com.ipvio.rcontrol.data.RemoteKey
import com.ipvio.rcontrol.data.SavedDevice
import com.ipvio.rcontrol.data.ScanEvent
import com.ipvio.rcontrol.data.SearchResponse
import com.ipvio.rcontrol.data.TitleInfo
import com.ipvio.rcontrol.network.IpvioClient
import com.ipvio.rcontrol.network.LanScanner
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppTab { REMOTE, SEARCH, CONNECT, SETTINGS }
enum class SearchFilter { ALL, LIVE, MOVIES, SERIES }

data class UiState(
    val activeTab: AppTab = AppTab.REMOTE,
    val connectionState: ConnectionState = ConnectionState.OFFLINE,
    val connectedDevice: SavedDevice? = null,
    val latencyMs: Long = 0L,
    val savedDevices: List<SavedDevice> = emptyList(),
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),
    val isScanning: Boolean = false,
    val scanProgress: Int = 0,
    val scanTotal: Int = 0,
    val scanSubnet: String = "",
    val playback: PlaybackState = PlaybackState(),
    val colourKeys: ColourKeysConfig = ColourKeysConfig(),
    // Playlists
    val playlists: List<PlaylistItem> = emptyList(),
    val playlistsLoading: Boolean = false,
    // Search & Browse
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val searchLoading: Boolean = false,
    val searchResponse: SearchResponse = SearchResponse(),
    val movieCategories: List<CategoryItem> = emptyList(),
    val browseCategory: CategoryItem? = null,
    val browseItems: List<MediaItem> = emptyList(),
    val browseLoading: Boolean = false,
    // Title detail modal
    val selectedItem: MediaItem? = null,
    val selectedInfo: TitleInfo? = null,
    val selectedEpisodes: List<EpisodeItem> = emptyList(),
    val detailLoading: Boolean = false,
    // Pairing dialog
    val showPinDialog: Boolean = false,
    val pinDialogError: String = "",
    val pendingHost: String = "",
    val pendingPort: Int = IpvioClient.DEFAULT_PORT,
    // Prefs
    val autoConnect: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val toastMessage: String? = null
)

class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val store = DeviceStore(application)
    private val api = IpvioClient()
    private val scanner = LanScanner(application)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var pollJob: Job? = null
    private var searchJob: Job? = null
    private var bootstrapped = false

    init {
        viewModelScope.launch {
            store.prefsFlow.collect { prefs ->
                _uiState.update {
                    it.copy(
                        savedDevices = prefs.savedDevices,
                        autoConnect = prefs.autoConnect,
                        hapticsEnabled = prefs.hapticsEnabled,
                        themeMode = prefs.themeMode,
                        appLanguage = prefs.appLanguage
                    )
                }
                if (!bootstrapped) {
                    bootstrapped = true
                    if (prefs.autoConnect) {
                        val last = prefs.savedDevices.firstOrNull { it.id == prefs.lastDeviceId }
                            ?: prefs.savedDevices.firstOrNull()
                        if (last != null && last.code.isNotBlank()) {
                            connect(last.host, last.port, last.code, label = last.label, silentOnFail = true)
                        } else {
                            startScan(autoConnectIfSingle = false)
                        }
                    } else {
                        _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
                    }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.SETTINGS && _uiState.value.connectionState == ConnectionState.CONNECTED) {
            loadPlaylists()
        }
        if (tab == AppTab.SEARCH && _uiState.value.connectionState == ConnectionState.CONNECTED && _uiState.value.movieCategories.isEmpty()) {
            loadMovieCategories()
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun handleDeepLink(rawUrl: String?) {
        val parsed = IpvioClient.parseRemoteUrl(rawUrl) ?: return
        connect(parsed.host, parsed.port, parsed.code)
    }

    fun startScan(autoConnectIfSingle: Boolean = false) {
        if (scanJob?.isActive == true) return
        val priorityHosts = buildList {
            _uiState.value.connectedDevice?.host?.let { add(it) }
            addAll(_uiState.value.savedDevices.map { it.host })
        }
        _uiState.update {
            it.copy(
                isScanning = true,
                discoveredDevices = emptyList(),
                scanProgress = 0,
                scanTotal = 254,
                connectionState = if (it.connectionState == ConnectionState.CONNECTED) {
                    ConnectionState.CONNECTED
                } else {
                    ConnectionState.SCANNING
                }
            )
        }
        scanJob = viewModelScope.launch {
            scanner.scan(priorityHosts).collect { event ->
                when (event) {
                    is ScanEvent.Progress -> _uiState.update {
                        it.copy(scanProgress = event.scanned, scanTotal = event.total, scanSubnet = event.message)
                    }
                    is ScanEvent.Found -> _uiState.update { state ->
                        val updated = (state.discoveredDevices.filterNot { it.id == event.device.id } + event.device)
                            .sortedBy { it.latencyMs }
                        state.copy(discoveredDevices = updated)
                    }
                    is ScanEvent.Finished -> {
                        _uiState.update { state ->
                            val nextState = if (state.connectionState == ConnectionState.SCANNING) {
                                ConnectionState.OFFLINE
                            } else state.connectionState
                            state.copy(isScanning = false, connectionState = nextState)
                        }
                        if (autoConnectIfSingle && _uiState.value.connectionState != ConnectionState.CONNECTED) {
                            val first = _uiState.value.discoveredDevices.firstOrNull()
                            if (first != null) {
                                val saved = _uiState.value.savedDevices.firstOrNull { it.host == first.host }
                                if (saved != null && saved.code.isNotBlank()) {
                                    connect(first.host, first.port, saved.code, label = saved.label)
                                } else {
                                    promptForPin(first.host, first.port)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun promptForPin(host: String, port: Int, error: String = "") {
        _uiState.update {
            it.copy(showPinDialog = true, pinDialogError = error, pendingHost = host.trim(), pendingPort = port)
        }
    }

    fun dismissPinDialog() {
        _uiState.update { it.copy(showPinDialog = false, pinDialogError = "") }
    }

    fun connect(
        host: String,
        port: Int = IpvioClient.DEFAULT_PORT,
        code: String,
        label: String = "",
        silentOnFail: Boolean = false
    ) {
        val cleanHost = host.trim()
        val cleanCode = code.trim()
        if (cleanHost.isBlank()) return
        if (cleanCode.isBlank()) {
            promptForPin(cleanHost, port)
            return
        }

        _uiState.update {
            it.copy(connectionState = ConnectionState.CONNECTING, pendingHost = cleanHost, pendingPort = port, pinDialogError = "")
        }

        viewModelScope.launch {
            api.configure(cleanHost, port, cleanCode)
            when (val res = api.getState()) {
                is ApiResult.Success -> {
                    val saved = SavedDevice(
                        host = cleanHost,
                        port = port,
                        code = cleanCode,
                        label = label.ifBlank { cleanHost },
                        lastConnectedMs = System.currentTimeMillis()
                    )
                    store.saveDevice(saved)
                    _uiState.update {
                        it.copy(
                            connectionState = ConnectionState.CONNECTED,
                            connectedDevice = saved,
                            latencyMs = res.latencyMs,
                            playback = res.data,
                            showPinDialog = false,
                            pinDialogError = "",
                            activeTab = if (it.activeTab == AppTab.CONNECT) AppTab.REMOTE else it.activeTab
                        )
                    }
                    startPolling()
                    loadColourKeys()
                    loadPlaylists()
                    loadMovieCategories()
                }
                is ApiResult.WrongCode -> _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.AUTH_REQUIRED,
                        showPinDialog = true,
                        pinDialogError = "WRONG_CODE",
                        pendingHost = cleanHost,
                        pendingPort = port
                    )
                }
                is ApiResult.RateLimited -> _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.RATE_LIMITED,
                        showPinDialog = true,
                        pinDialogError = "RATE_LIMITED",
                        pendingHost = cleanHost,
                        pendingPort = port
                    )
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            connectionState = ConnectionState.OFFLINE,
                            toastMessage = if (silentOnFail) null else res.message
                        )
                    }
                    if (silentOnFail) startScan(autoConnectIfSingle = false)
                }
            }
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        api.clear()
        _uiState.update {
            it.copy(
                connectionState = ConnectionState.OFFLINE,
                connectedDevice = null,
                playback = PlaybackState(),
                playlists = emptyList(),
                movieCategories = emptyList(),
                browseCategory = null,
                browseItems = emptyList(),
                latencyMs = 0L,
                activeTab = AppTab.CONNECT
            )
        }
    }

    fun removeSavedDevice(id: String) {
        viewModelScope.launch { store.removeDevice(id) }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(2_500L)
                if (_uiState.value.connectionState != ConnectionState.CONNECTED) continue
                when (val res = api.getState()) {
                    is ApiResult.Success -> _uiState.update {
                        it.copy(playback = res.data, latencyMs = res.latencyMs, connectionState = ConnectionState.CONNECTED)
                    }
                    is ApiResult.WrongCode -> _uiState.update {
                        it.copy(connectionState = ConnectionState.AUTH_REQUIRED, showPinDialog = true, pinDialogError = "WRONG_CODE")
                    }
                    is ApiResult.RateLimited -> _uiState.update { it.copy(connectionState = ConnectionState.RATE_LIMITED) }
                    is ApiResult.Error -> _uiState.update { it.copy(connectionState = ConnectionState.OFFLINE) }
                }
            }
        }
    }

    private fun loadColourKeys() {
        viewModelScope.launch {
            when (val res = api.getColourKeys()) {
                is ApiResult.Success -> _uiState.update { it.copy(colourKeys = res.data) }
                else -> Unit
            }
        }
    }

    fun loadPlaylists() {
        if (_uiState.value.connectionState != ConnectionState.CONNECTED) return
        viewModelScope.launch {
            _uiState.update { it.copy(playlistsLoading = true) }
            when (val res = api.getPlaylists()) {
                is ApiResult.Success -> _uiState.update { it.copy(playlists = res.data, playlistsLoading = false) }
                else -> _uiState.update { it.copy(playlistsLoading = false) }
            }
        }
    }

    fun setMainPlaylist(index: Int) {
        viewModelScope.launch {
            when (val res = api.setMainPlaylist(index)) {
                is ApiResult.Success -> {
                    loadPlaylists()
                    loadMovieCategories()
                }
                is ApiResult.Error -> _uiState.update { it.copy(toastMessage = res.message) }
                else -> Unit
            }
        }
    }

    fun renamePlaylist(index: Int, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            when (val res = api.renamePlaylist(index, newName)) {
                is ApiResult.Success -> loadPlaylists()
                is ApiResult.Error -> _uiState.update { it.copy(toastMessage = res.message) }
                else -> Unit
            }
        }
    }

    fun deletePlaylist(index: Int) {
        viewModelScope.launch {
            when (val res = api.deletePlaylist(index)) {
                is ApiResult.Success -> loadPlaylists()
                is ApiResult.Error -> _uiState.update { it.copy(toastMessage = res.message) }
                else -> Unit
            }
        }
    }

    fun loadMovieCategories() {
        if (_uiState.value.connectionState != ConnectionState.CONNECTED) return
        viewModelScope.launch {
            when (val res = api.getBrowseCategories("m")) {
                is ApiResult.Success -> _uiState.update { it.copy(movieCategories = res.data) }
                else -> Unit
            }
        }
    }

    fun openMovieCategory(category: CategoryItem?) {
        _uiState.update { it.copy(browseCategory = category, browseItems = emptyList(), browseLoading = category != null) }
        if (category == null) return
        viewModelScope.launch {
            when (val res = api.getBrowseItems("m", category.group)) {
                is ApiResult.Success -> _uiState.update { it.copy(browseItems = res.data.first, browseLoading = false) }
                is ApiResult.Error -> _uiState.update { it.copy(browseLoading = false, toastMessage = res.message) }
                else -> _uiState.update { it.copy(browseLoading = false) }
            }
        }
    }

    fun openMediaDetail(item: MediaItem) {
        _uiState.update {
            it.copy(selectedItem = item, selectedInfo = null, selectedEpisodes = emptyList(), detailLoading = true)
        }
        viewModelScope.launch {
            val infoRes = api.getInfo(item.id)
            val info = (infoRes as? ApiResult.Success)?.data
            val episodes = if (item.kind == "s" || info?.kind == "s") {
                (api.getEpisodes(item.id) as? ApiResult.Success)?.data.orEmpty()
            } else emptyList()
            _uiState.update {
                it.copy(selectedInfo = info, selectedEpisodes = episodes, detailLoading = false)
            }
        }
    }

    fun closeMediaDetail() {
        _uiState.update {
            it.copy(selectedItem = null, selectedInfo = null, selectedEpisodes = emptyList(), detailLoading = false)
        }
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            when (val res = api.toggleFavorite(id)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        val updatedItem = state.selectedItem?.let { if (it.id == id) it.copy(isFav = res.data) else it }
                        state.copy(selectedItem = updatedItem)
                    }
                }
                is ApiResult.Error -> _uiState.update { it.copy(toastMessage = res.message) }
                else -> Unit
            }
        }
    }

    fun sendKey(key: RemoteKey, hold: Boolean = false) {
        if (_uiState.value.connectionState != ConnectionState.CONNECTED) {
            _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
            return
        }
        viewModelScope.launch {
            val res = if (key == RemoteKey.PLAY_PAUSE && _uiState.value.playback.active) {
                api.control("pause")
            } else {
                api.sendKey(key, hold = hold)
            }
            when (res) {
                is ApiResult.Success -> _uiState.update { it.copy(latencyMs = res.latencyMs) }
                is ApiResult.WrongCode -> _uiState.update {
                    it.copy(connectionState = ConnectionState.AUTH_REQUIRED, showPinDialog = true, pinDialogError = "WRONG_CODE")
                }
                is ApiResult.RateLimited -> _uiState.update { it.copy(connectionState = ConnectionState.RATE_LIMITED) }
                is ApiResult.Error -> {
                    if (res.httpCode != 404) {
                        _uiState.update { it.copy(toastMessage = res.message) }
                    }
                }
            }
        }
    }

    fun control(cmd: String, value: String = "") {
        if (_uiState.value.connectionState != ConnectionState.CONNECTED) return
        viewModelScope.launch {
            when (val res = api.control(cmd, value)) {
                is ApiResult.Success -> _uiState.update { it.copy(latencyMs = res.latencyMs) }
                is ApiResult.WrongCode -> _uiState.update {
                    it.copy(connectionState = ConnectionState.AUTH_REQUIRED, showPinDialog = true, pinDialogError = "WRONG_CODE")
                }
                is ApiResult.Error -> {
                    if (res.httpCode != 404) {
                        _uiState.update { it.copy(toastMessage = res.message) }
                    }
                }
                else -> Unit
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResponse = SearchResponse(), searchLoading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(320L)
            _uiState.update { it.copy(searchLoading = true) }
            when (val res = api.search(query.trim())) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(searchResponse = res.data, searchLoading = res.data.loading, latencyMs = res.latencyMs)
                }
                is ApiResult.WrongCode -> _uiState.update {
                    it.copy(searchLoading = false, connectionState = ConnectionState.AUTH_REQUIRED, showPinDialog = true, pinDialogError = "WRONG_CODE")
                }
                is ApiResult.Error -> _uiState.update { it.copy(searchLoading = false, toastMessage = res.message) }
                else -> _uiState.update { it.copy(searchLoading = false) }
            }
        }
    }

    fun setSearchFilter(filter: SearchFilter) {
        _uiState.update { it.copy(searchFilter = filter) }
    }

    fun playMedia(item: MediaItem, season: Int = 0, episode: Int = 0) {
        viewModelScope.launch {
            when (val res = api.play(item.id, season, episode)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(toastMessage = item.title, latencyMs = res.latencyMs)
                }
                is ApiResult.Error -> _uiState.update { it.copy(toastMessage = res.message) }
                is ApiResult.WrongCode -> _uiState.update {
                    it.copy(connectionState = ConnectionState.AUTH_REQUIRED, showPinDialog = true, pinDialogError = "WRONG_CODE")
                }
                else -> Unit
            }
        }
    }

    fun sendM3uPlaylist(url: String, name: String, successMsg: String, invalidMsg: String) {
        val clean = url.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            _uiState.update { it.copy(toastMessage = invalidMsg) }
            return
        }
        viewModelScope.launch {
            when (val res = api.sendM3uPlaylist(clean, name)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(toastMessage = successMsg) }
                    loadPlaylists()
                }
                is ApiResult.Error -> _uiState.update { it.copy(toastMessage = res.message) }
                is ApiResult.WrongCode -> _uiState.update {
                    it.copy(connectionState = ConnectionState.AUTH_REQUIRED, showPinDialog = true, pinDialogError = "WRONG_CODE")
                }
                else -> Unit
            }
        }
    }

    fun setAutoConnect(enabled: Boolean) {
        viewModelScope.launch { store.setAutoConnect(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setHapticsEnabled(enabled) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { store.setThemeMode(mode) }
    }

    fun setAppLanguage(lang: AppLanguage) {
        viewModelScope.launch { store.setAppLanguage(lang) }
    }
}
