package com.example.ui.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.game.CrateType
import com.example.game.EnemyState
import com.example.game.EnemyType
import com.example.game.GameEngine
import com.example.game.Platform
import com.example.game.WeaponType
import com.example.ui.theme.ArenaPalette
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class ViewportTransform(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
) {
    fun screenToWorld(screenX: Float, screenY: Float): Pair<Float, Float> =
        ((screenX - offsetX) / scale) to ((screenY - offsetY) / scale)
}

fun computeViewportTransform(
    engine: GameEngine,
    canvasWidth: Float,
    canvasHeight: Float,
): ViewportTransform {
    // Fit the full vertical arena cleanly on landscape phones and wide tablets so
    // upper sniper balconies and the top bridge stay visible even on 20:9 displays.
    val heightScale = canvasHeight / (engine.worldHeight + 40f)
    val isPortrait = canvasHeight > canvasWidth * 1.15f
    val effectiveScale = if (isPortrait) {
        (canvasWidth / 760f).coerceAtMost(heightScale)
    } else {
        heightScale.coerceAtLeast(0.35f)
    }

    val visibleWorldW = canvasWidth / effectiveScale
    val camMinX = visibleWorldW * 0.5f
    val camMaxX = engine.worldWidth - visibleWorldW * 0.5f
    val clampedCamX = if (camMinX >= camMaxX) {
        engine.worldWidth * 0.5f
    } else {
        engine.cameraX.coerceIn(camMinX, camMaxX)
    }

    val offsetX = canvasWidth * 0.5f - (clampedCamX * effectiveScale) + engine.shakeOffsetX * effectiveScale
    // Anchor floor slightly above the bottom controls zone on landscape and portrait screens
    val groundAnchorRatio = if (isPortrait) 0.72f else 0.87f
    val offsetY = canvasHeight * groundAnchorRatio - (engine.groundY * effectiveScale) + engine.shakeOffsetY * effectiveScale

    return ViewportTransform(effectiveScale, offsetX, offsetY)
}

private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
}

fun DrawScope.drawArenaScene(
    engine: GameEngine,
    palette: ArenaPalette,
    transform: ViewportTransform,
) {
    // Subtle blueprint grid overlay in screen space
    drawBlueprintGrid(palette)

    withTransform({
        translate(left = transform.offsetX, top = transform.offsetY)
        scale(scaleX = transform.scale, scaleY = transform.scale, pivot = Offset.Zero)
    }) {
        // Ambient dust embers
        for (e in engine.embers) {
            drawCircle(
                color = if (palette.isDark) palette.accentCyan.copy(alpha = 0.22f) else palette.textSecondary.copy(alpha = 0.22f),
                radius = 2.2f,
                center = Offset(e.x, e.y),
            )
        }

        // Extended outer rooftop slab so ultra-wide landscape displays have no empty side gaps
        drawRect(
            color = palette.platformBody,
            topLeft = Offset(-900f, engine.groundY),
            size = Size(engine.worldWidth + 1800f, 360f),
        )
        drawRect(
            color = palette.platformTop,
            topLeft = Offset(-900f, engine.groundY),
            size = Size(engine.worldWidth + 1800f, 6f),
        )

        // Subtle arena boundary pillars
        drawRect(
            color = palette.platformEdge.copy(alpha = 0.4f),
            topLeft = Offset(0f, -200f),
            size = Size(10f, engine.groundY + 200f),
        )
        drawRect(
            color = palette.platformEdge.copy(alpha = 0.4f),
            topLeft = Offset(engine.worldWidth - 10f, -200f),
            size = Size(10f, engine.groundY + 200f),
        )

        // Platforms & jump pads
        for (p in engine.platforms) {
            drawPlatform(p, palette)
        }

        // Ejected shell casings
        for (s in engine.shells) {
            val c = resolveColorKind(s.colorKind, palette)
            withTransform({
                rotate(degrees = Math.toDegrees(s.angle.toDouble()).toFloat(), pivot = Offset(s.x, s.y))
            }) {
                drawRect(
                    color = c.copy(alpha = (s.life / 1.4f).coerceIn(0f, 1f)),
                    topLeft = Offset(s.x - 4f, s.y - 1.8f),
                    size = Size(8f, 3.6f),
                )
            }
        }

        // Supply crates with parachutes
        for (c in engine.crates) {
            drawSupplyCrate(c, palette)
        }

        // Dash afterimage silhouettes
        for (img in engine.afterimages) {
            val alpha = (img.life / img.maxLife) * 0.42f
            drawStickFigure(
                x = img.x,
                y = img.y,
                facing = img.facing,
                aimAngle = img.aimAngle,
                runCycle = img.runCycle,
                onGround = img.onGround,
                scale = 1f,
                bodyColor = palette.accentCyan.copy(alpha = alpha),
                accentColor = palette.scarf.copy(alpha = alpha),
                strokeWidth = 5f,
                weapon = null,
                recoil = 0f,
                isPlayer = true,
                isHeavy = false,
                isBoss = false,
                muzzleFlash = false,
            )
        }

        // Enemy telegraph beams (drawn behind entities for readability)
        for (e in engine.enemies) {
            if (e.telegraphTimer > 0f) {
                val shoulderY = e.y - 44f * e.type.scale
                val ex = e.x + cos(e.telegraphAngle) * 1100f
                val ey = shoulderY + sin(e.telegraphAngle) * 1100f
                val telegraphColor = enemyColor(e.type, palette)
                val blink = if (e.type == EnemyType.SNIPER && (e.telegraphTimer * 18f).toInt() % 2 == 0) 0.92f else 0.48f
                drawLine(
                    color = telegraphColor.copy(alpha = blink),
                    start = Offset(e.x, shoulderY),
                    end = Offset(ex, ey),
                    strokeWidth = if (e.type == EnemyType.SNIPER) 3f else 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f),
                )
            }
        }

        // Enemies
        for (e in engine.enemies) {
            val isTargeted = engine.player.targetEnemyId == e.id
            drawEnemy(e, palette, isTargeted)
        }

        // Hero flowing scarf behind body
        drawScarf(engine, palette)

        // Hero smart aim laser sight
        if (engine.phase == com.example.game.GamePhase.PLAYING) {
            val shoulderY = engine.player.y - 46f
            val aimEndX = engine.player.x + cos(engine.player.aimAngle) * 520f
            val aimEndY = shoulderY + sin(engine.player.aimAngle) * 520f
            val laserColor = if (engine.player.activeWeapon == WeaponType.RAILGUN) palette.accentCyan else palette.accentGold
            drawLine(
                color = laserColor.copy(alpha = 0.28f),
                start = Offset(engine.player.x, shoulderY),
                end = Offset(aimEndX, aimEndY),
                strokeWidth = 2.2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f),
            )
        }

        // Hero stickman (blink slightly during post-hit invulnerability)
        val blinkHidden = engine.player.invulnTimer > 0.1f && engine.player.dashTimer <= 0f && ((engine.player.invulnTimer * 20f).toInt() % 2 == 0)
        if (!blinkHidden && engine.player.hp > 0f) {
            val heroStroke = if (palette.isDark) 6.4f else 6.8f
            drawStickFigure(
                x = engine.player.x,
                y = engine.player.y,
                facing = engine.player.facing,
                aimAngle = engine.player.aimAngle,
                runCycle = engine.player.runCycle,
                onGround = engine.player.onGround,
                scale = 1f,
                bodyColor = palette.heroInk,
                accentColor = palette.scarf,
                strokeWidth = heroStroke,
                weapon = engine.player.activeWeapon,
                recoil = engine.player.recoilOffset,
                isPlayer = true,
                isHeavy = false,
                isBoss = false,
                muzzleFlash = engine.player.muzzleFlashTimer > 0f,
                flashColor = if (engine.player.activeWeapon == WeaponType.RAILGUN || engine.player.activeWeapon == WeaponType.SHOTGUN) {
                    palette.accentCyan
                } else {
                    palette.accentGold
                },
            )
        }

        // Railgun piercing beams
        for (beam in engine.railBeams) {
            val alpha = (beam.life / beam.maxLife).coerceIn(0f, 1f)
            drawLine(
                color = palette.accentCyan.copy(alpha = alpha * 0.45f),
                start = Offset(beam.x1, beam.y1),
                end = Offset(beam.x2, beam.y2),
                strokeWidth = 24f * alpha,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(beam.x1, beam.y1),
                end = Offset(beam.x2, beam.y2),
                strokeWidth = 6f * alpha,
                cap = StrokeCap.Round,
            )
        }

        // Projectiles with crisp motion tracers
        for (pr in engine.projectiles) {
            val c = resolveColorKind(pr.colorKind, palette)
            val tailLen = if (pr.fromPlayer) 0.036f else 0.042f
            drawLine(
                color = c.copy(alpha = 0.7f),
                start = Offset(pr.x - pr.vx * tailLen, pr.y - pr.vy * tailLen),
                end = Offset(pr.x, pr.y),
                strokeWidth = pr.radius * 1.45f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = if (pr.fromPlayer) Color.White else c,
                radius = pr.radius * 0.85f,
                center = Offset(pr.x, pr.y),
            )
        }

        // Ink spark particles & geometric shatters
        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val c = resolveColorKind(p.colorKind, palette).copy(alpha = alpha)
            if (p.isLine) {
                val dx = cos(p.angle) * p.size * 2.2f
                val dy = sin(p.angle) * p.size * 2.2f
                drawLine(
                    color = c,
                    start = Offset(p.x - dx, p.y - dy),
                    end = Offset(p.x + dx, p.y + dy),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            } else {
                drawCircle(color = c, radius = p.size * alpha.coerceAtLeast(0.35f), center = Offset(p.x, p.y))
            }
        }

        // Floating CRIT / score / pickup callouts
        for (ft in engine.floatingTexts) {
            val alpha = ((ft.life / ft.maxLife) * 255f).toInt().coerceIn(0, 255)
            val c = when (ft.colorKind) {
                0 -> palette.accentGold
                2 -> palette.healthGood
                3 -> palette.accentCyan
                else -> palette.textPrimary
            }
            textPaint.textSize = if (ft.isLarge) 26f else 19f
            textPaint.color = c.copy(alpha = alpha / 255f).toArgb()
            drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, textPaint)
        }
    }

    // Focus slow-mo cool tint
    if (engine.focusTimer > 0f && engine.phase == com.example.game.GamePhase.PLAYING) {
        drawRect(
            color = palette.accentCyan.copy(alpha = 0.08f),
            size = size,
        )
    }

    // White impact flash (railgun / boss defeat)
    if (engine.screenFlashAlpha > 0f) {
        drawRect(
            color = Color.White.copy(alpha = engine.screenFlashAlpha),
            size = size,
        )
    }

    // Crimson edge damage vignette
    if (engine.damageVignetteAlpha > 0f) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, palette.accentPrimary.copy(alpha = engine.damageVignetteAlpha * 0.72f)),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = maxOf(size.width, size.height) * 0.65f,
            ),
            size = size,
        )
    }
}

private fun DrawScope.drawBlueprintGrid(palette: ArenaPalette) {
    val step = 52f
    var x = 0f
    while (x < size.width) {
        drawLine(palette.grid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y < size.height) {
        drawLine(palette.grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

private fun DrawScope.drawPlatform(p: Platform, palette: ArenaPalette) {
    if (p.isJumpPad) {
        drawRoundRect(
            color = palette.accentCyan,
            topLeft = Offset(p.left, p.top),
            size = Size(p.width, p.height),
            cornerRadius = CornerRadius(4f, 4f),
        )
        // Upward chevron glow
        val cx = p.left + p.width * 0.5f
        val path = Path().apply {
            moveTo(cx - 12f, p.top - 6f)
            lineTo(cx, p.top - 16f)
            lineTo(cx + 12f, p.top - 6f)
        }
        drawPath(path, palette.accentCyan.copy(alpha = 0.75f), style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        return
    }

    drawRoundRect(
        color = palette.platformBody,
        topLeft = Offset(p.left, p.top),
        size = Size(p.width, p.height),
        cornerRadius = CornerRadius(3f, 3f),
    )
    // Crisp top walking rail
    drawRect(
        color = palette.platformTop,
        topLeft = Offset(p.left, p.top),
        size = Size(p.width, 6f),
    )
    drawLine(
        color = palette.platformEdge,
        start = Offset(p.left, p.top),
        end = Offset(p.right, p.top),
        strokeWidth = 2.5f,
    )
    // Blueprint truss cross-ticks for ground/catwalks
    if (p.oneWay) {
        val tickCount = (p.width / 44f).toInt()
        for (i in 1 until tickCount) {
            val tx = p.left + i * 44f
            drawLine(
                color = palette.platformEdge.copy(alpha = 0.35f),
                start = Offset(tx, p.top + 4f),
                end = Offset(tx - 10f, p.bottom),
                strokeWidth = 1.6f,
            )
        }
    }
}

private fun DrawScope.drawSupplyCrate(c: com.example.game.SupplyCrate, palette: ArenaPalette) {
    val bob = if (c.onGround) sin(c.bobPhase) * 2.5f else 0f
    val cy = c.y - 16f + bob
    val accent = when (c.type) {
        CrateType.MEDKIT -> palette.healthGood
        CrateType.AMMO -> palette.accentGold
        CrateType.FOCUS -> palette.accentCyan
    }

    // Parachute canopy while falling
    if (!c.onGround) {
        drawArc(
            color = accent.copy(alpha = 0.85f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(c.x - 24f, cy - 52f),
            size = Size(48f, 30f),
        )
        drawLine(palette.textSecondary, Offset(c.x - 20f, cy - 37f), Offset(c.x - 12f, cy - 15f), strokeWidth = 1.8f)
        drawLine(palette.textSecondary, Offset(c.x + 20f, cy - 37f), Offset(c.x + 12f, cy - 15f), strokeWidth = 1.8f)
    }

    // Soft halo ring
    drawCircle(
        color = accent.copy(alpha = 0.16f + sin(c.bobPhase) * 0.06f),
        radius = 28f,
        center = Offset(c.x, cy),
    )

    drawRoundRect(
        color = palette.crateFill,
        topLeft = Offset(c.x - 16f, cy - 16f),
        size = Size(32f, 32f),
        cornerRadius = CornerRadius(5f, 5f),
    )
    drawRoundRect(
        color = accent,
        topLeft = Offset(c.x - 16f, cy - 16f),
        size = Size(32f, 32f),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(width = 3f),
    )

    when (c.type) {
        CrateType.MEDKIT -> {
            drawLine(accent, Offset(c.x - 7f, cy), Offset(c.x + 7f, cy), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(accent, Offset(c.x, cy - 7f), Offset(c.x, cy + 7f), strokeWidth = 4f, cap = StrokeCap.Round)
        }
        CrateType.AMMO -> {
            drawLine(accent, Offset(c.x - 6f, cy + 5f), Offset(c.x - 6f, cy - 5f), strokeWidth = 3.2f, cap = StrokeCap.Round)
            drawLine(accent, Offset(c.x, cy + 5f), Offset(c.x, cy - 5f), strokeWidth = 3.2f, cap = StrokeCap.Round)
            drawLine(accent, Offset(c.x + 6f, cy + 5f), Offset(c.x + 6f, cy - 5f), strokeWidth = 3.2f, cap = StrokeCap.Round)
        }
        CrateType.FOCUS -> {
            drawCircle(accent, radius = 6.5f, center = Offset(c.x, cy), style = Stroke(width = 3f))
            drawCircle(accent, radius = 2.4f, center = Offset(c.x, cy))
        }
    }
}

private fun DrawScope.drawScarf(engine: GameEngine, palette: ArenaPalette) {
    val pts = engine.player.scarf
    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            lineTo(pts[i].x, pts[i].y)
        }
    }
    drawPath(
        path = path,
        color = palette.scarf,
        style = Stroke(width = 7.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawEnemy(e: EnemyState, palette: ArenaPalette, isTargeted: Boolean) {
    val baseColor = if (e.hitFlashTimer > 0f) Color.White else enemyColor(e.type, palette)

    // Smart-aim target reticle ring
    if (isTargeted) {
        val ty = e.y - 34f * e.type.scale
        drawCircle(
            color = palette.accentGold.copy(alpha = 0.72f),
            radius = 28f * e.type.scale,
            center = Offset(e.x, ty),
            style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)),
        )
    }

    if (e.type.isFlying) {
        drawDrone(e, baseColor, palette)
    } else {
        drawStickFigure(
            x = e.x,
            y = e.y,
            facing = e.facing,
            aimAngle = e.aimAngle,
            runCycle = e.runCycle,
            onGround = e.onGround,
            scale = e.type.scale,
            bodyColor = baseColor,
            accentColor = if (e.type == EnemyType.BOSS) palette.accentGold else Color.White,
            strokeWidth = 6f * e.type.scale,
            weapon = when (e.type) {
                EnemyType.RUNNER -> null
                EnemyType.SNIPER -> WeaponType.RAILGUN
                EnemyType.HEAVY, EnemyType.BOSS -> WeaponType.SHOTGUN
                else -> WeaponType.PISTOL
            },
            recoil = if (e.muzzleFlashTimer > 0f) 6f else 0f,
            isPlayer = false,
            isHeavy = e.type == EnemyType.HEAVY,
            isBoss = e.type == EnemyType.BOSS,
            muzzleFlash = e.muzzleFlashTimer > 0f,
            flashColor = baseColor,
        )
    }

    // Mini overhead HP bar for damaged non-boss enemies
    if (e.type != EnemyType.BOSS && e.hp < e.maxHp) {
        val bw = 38f * e.type.scale
        val bx = e.x - bw * 0.5f
        val by = e.y - 78f * e.type.scale
        drawRoundRect(palette.platformBody.copy(alpha = 0.85f), Offset(bx, by), Size(bw, 5f), CornerRadius(2f, 2f))
        drawRoundRect(baseColor, Offset(bx, by), Size(bw * (e.hp / e.maxHp).coerceIn(0f, 1f), 5f), CornerRadius(2f, 2f))
    }
}

private fun DrawScope.drawDrone(e: EnemyState, color: Color, palette: ArenaPalette) {
    val hoverY = e.y - 24f
    // Swept geometric wings
    drawLine(color, Offset(e.x - 28f, hoverY - 10f), Offset(e.x + 28f, hoverY - 10f), strokeWidth = 5f, cap = StrokeCap.Round)
    drawLine(color, Offset(e.x - 18f, hoverY + 8f), Offset(e.x + 18f, hoverY + 8f), strokeWidth = 3.5f, cap = StrokeCap.Round)
    // Thruster glow
    drawCircle(color.copy(alpha = 0.25f), radius = 20f, center = Offset(e.x, hoverY))
    drawCircle(palette.platformBody, radius = 12f, center = Offset(e.x, hoverY))
    drawCircle(color, radius = 12f, center = Offset(e.x, hoverY), style = Stroke(width = 4f))
    // Glowing eye tracking player
    val ex = e.x + cos(e.aimAngle) * 5f
    val ey = hoverY + sin(e.aimAngle) * 5f
    drawCircle(Color.White, radius = 3.6f, center = Offset(ex, ey))
}

private fun DrawScope.drawStickFigure(
    x: Float,
    y: Float,
    facing: Float,
    aimAngle: Float,
    runCycle: Float,
    onGround: Boolean,
    scale: Float,
    bodyColor: Color,
    accentColor: Color,
    strokeWidth: Float,
    weapon: WeaponType?,
    recoil: Float,
    isPlayer: Boolean,
    isHeavy: Boolean,
    isBoss: Boolean,
    muzzleFlash: Boolean,
    flashColor: Color = Color.Yellow,
) {
    val hipY = y - 28f * scale
    val shoulderY = y - 47f * scale
    val headY = y - 59f * scale
    val headR = 9.5f * scale

    // Slight forward lean while moving
    val torsoLean = facing * (if (onGround && abs(sin(runCycle)) > 0.1f) 3.5f else 1.5f) * scale
    val shoulderX = x + torsoLean
    val headX = shoulderX + facing * 1.2f * scale

    // Articulated two-segment legs
    val strideA = if (onGround) sin(runCycle) else 0.72f
    val strideB = if (onGround) -sin(runCycle) else -0.58f
    drawLeg(x, hipY, strideA, onGround, scale, bodyColor, strokeWidth * 0.9f)
    drawLeg(x, hipY, strideB, onGround, scale, bodyColor, strokeWidth * 0.9f)

    // Torso spine
    drawLine(
        color = bodyColor,
        start = Offset(x, hipY),
        end = Offset(shoulderX, shoulderY),
        strokeWidth = if (isBoss || isHeavy) strokeWidth * 1.35f else strokeWidth,
        cap = StrokeCap.Round,
    )

    // Heavy/Boss shoulder armor crest
    if (isHeavy || isBoss) {
        drawLine(
            color = accentColor,
            start = Offset(shoulderX - 11f * scale, shoulderY),
            end = Offset(shoulderX + 11f * scale, shoulderY),
            strokeWidth = 6f * scale,
            cap = StrokeCap.Round,
        )
    }

    // Crisp head circle
    drawCircle(
        color = bodyColor,
        radius = headR,
        center = Offset(headX, headY),
        style = Stroke(width = if (isBoss) 5.5f * scale else 4.2f * scale),
    )

    // Visor / headband detail for personality & readability
    if (isPlayer) {
        drawLine(
            color = accentColor,
            start = Offset(headX - headR * 0.9f, headY - 2f),
            end = Offset(headX + headR * 0.9f, headY - 2f),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round,
        )
    } else if (isBoss) {
        // Boss glowing tactical visor + crest horns
        drawLine(accentColor, Offset(headX - 8f * scale, headY), Offset(headX + 8f * scale, headY), strokeWidth = 4f * scale, cap = StrokeCap.Round)
        drawLine(bodyColor, Offset(headX - 8f * scale, headY - headR), Offset(headX - 13f * scale, headY - headR - 10f * scale), strokeWidth = 4f * scale, cap = StrokeCap.Round)
        drawLine(bodyColor, Offset(headX + 8f * scale, headY - headR), Offset(headX + 13f * scale, headY - headR - 10f * scale), strokeWidth = 4f * scale, cap = StrokeCap.Round)
    }

    // Aiming arm + weapon silhouette
    val cosA = cos(aimAngle)
    val sinA = sin(aimAngle)
    val recoilBack = recoil * scale
    val handDist = (if (weapon != null) 20f else 18f) * scale - recoilBack
    val handX = shoulderX + cosA * handDist
    val handY = shoulderY + sinA * handDist

    drawLine(
        color = bodyColor,
        start = Offset(shoulderX, shoulderY + 2f * scale),
        end = Offset(handX, handY),
        strokeWidth = strokeWidth * 0.8f,
        cap = StrokeCap.Round,
    )

    // Support arm (opposite side of weapon or swung back for melee runner)
    if (weapon != null) {
        drawLine(
            color = bodyColor.copy(alpha = 0.82f),
            start = Offset(shoulderX - facing * 2f, shoulderY + 3f * scale),
            end = Offset(handX + cosA * 5f * scale, handY + 2f * scale),
            strokeWidth = strokeWidth * 0.72f,
            cap = StrokeCap.Round,
        )
        drawWeapon(
            shoulderX = shoulderX,
            shoulderY = shoulderY,
            aimAngle = aimAngle,
            scale = scale,
            recoil = recoilBack,
            weapon = weapon,
            bodyColor = bodyColor,
            accentColor = accentColor,
            muzzleFlash = muzzleFlash,
            flashColor = flashColor,
        )
    } else {
        drawLine(
            color = bodyColor,
            start = Offset(shoulderX, shoulderY + 2f * scale),
            end = Offset(shoulderX - facing * 16f * scale, shoulderY + 14f * scale),
            strokeWidth = strokeWidth * 0.78f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawLeg(
    hipX: Float,
    hipY: Float,
    stride: Float,
    onGround: Boolean,
    scale: Float,
    color: Color,
    strokeWidth: Float,
) {
    val thighLen = 15f * scale
    val shinLen = 15f * scale
    val hipAngle = if (onGround) stride * 0.65f else stride * 0.85f
    val kneeX = hipX + sin(hipAngle) * thighLen
    val kneeY = hipY + cos(hipAngle) * thighLen
    val bend = if (onGround) -abs(stride) * 0.55f else -0.5f
    val footX = kneeX + sin(hipAngle + bend) * shinLen
    val footY = kneeY + cos(hipAngle + bend) * shinLen

    drawLine(color, Offset(hipX, hipY), Offset(kneeX, kneeY), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    drawLine(color, Offset(kneeX, kneeY), Offset(footX, footY), strokeWidth = strokeWidth, cap = StrokeCap.Round)
}

private fun DrawScope.drawWeapon(
    shoulderX: Float,
    shoulderY: Float,
    aimAngle: Float,
    scale: Float,
    recoil: Float,
    weapon: WeaponType,
    bodyColor: Color,
    accentColor: Color,
    muzzleFlash: Boolean,
    flashColor: Color,
) {
    val cosA = cos(aimAngle)
    val sinA = sin(aimAngle)
    val startDist = 14f * scale - recoil
    val endDist = weapon.barrelLength * scale - recoil
    val sx = shoulderX + cosA * startDist
    val sy = shoulderY + sinA * startDist
    val ex = shoulderX + cosA * endDist
    val ey = shoulderY + sinA * endDist

    val gunWidth = when (weapon) {
        WeaponType.PISTOL -> 5.2f
        WeaponType.SMG -> 6.4f
        WeaponType.SHOTGUN -> 7.8f
        WeaponType.RAILGUN -> 8.2f
    } * scale

    drawLine(bodyColor, Offset(sx, sy), Offset(ex, ey), strokeWidth = gunWidth, cap = StrokeCap.Square)

    // Signature rail/barrel accent line
    if (weapon == WeaponType.RAILGUN) {
        drawLine(Color(0xFF22D3EE), Offset(sx + cosA * 4f, sy + sinA * 4f), Offset(ex, ey), strokeWidth = 3f * scale, cap = StrokeCap.Round)
    } else if (weapon == WeaponType.SHOTGUN || weapon == WeaponType.SMG) {
        drawLine(accentColor, Offset(sx + cosA * 4f, sy + sinA * 4f), Offset(sx + cosA * 14f * scale, sy + sinA * 14f * scale), strokeWidth = 2.8f * scale)
    }

    if (muzzleFlash) {
        val fx = ex + cosA * 6f
        val fy = ey + sinA * 6f
        drawCircle(flashColor.copy(alpha = 0.5f), radius = 15f * scale, center = Offset(fx, fy))
        drawCircle(Color.White, radius = 7.5f * scale, center = Offset(fx, fy))
        // Crisp 3-ray comic muzzle burst
        for (i in -1..1) {
            val rayA = aimAngle + i * 0.45f
            drawLine(
                color = flashColor,
                start = Offset(fx, fy),
                end = Offset(fx + cos(rayA) * 22f * scale, fy + sin(rayA) * 22f * scale),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun enemyColor(type: EnemyType, palette: ArenaPalette): Color = when (type) {
    EnemyType.RUNNER -> palette.enemyRunner
    EnemyType.TROOPER -> palette.enemyTrooper
    EnemyType.HEAVY -> palette.enemyHeavy
    EnemyType.SNIPER -> palette.enemySniper
    EnemyType.DRONE -> palette.enemyDrone
    EnemyType.BOSS -> palette.enemyBoss
}

private fun resolveColorKind(kind: Int, palette: ArenaPalette): Color = when (kind) {
    0 -> palette.accentGold
    1 -> palette.accentCyan
    2 -> palette.enemyRunner
    3 -> palette.enemyTrooper
    4 -> palette.enemyHeavy
    5 -> palette.enemySniper
    6 -> palette.enemyDrone
    else -> palette.textPrimary
}
