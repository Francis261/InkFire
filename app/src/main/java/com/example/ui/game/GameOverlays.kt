package com.example.ui.game

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.AimMode
import com.example.game.HudSnapshot
import com.example.ui.theme.ArenaThemeMode
import com.example.ui.theme.LocalArenaPalette

@Composable
fun TitleMenuOverlay(
    bestScore: Int,
    bestWave: Int,
    themeMode: ArenaThemeMode,
    soundEnabled: Boolean,
    aimMode: AimMode,
    onPlay: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleAim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
    ) {
        // Top-right quick theme & sound switches
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.hudScrim)
                    .border(1.dp, palette.controlStroke.copy(alpha = 0.45f), CircleShape)
                    .testTag("menu_theme_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = stringResource(R.string.cd_theme_toggle),
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onToggleSound,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.hudScrim)
                    .border(1.dp, palette.controlStroke.copy(alpha = 0.45f), CircleShape)
                    .testTag("menu_sound_button"),
            ) {
                Icon(
                    imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = stringResource(R.string.action_mute),
                    tint = if (soundEnabled) palette.textPrimary else palette.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Top-left Best Score chip
        if (bestScore > 0) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.hudScrim)
                    .border(1.dp, palette.accentGold.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = palette.accentGold,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${stringResource(R.string.label_best)} $bestScore · W$bestWave",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                )
            }
        }

        // Hero title floating in upper-middle space so the live stickman shines below
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 86.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.title_tagline),
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentCyan,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.app_name).uppercase(),
                style = MaterialTheme.typography.displayLarge,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(width = 76.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.scarf),
            )
        }

        // Bottom CTA cluster
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.scarf,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("play_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.action_play),
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onToggleTheme,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.controlStroke),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("theme_chip"),
                ) {
                    Text(
                        text = if (themeMode == ArenaThemeMode.NOIR) stringResource(R.string.label_theme_noir) else stringResource(R.string.label_theme_paper),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                    )
                }
                OutlinedButton(
                    onClick = onToggleAim,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.controlStroke),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("aim_chip"),
                ) {
                    Text(
                        text = if (aimMode == AimMode.SMART) stringResource(R.string.label_aim_smart) else stringResource(R.string.label_aim_manual),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                    )
                }
            }

            Text(
                text = stringResource(R.string.label_controls_hint),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun PauseOverlay(
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    themeMode: ArenaThemeMode,
    aimMode: AimMode,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onQuitMenu: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleAim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.controlStroke.copy(alpha = 0.6f)),
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.label_paused),
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary,
                )

                // Settings grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingToggleTile(
                        label = stringResource(R.string.label_settings_sound),
                        value = if (soundEnabled) stringResource(R.string.label_on) else stringResource(R.string.label_off),
                        active = soundEnabled,
                        onClick = onToggleSound,
                        testTag = "pause_sound_toggle",
                        modifier = Modifier.weight(1f),
                    )
                    SettingToggleTile(
                        label = stringResource(R.string.label_settings_haptics),
                        value = if (hapticsEnabled) stringResource(R.string.label_on) else stringResource(R.string.label_off),
                        active = hapticsEnabled,
                        onClick = onToggleHaptics,
                        testTag = "pause_haptics_toggle",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingToggleTile(
                        label = stringResource(R.string.label_settings_theme),
                        value = if (themeMode == ArenaThemeMode.NOIR) stringResource(R.string.label_theme_noir) else stringResource(R.string.label_theme_paper),
                        active = true,
                        onClick = onToggleTheme,
                        testTag = "pause_theme_toggle",
                        modifier = Modifier.weight(1f),
                    )
                    SettingToggleTile(
                        label = stringResource(R.string.label_settings_aim),
                        value = if (aimMode == AimMode.SMART) "SMART" else "MANUAL",
                        active = aimMode == AimMode.SMART,
                        onClick = onToggleAim,
                        testTag = "pause_aim_toggle",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.scarf, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("resume_button"),
                ) {
                    Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.titleMedium)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRestart,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.controlStroke),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_restart_button"),
                    ) {
                        Text(stringResource(R.string.action_restart), style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                    OutlinedButton(
                        onClick = onQuitMenu,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.controlStroke),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_menu_button"),
                    ) {
                        Text(stringResource(R.string.action_menu), style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    hud: HudSnapshot,
    onRetry: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.5.dp, palette.accentPrimary.copy(alpha = 0.6f)),
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.label_game_over),
                    style = MaterialTheme.typography.displayMedium,
                    color = palette.accentPrimary,
                )

                if (hud.isNewBest) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.accentGold.copy(alpha = 0.2f))
                            .border(1.dp, palette.accentGold, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.label_new_best),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accentGold,
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.label_score),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                    Text(
                        text = "${hud.score}",
                        style = MaterialTheme.typography.displayMedium,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${stringResource(R.string.label_best)} ${hud.bestScore}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentGold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatTile(stringResource(R.string.label_wave), "${hud.wave}", Modifier.weight(1f))
                    StatTile(stringResource(R.string.label_kills), "${hud.kills}", Modifier.weight(1f))
                    StatTile(stringResource(R.string.label_headshots), "${hud.headshots}", Modifier.weight(1f))
                    StatTile(stringResource(R.string.label_accuracy), "${hud.accuracyPercent}%", Modifier.weight(1f))
                }

                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.scarf, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("retry_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.titleMedium)
                }

                OutlinedButton(
                    onClick = onMenu,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.controlStroke),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gameover_menu_button"),
                ) {
                    Text(stringResource(R.string.action_menu), style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalArenaPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface)
            .border(1.dp, palette.controlStroke.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun SettingToggleTile(
    label: String,
    value: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) palette.accentCyan.copy(alpha = 0.14f) else palette.surface,
        border = BorderStroke(1.dp, if (active) palette.accentCyan.copy(alpha = 0.6f) else palette.controlStroke.copy(alpha = 0.35f)),
        modifier = modifier
            .height(54.dp)
            .testTag(testTag),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
            )
        }
    }
}
