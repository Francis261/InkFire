package com.example.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.WeaponType
import com.example.ui.theme.LocalArenaPalette
import kotlin.math.hypot

@Composable
fun GameControlsOverlay(
    activeWeapon: WeaponType,
    ammoByWeapon: Map<WeaponType, Int>,
    dashReadyProgress: Float,
    onMoveChange: (Float, Float) -> Unit,
    onAimChange: (Float, Float, Boolean) -> Unit,
    onJump: () -> Unit,
    onDash: () -> Unit,
    onFirePressed: (Boolean) -> Unit,
    onSelectWeapon: (WeaponType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        // Left: Virtual movement joystick
        VirtualJoystick(
            size = 108.dp,
            isAimStick = false,
            contentDesc = stringResource(R.string.cd_move_stick),
            testTag = "move_joystick",
            onVectorChange = { x, y, _ -> onMoveChange(x, y) },
        )

        // Center: Low-profile weapon selector strip tucked along the bottom edge
        WeaponSelectorStrip(
            activeWeapon = activeWeapon,
            ammoByWeapon = ammoByWeapon,
            onSelectWeapon = onSelectWeapon,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )

        // Right: Jump & Dash stacked beside the Aim/Fire joystick
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DashButton(
                    readyProgress = dashReadyProgress,
                    onDash = onDash,
                )
                JumpButton(onJump = onJump)
            }

            // Right: Aim & Fire stick (also works as tap-hold auto-target trigger on Smart Aim)
            VirtualJoystick(
                size = 108.dp,
                isAimStick = true,
                contentDesc = stringResource(R.string.cd_aim_stick),
                testTag = "aim_joystick",
                onVectorChange = { x, y, active ->
                    onAimChange(x, y, active && hypot(x, y) > 0.22f)
                    onFirePressed(active)
                },
            )
        }
    }
}

@Composable
private fun WeaponSelectorStrip(
    activeWeapon: WeaponType,
    ammoByWeapon: Map<WeaponType, Int>,
    onSelectWeapon: (WeaponType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.hudScrim)
            .border(1.dp, palette.controlStroke.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeaponType.entries.forEach { weapon ->
            val ammo = ammoByWeapon[weapon] ?: 0
            val hasAmmo = weapon == WeaponType.PISTOL || ammo > 0
            val selected = weapon == activeWeapon
            val label = stringResource(weapon.labelRes)
            val cd = stringResource(R.string.cd_weapon_selector, label)

            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        when {
                            selected && weapon == WeaponType.RAILGUN -> palette.accentCyan.copy(alpha = 0.24f)
                            selected -> palette.accentPrimary.copy(alpha = 0.25f)
                            else -> androidx.compose.ui.graphics.Color.Transparent
                        }
                    )
                    .border(
                        width = if (selected) 1.5.dp else 0.dp,
                        color = when {
                            selected && weapon == WeaponType.RAILGUN -> palette.accentCyan
                            selected -> palette.accentPrimary
                            else -> androidx.compose.ui.graphics.Color.Transparent
                        },
                        shape = RoundedCornerShape(9.dp),
                    )
                    .clickable(enabled = hasAmmo) { onSelectWeapon(weapon) }
                    .semantics { contentDescription = cd }
                    .testTag("weapon_pill_${weapon.name.lowercase()}")
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            selected -> palette.textPrimary
                            hasAmmo -> palette.textSecondary
                            else -> palette.textSecondary.copy(alpha = 0.35f)
                        },
                        maxLines = 1,
                    )
                    Text(
                        text = if (weapon == WeaponType.PISTOL) stringResource(R.string.label_infinite) else ammo.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            selected && weapon == WeaponType.RAILGUN -> palette.accentCyan
                            selected -> palette.accentGold
                            hasAmmo -> palette.textSecondary.copy(alpha = 0.8f)
                            else -> palette.textSecondary.copy(alpha = 0.3f)
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun JumpButton(
    onJump: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    val jumpLabel = stringResource(R.string.action_jump)
    Surface(
        onClick = onJump,
        shape = CircleShape,
        color = palette.controlBg,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, palette.controlStroke),
        modifier = modifier
            .size(56.dp)
            .semantics { contentDescription = jumpLabel }
            .testTag("jump_button"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = jumpLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary,
            )
        }
    }
}

@Composable
private fun DashButton(
    readyProgress: Float,
    onDash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    val ready = readyProgress >= 0.99f
    val dashLabel = stringResource(R.string.action_dash)
    Surface(
        onClick = onDash,
        shape = CircleShape,
        color = if (ready) palette.accentCyan.copy(alpha = 0.2f) else palette.controlBg,
        modifier = modifier
            .size(52.dp)
            .semantics { contentDescription = dashLabel }
            .testTag("dash_button"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(52.dp)) {
                val stroke = 3.dp.toPx()
                drawArc(
                    color = palette.controlStroke.copy(alpha = 0.4f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke),
                )
                drawArc(
                    color = if (ready) palette.accentCyan else palette.accentGold,
                    startAngle = -90f,
                    sweepAngle = 360f * readyProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = if (ready) palette.accentCyan else palette.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = dashLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ready) palette.textPrimary else palette.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    size: Dp,
    isAimStick: Boolean,
    contentDesc: String,
    testTag: String,
    onVectorChange: (Float, Float, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    var thumbOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }

    val baseColor = if (isAimStick && active) palette.accentPrimary.copy(alpha = 0.25f) else palette.controlBg
    val ringColor = if (isAimStick) {
        if (active) palette.accentPrimary else palette.accentPrimary.copy(alpha = 0.7f)
    } else {
        if (active) palette.accentCyan else palette.controlStroke
    }
    val knobColor = if (isAimStick) {
        if (active) palette.accentPrimary else palette.controlThumb
    } else {
        palette.controlThumb
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
            .pointerInput(Unit) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val maxRadius = (this.size.width * 0.34f).coerceAtLeast(1f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    active = true
                    val initial = down.position - center
                    val initialDist = hypot(initial.x, initial.y)
                    val clampedInitial = if (initialDist > maxRadius) {
                        initial * (maxRadius / initialDist)
                    } else initial
                    thumbOffset = clampedInitial
                    onVectorChange(clampedInitial.x / maxRadius, clampedInitial.y / maxRadius, true)

                    drag(down.id) { change ->
                        change.consume()
                        val delta = change.position - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius) delta * (maxRadius / dist) else delta
                        thumbOffset = clamped
                        onVectorChange(clamped.x / maxRadius, clamped.y / maxRadius, true)
                    }

                    active = false
                    thumbOffset = Offset.Zero
                    onVectorChange(0f, 0f, false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            drawCircle(color = baseColor, radius = r - 2f)
            drawCircle(color = ringColor, radius = r - 2f, style = Stroke(width = 2.dp.toPx()))
            // Crosshair guides
            drawLine(ringColor.copy(alpha = 0.25f), Offset(r, 12f), Offset(r, this.size.height - 12f), strokeWidth = 1.5f)
            drawLine(ringColor.copy(alpha = 0.25f), Offset(12f, r), Offset(this.size.width - 12f, r), strokeWidth = 1.5f)
            // Thumb knob
            val knobCenter = Offset(r + thumbOffset.x, r + thumbOffset.y)
            drawCircle(color = knobColor.copy(alpha = 0.22f), radius = r * 0.42f, center = knobCenter)
            drawCircle(color = knobColor, radius = r * 0.3f, center = knobCenter)
        }
        if (isAimStick && !active) {
            Icon(
                imageVector = Icons.Filled.GpsFixed,
                contentDescription = null,
                tint = palette.heroOutline.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
