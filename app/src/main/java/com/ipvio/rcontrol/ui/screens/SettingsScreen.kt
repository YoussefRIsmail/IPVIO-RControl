package com.ipvio.rcontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipvio.rcontrol.data.AppLanguage
import com.ipvio.rcontrol.data.AppThemeMode
import com.ipvio.rcontrol.data.PlaylistItem
import com.ipvio.rcontrol.data.SavedDevice
import com.ipvio.rcontrol.ui.i18n.UiStrings
import com.ipvio.rcontrol.ui.theme.RControlTheme

@Composable
fun SettingsScreen(
    connectedDevice: SavedDevice?,
    playlists: List<PlaylistItem>,
    playlistsLoading: Boolean,
    autoConnect: Boolean,
    hapticsEnabled: Boolean,
    themeMode: AppThemeMode,
    appLanguage: AppLanguage,
    strings: UiStrings,
    onRefreshPlaylists: () -> Unit,
    onSetActivePlaylist: (Int) -> Unit,
    onRenamePlaylist: (Int, String) -> Unit,
    onDeletePlaylist: (Int) -> Unit,
    onAutoConnectChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onSendM3u: (String, String) -> Unit,
    onDisconnect: () -> Unit
) {
    val colors = RControlTheme.colors
    var m3uName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var renamingItem by remember { mutableStateOf<PlaylistItem?>(null) }
    var deletingItem by remember { mutableStateOf<PlaylistItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Existing Playlists on TV Card
        if (connectedDevice != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.surfaceBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.tvPlaylistsTitle,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onRefreshPlaylists, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                when {
                    playlistsLoading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(24.dp))
                    }
                    playlists.isEmpty() -> Text(
                        text = strings.tvPlaylistsEmpty,
                        color = colors.textMuted,
                        fontSize = 13.sp
                    )
                    else -> playlists.forEach { pl ->
                        PlaylistRowCard(
                            item = pl,
                            strings = strings,
                            onActivate = { onSetActivePlaylist(pl.index) },
                            onRename = { renamingItem = pl },
                            onDelete = { deletingItem = pl }
                        )
                    }
                }
            }
        }

        // Preferences Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.surfaceBorder, RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Text(
                text = strings.preferences,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(12.dp))
            ToggleRow(
                title = strings.autoConnect,
                subtitle = strings.autoConnectDesc,
                checked = autoConnect,
                onCheckedChange = onAutoConnectChange
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = colors.surfaceBorder
            )
            ToggleRow(
                title = strings.haptics,
                subtitle = strings.hapticsDesc,
                checked = hapticsEnabled,
                onCheckedChange = onHapticsChange
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = colors.surfaceBorder
            )
            Text(
                text = strings.themeLabel,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = themeMode == AppThemeMode.DARK,
                    onClick = { onThemeChange(AppThemeMode.DARK) },
                    label = { Text(strings.themeDark) }
                )
                FilterChip(
                    selected = themeMode == AppThemeMode.LIGHT,
                    onClick = { onThemeChange(AppThemeMode.LIGHT) },
                    label = { Text(strings.themeLight) }
                )
                FilterChip(
                    selected = themeMode == AppThemeMode.SYSTEM,
                    onClick = { onThemeChange(AppThemeMode.SYSTEM) },
                    label = { Text(strings.themeSystem) }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = strings.languageLabel,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = appLanguage == AppLanguage.SYSTEM,
                    onClick = { onLanguageChange(AppLanguage.SYSTEM) },
                    label = { Text(strings.themeSystem) }
                )
                FilterChip(
                    selected = appLanguage == AppLanguage.EN,
                    onClick = { onLanguageChange(AppLanguage.EN) },
                    label = { Text("English") }
                )
                FilterChip(
                    selected = appLanguage == AppLanguage.AR,
                    onClick = { onLanguageChange(AppLanguage.AR) },
                    label = { Text("العربية") }
                )
            }
        }

        // Send New M3U Playlist Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.surfaceBorder, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.sendM3uTitle,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = strings.sendM3uDesc,
                color = colors.textMuted,
                fontSize = 12.sp
            )
            OutlinedTextField(
                value = m3uName,
                onValueChange = { m3uName = it },
                label = { Text(strings.playlistNameHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = m3uUrl,
                onValueChange = { m3uUrl = it },
                label = { Text(strings.playlistUrlHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSendM3u(m3uUrl, m3uName) },
                enabled = m3uUrl.isNotBlank() && connectedDevice != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(strings.sendToTv)
            }
        }

        // Connection Summary Card
        if (connectedDevice != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.surfaceBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = colors.success
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${strings.connectedTo} ${connectedDevice.host}:${connectedDevice.port}",
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                OutlinedButton(
                    onClick = onDisconnect,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.disconnectBtn)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    // Rename dialog
    renamingItem?.let { item ->
        var newName by remember(item) { mutableStateOf(item.name) }
        AlertDialog(
            onDismissRequest = { renamingItem = null },
            containerColor = colors.surface,
            title = { Text(strings.renamePlaylistTitle, color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenamePlaylist(item.index, newName)
                        renamingItem = null
                    },
                    enabled = newName.isNotBlank()
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renamingItem = null }) { Text(strings.cancel) }
            }
        )
    }

    // Delete confirmation dialog
    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            containerColor = colors.surface,
            title = { Text(item.name, color = colors.textPrimary) },
            text = { Text(strings.deletePlaylistConfirm, color = colors.textSecondary) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                    onClick = {
                        onDeletePlaylist(item.index)
                        deletingItem = null
                    }
                ) { Text(strings.deleteBtn) }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun PlaylistRowCard(
    item: PlaylistItem,
    strings: UiStrings,
    onActivate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = RControlTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated)
            .border(
                width = 1.dp,
                color = if (item.activeOnTv) colors.success.copy(alpha = 0.6f) else colors.surfaceBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.activeOnTv) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.success.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(strings.activeBadge, color = colors.success, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                val sub = listOfNotNull(
                    if (item.isXtream) "Xtream" else "M3U",
                    item.host.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                Text(
                    text = sub,
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.activeOnTv) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = strings.activeBadge,
                    tint = colors.success,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                TextButton(onClick = onActivate) {
                    Text(strings.setActiveBtn)
                }
            }
            IconButton(onClick = onRename, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = strings.renameBtn,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = strings.deleteBtn,
                    tint = colors.danger,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = RControlTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = colors.textMuted,
                fontSize = 12.sp
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
