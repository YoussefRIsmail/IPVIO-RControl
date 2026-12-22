package com.ipvio.rcontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipvio.rcontrol.data.AppLanguage
import com.ipvio.rcontrol.data.AppThemeMode
import com.ipvio.rcontrol.data.SavedDevice
import com.ipvio.rcontrol.ui.i18n.UiStrings
import com.ipvio.rcontrol.ui.theme.RControlTheme

@Composable
fun SettingsScreen(
    connectedDevice: SavedDevice?,
    autoConnect: Boolean,
    hapticsEnabled: Boolean,
    themeMode: AppThemeMode,
    appLanguage: AppLanguage,
    strings: UiStrings,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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

        // Send M3U Playlist Card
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
