package com.ipvio.rcontrol.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipvio.rcontrol.data.ColourKeysConfig
import com.ipvio.rcontrol.data.PlaybackState
import com.ipvio.rcontrol.data.RemoteKey
import com.ipvio.rcontrol.ui.i18n.UiStrings
import com.ipvio.rcontrol.ui.theme.RControlTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RemoteScreen(
    playback: PlaybackState,
    colourKeys: ColourKeysConfig,
    hapticsEnabled: Boolean,
    strings: UiStrings,
    onKey: (RemoteKey, Boolean) -> Unit,
    onControl: (String, String) -> Unit
) {
    val colors = RControlTheme.colors
    val haptics = LocalHapticFeedback.current

    fun press(key: RemoteKey, hold: Boolean = false) {
        if (hapticsEnabled) {
            haptics.performHapticFeedback(
                if (hold) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
        onKey(key, hold)
    }

    fun ctl(cmd: String, value: String = "") {
        if (hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onControl(cmd, value)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Quick shortcut pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShortcutPill(strings.liveTv) { press(RemoteKey.LIVE) }
            ShortcutPill(strings.tvGuide) { press(RemoteKey.GUIDE) }
            ShortcutPill(strings.movies) { press(RemoteKey.MOVIES) }
            ShortcutPill(strings.series) { press(RemoteKey.SERIES) }
            ShortcutPill(strings.sports) { press(RemoteKey.SPORT) }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Pin physical remote control zone to LTR so Left/Right arrows & VOL/CH NEVER reverse in Arabic
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Real IPVIO volume uses /api/ctl?c=vol&v=1 / -1
                RockerPill(
                    label = "VOL",
                    onUp = { ctl("vol", "1") },
                    onDown = { ctl("vol", "-1") }
                )

                // Circular D-Pad (strictly physical LTR orientation)
                Box(
                    modifier = Modifier
                        .size(214.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .border(1.dp, colors.surfaceBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    DPadIconButton(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Up",
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp),
                        onClick = { press(RemoteKey.UP) }
                    )
                    DPadIconButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Down",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp),
                        onClick = { press(RemoteKey.DOWN) }
                    )
                    DPadIconButton(
                        icon = Icons.Rounded.KeyboardArrowLeft,
                        contentDescription = "Left",
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp),
                        onClick = { press(RemoteKey.LEFT) }
                    )
                    DPadIconButton(
                        icon = Icons.Rounded.KeyboardArrowRight,
                        contentDescription = "Right",
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp),
                        onClick = { press(RemoteKey.RIGHT) }
                    )

                    // Center OK button
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                            .border(1.5.dp, colors.accent.copy(alpha = 0.55f), CircleShape)
                            .combinedClickable(
                                onClick = { press(RemoteKey.OK, false) },
                                onLongClick = { press(RemoteKey.OK, true) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "OK",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }

                RockerPill(
                    label = "CH",
                    onUp = { press(RemoteKey.CH_UP) },
                    onDown = { press(RemoteKey.CH_DOWN) }
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Only verified IPVIO actions (removed dead HOME/MENU keys that caused errors)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LabeledActionButton(
                icon = Icons.Rounded.ArrowBack,
                label = strings.back,
                onClick = { press(RemoteKey.BACK) }
            )
            LabeledActionButton(
                icon = if (playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                label = strings.playPause,
                highlighted = true,
                onClick = { press(RemoteKey.PLAY_PAUSE) }
            )
            LabeledActionButton(
                icon = Icons.Rounded.Stop,
                label = strings.stop,
                danger = playback.active,
                onClick = { ctl("stop") }
            )
            LabeledActionButton(
                icon = Icons.Rounded.VolumeOff,
                label = strings.mute,
                onClick = { press(RemoteKey.MUTE) }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Color keys section
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = strings.colorKeys,
                color = colors.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ColorKeyButton(
                        color = colors.keyRed,
                        tapLabel = colourKeys.red.tapLabel.ifBlank { strings.notSet },
                        holdLabel = colourKeys.red.holdLabel,
                        holdPrefix = strings.holdPrefix,
                        onTap = { press(RemoteKey.RED, false) },
                        onHold = { press(RemoteKey.RED, true) }
                    )
                    ColorKeyButton(
                        color = colors.keyGreen,
                        tapLabel = colourKeys.green.tapLabel.ifBlank { strings.notSet },
                        holdLabel = colourKeys.green.holdLabel,
                        holdPrefix = strings.holdPrefix,
                        onTap = { press(RemoteKey.GREEN, false) },
                        onHold = { press(RemoteKey.GREEN, true) }
                    )
                    ColorKeyButton(
                        color = colors.keyYellow,
                        tapLabel = colourKeys.yellow.tapLabel.ifBlank { strings.notSet },
                        holdLabel = colourKeys.yellow.holdLabel,
                        holdPrefix = strings.holdPrefix,
                        onTap = { press(RemoteKey.YELLOW, false) },
                        onHold = { press(RemoteKey.YELLOW, true) }
                    )
                    ColorKeyButton(
                        color = colors.keyBlue,
                        tapLabel = colourKeys.blue.tapLabel.ifBlank { strings.notSet },
                        holdLabel = colourKeys.blue.holdLabel,
                        holdPrefix = strings.holdPrefix,
                        onTap = { press(RemoteKey.BLUE, false) },
                        onHold = { press(RemoteKey.BLUE, true) }
                    )
                }
            }
        }

        // Now Playing bar when TV reports active playback
        if (playback.active && playback.title.isNotBlank()) {
            Spacer(modifier = Modifier.height(20.dp))
            NowPlayingCard(
                playback = playback,
                strings = strings,
                onPlayPause = { press(RemoteKey.PLAY_PAUSE) },
                onStop = { ctl("stop") },
                onSeek = { deltaSec -> ctl("seek", deltaSec.toString()) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ShortcutPill(label: String, onClick: () -> Unit) {
    val colors = RControlTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surface)
            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun RockerPill(
    label: String,
    onUp: () -> Unit,
    onDown: () -> Unit
) {
    val colors = RControlTheme.colors
    Column(
        modifier = Modifier
            .width(56.dp)
            .height(168.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(colors.surface)
            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(28.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable(onClick = onUp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "$label +",
                tint = colors.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable(onClick = onDown),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "$label -",
                tint = colors.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun DPadIconButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = RControlTheme.colors
    Box(
        modifier = modifier
            .size(54.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.textPrimary,
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
private fun LabeledActionButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val colors = RControlTheme.colors
    val bg = when {
        highlighted -> colors.accentSoft
        danger -> colors.danger.copy(alpha = 0.14f)
        else -> colors.surface
    }
    val border = when {
        highlighted -> colors.accent.copy(alpha = 0.55f)
        danger -> colors.danger.copy(alpha = 0.45f)
        else -> colors.surfaceBorder
    }
    val tint = when {
        highlighted -> colors.accent
        danger -> colors.danger
        else -> colors.textPrimary
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, border, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColorKeyButton(
    color: Color,
    tapLabel: String,
    holdLabel: String,
    holdPrefix: String,
    onTap: () -> Unit,
    onHold: () -> Unit
) {
    val colors = RControlTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(74.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.2f))
                .border(1.5.dp, color.copy(alpha = 0.7f), CircleShape)
                .combinedClickable(onClick = onTap, onLongClick = onHold),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = tapLabel,
            color = colors.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$holdPrefix ${holdLabel.ifBlank { "-" }}",
            color = colors.textMuted,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NowPlayingCard(
    playback: PlaybackState,
    strings: UiStrings,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onSeek: (Int) -> Unit
) {
    val colors = RControlTheme.colors
    val progress = if (!playback.live && playback.durSec > 0) {
        (playback.posSec.toFloat() / playback.durSec.toFloat()).coerceIn(0f, 1f)
    } else 1f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = playback.title,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            if (playback.live) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.success.copy(alpha = 0.2f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = strings.liveBadge,
                        color = colors.success,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Text(
                    text = "${formatTime(playback.posSec)} / ${formatTime(playback.durSec)}",
                    color = colors.textMuted,
                    fontSize = 11.sp
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = if (playback.live) colors.success else colors.accent,
            trackColor = colors.surfaceElevated
        )
        Spacer(modifier = Modifier.height(10.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallControlBtn(label = "-30s") { onSeek(-30) }
                SmallControlBtn(label = "-10s") { onSeek(-10) }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = strings.playPause,
                        tint = Color(0xFF06131C),
                        modifier = Modifier.size(22.dp)
                    )
                }
                SmallControlBtn(label = "+10s") { onSeek(10) }
                SmallControlBtn(label = "+30s") { onSeek(30) }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.danger.copy(alpha = 0.16f))
                        .clickable(onClick = onStop),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = strings.stop,
                        tint = colors.danger,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallControlBtn(label: String, onClick: () -> Unit) {
    val colors = RControlTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun formatTime(sec: Long): String {
    val s = sec.coerceAtLeast(0L)
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%02d:%02d".format(m, r)
}
