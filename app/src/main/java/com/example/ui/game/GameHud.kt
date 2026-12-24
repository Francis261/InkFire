package com.example.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.HudSnapshot
import com.example.ui.theme.LocalArenaPalette

@Composable
fun GameHud(
    hud: HudSnapshot,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    val hpRatio = (hud.hp.toFloat() / hud.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val hpColor = if (hpRatio > 0.35f) palette.healthGood else palette.healthLow

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: HP & Focus gauge
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.hudScrim)
                    .border(1.dp, palette.controlStroke.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "HP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textSecondary,
                    )
                    Text(
                        text = "${hud.hp}",
                        style = MaterialTheme.typography.labelLarge,
                        color = hpColor,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.platformBody),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hpRatio)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(hpColor),
                    )
                }
                if (hud.focusRemaining > 0.01f) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.label_slowmo),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentCyan,
                        )
                        Box(
                            modifier = Modifier
                                .width(58.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.platformBody),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(hud.focusRemaining)
                                    .height(4.dp)
                                    .background(palette.accentCyan),
                            )
                        }
                    }
                }
            }

            // Center: Wave & Score & Combo badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.hudScrim)
                    .border(1.dp, palette.controlStroke.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "${stringResource(R.string.label_wave)} ${hud.wave.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentCyan,
                )
                Text(
                    text = hud.score.toString().padStart(5, '0'),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
                if (hud.combo >= 2) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "×${hud.combo.coerceAtMost(12)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accentGold,
                        )
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.platformBody),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(hud.comboProgress)
                                    .height(3.dp)
                                    .background(palette.accentGold),
                            )
                        }
                    }
                }
            }

            // Right: Sound & Pause IconButtons (48.dp default touch targets)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.hudScrim)
                        .testTag("hud_mute_button"),
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = stringResource(R.string.action_mute),
                        tint = if (soundEnabled) palette.textPrimary else palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.hudScrim)
                        .testTag("hud_pause_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = stringResource(R.string.action_pause),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // Boss health bar
        if (hud.bossHpProgress != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth(0.55f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.hudScrim)
                    .border(1.dp, palette.enemyBoss.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "JUGGERNAUT",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.enemyBoss,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.platformBody),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hud.bossHpProgress)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.enemyBoss),
                    )
                }
            }
        }

        // Wave / Boss announcement banner
        Spacer(modifier = Modifier.height(8.dp))
        AnimatedVisibility(
            visible = hud.bannerText != null,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 1.08f),
        ) {
            val bannerColor = if (hud.bannerIsBoss) palette.enemyBoss else palette.accentGold
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.hudScrim)
                    .border(1.5.dp, bannerColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text(
                    text = hud.bannerText.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    color = bannerColor,
                )
            }
        }
    }
}
