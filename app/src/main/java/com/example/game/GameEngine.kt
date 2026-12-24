package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(
    private val random: Random = Random.Default,
    private val onEvent: (GameEvent) -> Unit = {},
) {
    // Logical arena dimensions
    val worldWidth = 1280f
    val worldHeight = 760f
    val groundY = 670f
    val playerHalfWidth = 14f
    val playerHeight = 68f

    val platforms: List<Platform> = listOf(
        // Main floor
        Platform(left = 0f, top = groundY, width = worldWidth, height = worldHeight - groundY, oneWay = false),
        // Left & right lower decks
        Platform(left = 80f, top = 515f, width = 260f, height = 18f, oneWay = true),
        Platform(left = 940f, top = 515f, width = 260f, height = 18f, oneWay = true),
        // Center tactical catwalk
        Platform(left = 460f, top = 435f, width = 360f, height = 18f, oneWay = true),
        // Upper sniper balconies
        Platform(left = 150f, top = 285f, width = 230f, height = 18f, oneWay = true),
        Platform(left = 900f, top = 285f, width = 230f, height = 18f, oneWay = true),
        // Top center bridge
        Platform(left = 515f, top = 205f, width = 250f, height = 16f, oneWay = true),
        // Jump pads on left/right ground
        Platform(left = 372f, top = groundY - 12f, width = 64f, height = 12f, oneWay = false, isJumpPad = true),
        Platform(left = 844f, top = groundY - 12f, width = 64f, height = 12f, oneWay = false, isJumpPad = true),
    )

    var phase: GamePhase = GamePhase.MENU
        private set
    var aimMode: AimMode = AimMode.SMART

    val player = PlayerState()
    val enemies = mutableListOf<EnemyState>()
    val projectiles = mutableListOf<Projectile>()
    val railBeams = mutableListOf<RailBeam>()
    val particles = mutableListOf<Particle>()
    val shells = mutableListOf<ShellCasing>()
    val floatingTexts = mutableListOf<FloatingText>()
    val crates = mutableListOf<SupplyCrate>()
    val afterimages = mutableListOf<Afterimage>()

    // Ambient dust embers for live atmosphere
    val embers: Array<Vec2> = Array(26) {
        Vec2(random.nextFloat() * worldWidth, random.nextFloat() * groundY)
    }

    var score: Int = 0
        private set
    var bestScore: Int = 0
    var bestWave: Int = 1
    var isNewBest: Boolean = false
        private set
    var wave: Int = 1
        private set
    var kills: Int = 0
        private set
    var headshots: Int = 0
        private set
    var shotsFired: Int = 0
        private set
    var shotsHit: Int = 0
        private set

    var combo: Int = 0
        private set
    var comboTimer: Float = 0f
        private set
    private val comboDuration = 3.2f

    var focusTimer: Float = 0f
        private set
    private val focusMaxDuration = 4.2f

    var cameraX: Float = worldWidth * 0.5f
        private set
    var shakeTimer: Float = 0f
        private set
    var shakeIntensity: Float = 0f
        private set
    var shakeOffsetX: Float = 0f
        private set
    var shakeOffsetY: Float = 0f
        private set
    var hitStopTimer: Float = 0f
        private set
    var screenFlashAlpha: Float = 0f
        private set
    var damageVignetteAlpha: Float = 0f
        private set

    var bannerText: String? = null
        private set
    var bannerIsBoss: Boolean = false
        private set
    private var bannerTimer: Float = 0f

    private var nextEntityId = 1
    private var pendingSpawns = mutableListOf<EnemyType>()
    private var spawnTimer = 0f
    private var waveTransitionTimer = 0f
    private var crateTimer = 11f
    private var menuAnimTime = 0f
    private var hurtResetDone = false
    private var manualTapAimTimer = 0f
    private var manualTapAngle = 0f
    private var worldTapFireQueued = false

    private var input = PlayerInput()

    init {
        resetPlayerToCenter()
    }

    fun updateInput(newInput: PlayerInput) {
        input = newInput
    }

    fun requestJump() {
        if (phase != GamePhase.PLAYING) return
        player.jumpBufferTimer = 0.14f
    }

    fun requestDropThrough() {
        if (phase != GamePhase.PLAYING) return
        player.dropThroughTimer = 0.24f
    }

    fun requestDash() {
        if (phase != GamePhase.PLAYING) return
        if (player.dashCooldown > 0f || player.dashTimer > 0f) return
        val dir = when {
            abs(input.moveX) > 0.15f -> if (input.moveX > 0f) 1f else -1f
            else -> player.facing
        }
        player.dashDirX = dir
        player.facing = dir
        player.dashTimer = 0.16f
        player.dashCooldown = 1.05f
        player.invulnTimer = max(player.invulnTimer, 0.24f)
        player.vy = min(player.vy, 0f) * 0.25f
        addShake(4.5f, 0.12f)
        emitBurst(player.x, player.y - 30f, 10, colorKind = 1, speedMin = 120f, speedMax = 340f)
        onEvent(GameEvent.DASH)
    }

    fun selectWeapon(weapon: WeaponType) {
        if (weapon == WeaponType.PISTOL || (player.ammo[weapon] ?: 0) > 0) {
            player.activeWeapon = weapon
        }
    }

    fun aimAndShootAtWorldPoint(worldX: Float, worldY: Float) {
        if (phase != GamePhase.PLAYING) return
        val shoulderY = player.y - 46f
        manualTapAngle = atan2(worldY - shoulderY, worldX - player.x)
        manualTapAimTimer = 0.45f
        player.aimAngle = manualTapAngle
        player.facing = if (cos(manualTapAngle) >= 0f) 1f else -1f
        worldTapFireQueued = true
    }

    fun startNewGame() {
        enemies.clear()
        projectiles.clear()
        railBeams.clear()
        particles.clear()
        shells.clear()
        floatingTexts.clear()
        crates.clear()
        afterimages.clear()
        pendingSpawns.clear()

        score = 0
        isNewBest = false
        wave = 1
        kills = 0
        headshots = 0
        shotsFired = 0
        shotsHit = 0
        combo = 0
        comboTimer = 0f
        focusTimer = 0f
        shakeTimer = 0f
        hitStopTimer = 0f
        screenFlashAlpha = 0f
        damageVignetteAlpha = 0f
        crateTimer = 10f
        waveTransitionTimer = 0f
        manualTapAimTimer = 0f
        worldTapFireQueued = false
        hurtResetDone = false

        resetPlayerToCenter()
        phase = GamePhase.PLAYING
        queueWave(wave)
    }

    fun setPaused(paused: Boolean) {
        if (phase == GamePhase.PLAYING && paused) {
            phase = GamePhase.PAUSED
        } else if (phase == GamePhase.PAUSED && !paused) {
            phase = GamePhase.PLAYING
        }
    }

    fun returnToMenu() {
        phase = GamePhase.MENU
        enemies.clear()
        projectiles.clear()
        railBeams.clear()
        crates.clear()
        pendingSpawns.clear()
        bannerText = null
        focusTimer = 0f
        damageVignetteAlpha = 0f
        screenFlashAlpha = 0f
        resetPlayerToCenter()
    }

    private fun resetPlayerToCenter() {
        player.x = worldWidth * 0.5f
        player.y = 435f // starts standing on center catwalk!
        player.vx = 0f
        player.vy = 0f
        player.onGround = true
        player.facing = 1f
        player.aimAngle = 0f
        player.hp = player.maxHp
        player.coyoteTimer = 0f
        player.jumpBufferTimer = 0f
        player.dropThroughTimer = 0f
        player.fireCooldown = 0f
        player.recoilOffset = 0f
        player.muzzleFlashTimer = 0f
        player.invulnTimer = 0.6f
        player.dashTimer = 0f
        player.dashCooldown = 0f
        player.runCycle = 0f
        player.activeWeapon = WeaponType.PISTOL
        player.ammo[WeaponType.PISTOL] = -1
        player.ammo[WeaponType.SMG] = 50
        player.ammo[WeaponType.SHOTGUN] = 12
        player.ammo[WeaponType.RAILGUN] = 4
        player.targetEnemyId = null
        for (i in player.scarf.indices) {
            player.scarf[i].x = player.x - i * 9f
            player.scarf[i].y = player.y - 49f
        }
        cameraX = player.x
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.045f)
        updateEmbers(dt)

        if (phase == GamePhase.MENU) {
            menuAnimTime += dt
            // Lively idle hero pose on center catwalk with wind blowing the scarf
            player.aimAngle = sin(menuAnimTime * 1.1f) * 0.14f - 0.05f
            player.facing = 1f
            updateScarf(dt, windX = -155f + sin(menuAnimTime * 2.7f) * 45f)
            cameraX += ((worldWidth * 0.5f + sin(menuAnimTime * 0.35f) * 35f) - cameraX) * (dt * 2f).coerceAtMost(1f)
            return
        }

        if (phase == GamePhase.PAUSED) return

        // Decay screen feedback even during hit-stop or game over
        updateCameraShake(dt)
        screenFlashAlpha = max(0f, screenFlashAlpha - dt * 3.8f)
        damageVignetteAlpha = max(0f, damageVignetteAlpha - dt * 2.4f)

        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) {
                bannerText = null
                bannerIsBoss = false
            }
        }

        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            return
        }

        val timeScale = if (focusTimer > 0f && phase == GamePhase.PLAYING) {
            focusTimer = max(0f, focusTimer - dt)
            0.46f
        } else {
            1f
        }

        val worldDt = dt * timeScale
        // Player moves slightly crisper during slow-mo focus
        val playerDt = if (timeScale < 1f) dt * 0.82f else dt

        if (phase == GamePhase.PLAYING) {
            updatePlayer(playerDt)
            updateWaveDirector(worldDt)
            updateCrates(worldDt)
        } else {
            updateScarf(dt, windX = -85f)
        }

        updateEnemies(worldDt)
        updateProjectiles(worldDt)
        updateParticles(worldDt)
        updateShells(worldDt)
        updateAfterimages(dt)
        updateRailBeams(dt)
        updateFloatingTexts(dt)

        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) combo = 0
        }

        // Smooth camera tracking
        val targetCamX = player.x + player.facing * 55f
        cameraX += (targetCamX - cameraX) * (dt * 6.5f).coerceAtMost(1f)
    }

    private fun updateEmbers(dt: Float) {
        for (i in embers.indices) {
            val e = embers[i]
            e.x += (16f + (i % 4) * 5f) * dt
            e.y -= (10f + (i % 3) * 6f) * dt
            if (e.x > worldWidth + 10f) e.x = -10f
            if (e.y < -10f) e.y = groundY
        }
    }

    private fun updatePlayer(dt: Float) {
        val moveSpeed = 370f
        val gravity = 1520f
        val jumpVelocity = -695f
        val padVelocity = -950f

        player.invulnTimer = max(0f, player.invulnTimer - dt)
        player.fireCooldown = max(0f, player.fireCooldown - dt)
        player.recoilOffset = max(0f, player.recoilOffset - dt * 52f)
        player.muzzleFlashTimer = max(0f, player.muzzleFlashTimer - dt)
        player.dashCooldown = max(0f, player.dashCooldown - dt)
        player.coyoteTimer = max(0f, player.coyoteTimer - dt)
        player.jumpBufferTimer = max(0f, player.jumpBufferTimer - dt)
        player.dropThroughTimer = max(0f, player.dropThroughTimer - dt)
        manualTapAimTimer = max(0f, manualTapAimTimer - dt)

        // Push up on move stick jumps; push down drops through one-way platform
        if (input.moveY < -0.62f && player.onGround) {
            player.jumpBufferTimer = 0.1f
        }
        if (input.moveY > 0.65f && player.onGround) {
            player.dropThroughTimer = 0.22f
        }

        if (player.dashTimer > 0f) {
            player.dashTimer -= dt
            player.vx = player.dashDirX * 860f
            player.vy *= 0.65f
            if (random.nextFloat() < 0.7f) {
                afterimages.add(
                    Afterimage(
                        x = player.x,
                        y = player.y,
                        facing = player.facing,
                        aimAngle = player.aimAngle,
                        runCycle = player.runCycle,
                        onGround = player.onGround,
                    )
                )
            }
        } else {
            val targetVx = input.moveX.coerceIn(-1f, 1f) * moveSpeed
            val accel = if (player.onGround) 16f else 10f
            player.vx += (targetVx - player.vx) * (dt * accel).coerceAtMost(1f)
        }

        if (player.onGround) {
            player.coyoteTimer = 0.12f
        }

        if (player.jumpBufferTimer > 0f && player.coyoteTimer > 0f) {
            player.vy = jumpVelocity
            player.onGround = false
            player.coyoteTimer = 0f
            player.jumpBufferTimer = 0f
            emitBurst(player.x, player.y, 7, colorKind = 1, speedMin = 60f, speedMax = 180f)
            onEvent(GameEvent.JUMP)
        }

        val prevY = player.y
        player.vy += gravity * dt
        player.vy = min(player.vy, 980f)
        player.x += player.vx * dt
        player.y += player.vy * dt

        // Horizontal arena bounds
        if (player.x < 34f) {
            player.x = 34f
            player.vx = max(0f, player.vx)
        } else if (player.x > worldWidth - 34f) {
            player.x = worldWidth - 34f
            player.vx = min(0f, player.vx)
        }

        // Platform landing collisions
        player.onGround = false
        for (p in platforms) {
            if (player.x + playerHalfWidth > p.left && player.x - playerHalfWidth < p.right) {
                val dropping = p.oneWay && player.dropThroughTimer > 0f
                if (!dropping && player.vy >= 0f && prevY <= p.top + 8f && player.y >= p.top) {
                    if (p.isJumpPad) {
                        player.y = p.top
                        player.vy = padVelocity
                        player.onGround = false
                        emitBurst(player.x, p.top, 12, colorKind = 1, speedMin = 120f, speedMax = 300f)
                        addShake(4f, 0.1f)
                        onEvent(GameEvent.JUMP)
                    } else {
                        player.y = p.top
                        player.vy = 0f
                        player.onGround = true
                    }
                }
            }
        }

        // Safety floor clamp
        if (player.y > groundY) {
            player.y = groundY
            player.vy = 0f
            player.onGround = true
        }

        // Stride cycle animation
        if (player.onGround && abs(player.vx) > 25f) {
            player.runCycle += dt * (abs(player.vx) / 34f)
        } else if (!player.onGround) {
            player.runCycle += dt * 1.4f
        }

        // Determine aim angle & firing intent
        val shoulderY = player.y - 46f
        val manualStickActive = input.aimActive && hypot(input.aimX, input.aimY) > 0.22f
        val nearestTarget = findSmartTarget(player.x, shoulderY)
        player.targetEnemyId = if (aimMode == AimMode.SMART && !manualStickActive && manualTapAimTimer <= 0f) {
            nearestTarget?.id
        } else null

        var wantsFire = input.fireHeld || worldTapFireQueued
        when {
            manualStickActive -> {
                player.aimAngle = atan2(input.aimY, input.aimX)
                player.facing = if (cos(player.aimAngle) >= 0f) 1f else -1f
                wantsFire = true
            }
            manualTapAimTimer > 0f -> {
                player.aimAngle = manualTapAngle
                player.facing = if (cos(player.aimAngle) >= 0f) 1f else -1f
            }
            aimMode == AimMode.SMART && nearestTarget != null -> {
                val tx = nearestTarget.x
                val ty = nearestTarget.y - (36f * nearestTarget.type.scale)
                player.aimAngle = atan2(ty - shoulderY, tx - player.x)
                player.facing = if (cos(player.aimAngle) >= 0f) 1f else -1f
            }
            abs(input.moveX) > 0.15f -> {
                player.facing = if (input.moveX > 0f) 1f else -1f
                player.aimAngle = if (player.facing > 0f) 0f else PI.toFloat()
            }
        }

        if (wantsFire && player.fireCooldown <= 0f) {
            firePlayerWeapon(shoulderY)
            worldTapFireQueued = false
        }

        updateScarf(dt, windX = -player.vx * 0.72f - player.facing * 55f)
    }

    private fun findSmartTarget(originX: Float, originY: Float): EnemyState? {
        var best: EnemyState? = null
        var bestDist = Float.MAX_VALUE
        for (e in enemies) {
            val ey = e.y - 34f * e.type.scale
            val d = hypot(e.x - originX, ey - originY)
            if (d < bestDist && d < 760f) {
                bestDist = d
                best = e
            }
        }
        return best
    }

    private fun firePlayerWeapon(shoulderY: Float) {
        val weapon = player.activeWeapon
        val remaining = player.ammo[weapon] ?: 0
        if (weapon != WeaponType.PISTOL && remaining <= 0) {
            player.activeWeapon = WeaponType.PISTOL
            return
        }

        if (weapon != WeaponType.PISTOL) {
            val updated = remaining - 1
            player.ammo[weapon] = updated
            if (updated <= 0) {
                player.activeWeapon = WeaponType.PISTOL
            }
        }

        player.fireCooldown = weapon.fireRate
        player.recoilOffset = weapon.recoilKick
        player.muzzleFlashTimer = 0.065f
        shotsFired += 1

        val dirX = cos(player.aimAngle)
        val dirY = sin(player.aimAngle)
        val muzzleX = player.x + dirX * weapon.barrelLength
        val muzzleY = shoulderY + dirY * weapon.barrelLength

        // Recoil pushback on heavy guns
        if (weapon == WeaponType.SHOTGUN || weapon == WeaponType.RAILGUN) {
            player.vx -= dirX * 95f
            player.vy -= dirY * 32f
        }

        addShake(weapon.shakeAmount, if (weapon == WeaponType.RAILGUN) 0.18f else 0.09f)

        // Brass shell ejection
        val ejectDir = -player.facing
        shells.add(
            ShellCasing(
                x = player.x + dirX * 14f,
                y = shoulderY + dirY * 14f,
                vx = ejectDir * (95f + random.nextFloat() * 75f),
                vy = -170f - random.nextFloat() * 85f,
                angle = random.nextFloat() * 6f,
                spin = ejectDir * (8f + random.nextFloat() * 8f),
                colorKind = if (weapon == WeaponType.SHOTGUN) 2 else 0,
            )
        )

        if (weapon.isPiercing) {
            fireRailBeam(muzzleX, muzzleY, player.aimAngle, weapon.damage)
            onEvent(GameEvent.SHOT_RAILGUN)
        } else {
            val colorKind = when (weapon) {
                WeaponType.SHOTGUN -> 1
                WeaponType.SMG -> 0
                else -> 0
            }
            for (i in 0 until weapon.pellets) {
                val spread = (random.nextFloat() - 0.5f) * weapon.spreadRad
                val a = player.aimAngle + spread
                projectiles.add(
                    Projectile(
                        x = muzzleX,
                        y = muzzleY,
                        vx = cos(a) * weapon.bulletSpeed,
                        vy = sin(a) * weapon.bulletSpeed,
                        damage = weapon.damage,
                        fromPlayer = true,
                        colorKind = colorKind,
                        life = if (weapon == WeaponType.SHOTGUN) 0.55f else 1.25f,
                        radius = if (weapon == WeaponType.SHOTGUN) 4.2f else 5f,
                    )
                )
            }
            val event = when (weapon) {
                WeaponType.SMG -> GameEvent.SHOT_SMG
                WeaponType.SHOTGUN -> GameEvent.SHOT_SHOTGUN
                else -> GameEvent.SHOT_PISTOL
            }
            onEvent(event)
        }

        // Muzzle sparks
        emitBurst(muzzleX, muzzleY, if (weapon == WeaponType.SHOTGUN) 8 else 4, colorKind = if (weapon == WeaponType.RAILGUN || weapon == WeaponType.SHOTGUN) 1 else 0, speedMin = 90f, speedMax = 280f)
    }

    private fun fireRailBeam(x1: Float, y1: Float, angle: Float, damage: Float) {
        val maxLen = 1350f
        val dx = cos(angle)
        val dy = sin(angle)
        val x2 = x1 + dx * maxLen
        val y2 = y1 + dy * maxLen
        railBeams.add(RailBeam(x1, y1, x2, y2, life = 0.28f, maxLife = 0.28f, isPlayer = true))
        screenFlashAlpha = max(screenFlashAlpha, 0.22f)

        var hits = 0
        val toDamage = mutableListOf<Pair<EnemyState, Boolean>>()
        for (e in enemies) {
            val headX = e.x
            val headY = e.y - 54f * e.type.scale
            val headR = 16f * e.type.scale
            val bodyY = e.y - 28f * e.type.scale
            val bodyR = 26f * e.type.scale
            if (segmentCircleIntersect(x1, y1, x2, y2, headX, headY, headR)) {
                toDamage.add(e to true)
            } else if (segmentCircleIntersect(x1, y1, x2, y2, e.x, bodyY, bodyR)) {
                toDamage.add(e to false)
            }
        }
        for ((enemy, isHead) in toDamage) {
            hits++
            damageEnemy(enemy, if (isHead) damage * 2f else damage, isHead, dx * 280f)
        }
        if (hits > 0) {
            shotsHit += 1
            hitStopTimer = max(hitStopTimer, 0.045f)
        }
    }

    private fun updateScarf(dt: Float, windX: Float) {
        val anchorX = player.x - player.facing * 3f
        val anchorY = player.y - 49f
        player.scarf[0].x = anchorX
        player.scarf[0].y = anchorY

        val segLen = 9.5f
        for (i in 1 until player.scarf.size) {
            val prev = player.scarf[i - 1]
            val cur = player.scarf[i]
            cur.x += windX * dt * (0.6f + i * 0.12f)
            cur.y += (55f + sin(i * 1.4f + player.runCycle * 2f) * 40f) * dt
            val dx = cur.x - prev.x
            val dy = cur.y - prev.y
            val dist = max(0.001f, hypot(dx, dy))
            if (dist > segLen) {
                cur.x = prev.x + (dx / dist) * segLen
                cur.y = prev.y + (dy / dist) * segLen
            }
        }
    }

    private fun updateWaveDirector(dt: Float) {
        if (pendingSpawns.isNotEmpty()) {
            spawnTimer -= dt
            if (spawnTimer <= 0f && enemies.size < 9) {
                val type = pendingSpawns.removeAt(0)
                spawnEnemy(type)
                spawnTimer = max(0.45f, 1.15f - wave * 0.055f)
            }
            return
        }

        if (enemies.isEmpty()) {
            if (waveTransitionTimer <= 0f) {
                waveTransitionTimer = 1.65f
                showBanner("WAVE $wave CLEARED", isBoss = false, duration = 1.5f)
                onEvent(GameEvent.WAVE_CLEAR)
                // Small recovery between waves
                player.hp = min(player.maxHp, player.hp + 15f)
                floatingTexts.add(FloatingText(player.x, player.y - 82f, "+15 HP", colorKind = 2, isLarge = true))
            } else {
                waveTransitionTimer -= dt
                if (waveTransitionTimer <= 0f) {
                    wave += 1
                    if (wave > bestWave) bestWave = wave
                    queueWave(wave)
                }
            }
        }
    }

    private fun queueWave(waveNum: Int) {
        pendingSpawns.clear()
        val isBossWave = waveNum % 5 == 0
        if (isBossWave) {
            showBanner("BOSS INCOMING", isBoss = true, duration = 2.0f)
            pendingSpawns.add(EnemyType.BOSS)
            pendingSpawns.add(EnemyType.TROOPER)
            pendingSpawns.add(EnemyType.RUNNER)
            pendingSpawns.add(EnemyType.DRONE)
            onEvent(GameEvent.BOSS_SPAWN)
        } else {
            showBanner("WAVE $waveNum", isBoss = false, duration = 1.4f)
            val total = 4 + waveNum * 2
            repeat(total.coerceAtMost(18)) { idx ->
                val roll = random.nextFloat()
                val type = when {
                    waveNum >= 3 && roll < 0.16f -> EnemyType.SNIPER
                    waveNum >= 2 && roll < 0.34f -> EnemyType.HEAVY
                    waveNum >= 2 && roll < 0.50f -> EnemyType.DRONE
                    roll < 0.72f -> EnemyType.TROOPER
                    else -> EnemyType.RUNNER
                }
                pendingSpawns.add(if (idx == 0 && waveNum == 1) EnemyType.RUNNER else type)
            }
        }
        spawnTimer = 0.4f
    }

    private fun spawnEnemy(type: EnemyType) {
        val fromLeft = random.nextBoolean()
        val spawnX = if (fromLeft) 48f else worldWidth - 48f
        val spawnY = when (type) {
            EnemyType.DRONE -> 150f + random.nextFloat() * 140f
            EnemyType.SNIPER -> 285f
            EnemyType.BOSS -> groundY
            else -> if (random.nextFloat() < 0.45f) 515f else groundY
        }
        val hpScale = 1f + (wave - 1) * 0.08f
        enemies.add(EnemyState(nextEntityId++, type, spawnX, spawnY, hp = type.maxHp * hpScale))
        emitBurst(spawnX, spawnY - 30f, 9, colorKind = enemyColorKind(type), speedMin = 80f, speedMax = 220f)
    }

    private fun updateCrates(dt: Float) {
        crateTimer -= dt
        if (crateTimer <= 0f && crates.size < 2) {
            crateTimer = 11f + random.nextFloat() * 6f
            val roll = random.nextFloat()
            val type = when {
                player.hp < 55f && roll < 0.55f -> CrateType.MEDKIT
                roll < 0.40f -> CrateType.MEDKIT
                roll < 0.78f -> CrateType.AMMO
                else -> CrateType.FOCUS
            }
            val cx = 140f + random.nextFloat() * (worldWidth - 280f)
            crates.add(SupplyCrate(nextEntityId++, cx, 40f, type = type))
        }

        val iterator = crates.iterator()
        while (iterator.hasNext()) {
            val c = iterator.next()
            c.life -= dt
            c.bobPhase += dt * 4f
            if (!c.onGround) {
                c.y += c.vy * dt
                for (p in platforms) {
                    if (!p.isJumpPad && c.x > p.left && c.x < p.right && c.y >= p.top && c.y - c.vy * dt <= p.top + 10f) {
                        c.y = p.top
                        c.onGround = true
                        break
                    }
                }
                if (c.y >= groundY) {
                    c.y = groundY
                    c.onGround = true
                }
            }

            val picked = hypot(c.x - player.x, (c.y - 16f) - (player.y - 30f)) < 48f
            if (picked) {
                when (c.type) {
                    CrateType.MEDKIT -> {
                        player.hp = min(player.maxHp, player.hp + 35f)
                        floatingTexts.add(FloatingText(c.x, c.y - 42f, "+35 HP", colorKind = 2, isLarge = true))
                    }
                    CrateType.AMMO -> {
                        player.ammo[WeaponType.SMG] = min(WeaponType.SMG.maxAmmo, (player.ammo[WeaponType.SMG] ?: 0) + 45)
                        player.ammo[WeaponType.SHOTGUN] = min(WeaponType.SHOTGUN.maxAmmo, (player.ammo[WeaponType.SHOTGUN] ?: 0) + 10)
                        player.ammo[WeaponType.RAILGUN] = min(WeaponType.RAILGUN.maxAmmo, (player.ammo[WeaponType.RAILGUN] ?: 0) + 4)
                        floatingTexts.add(FloatingText(c.x, c.y - 42f, "AMMO FULL", colorKind = 3, isLarge = true))
                    }
                    CrateType.FOCUS -> {
                        focusTimer = focusMaxDuration
                        floatingTexts.add(FloatingText(c.x, c.y - 42f, "FOCUS", colorKind = 3, isLarge = true))
                    }
                }
                emitBurst(c.x, c.y - 16f, 12, colorKind = if (c.type == CrateType.MEDKIT) 2 else 1, speedMin = 80f, speedMax = 240f)
                onEvent(GameEvent.CRATE_PICKUP)
                iterator.remove()
            } else if (c.life <= 0f) {
                iterator.remove()
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val px = player.x
        val py = player.y - 36f
        val gravity = 1480f

        val iterator = enemies.iterator()
        while (iterator.hasNext()) {
            val e = iterator.next()
            e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)
            e.muzzleFlashTimer = max(0f, e.muzzleFlashTimer - dt)
            e.patrolPhase += dt

            val dx = px - e.x
            val dy = py - (e.y - 36f * e.type.scale)
            val dist = hypot(dx, dy)
            e.facing = if (dx >= 0f) 1f else -1f
            e.aimAngle = atan2(dy, dx)

            if (e.type.isFlying) {
                val targetX = px + sin(e.patrolPhase * 0.9f) * 260f
                val targetY = max(110f, min(330f, py - 150f + sin(e.patrolPhase * 2.1f) * 38f))
                e.vx += ((targetX - e.x).coerceIn(-e.type.speed, e.type.speed) - e.vx) * (dt * 3f).coerceAtMost(1f)
                e.vy += ((targetY - e.y).coerceIn(-160f, 160f) - e.vy) * (dt * 3f).coerceAtMost(1f)
                e.x = (e.x + e.vx * dt).coerceIn(46f, worldWidth - 46f)
                e.y = (e.y + e.vy * dt).coerceIn(85f, groundY - 120f)
            } else {
                val moveDir = when {
                    e.type == EnemyType.RUNNER -> e.facing
                    dist > e.type.preferredRange + 45f -> e.facing
                    dist < e.type.preferredRange - 70f -> -e.facing * 0.65f
                    else -> 0f
                }
                val targetVx = moveDir * e.type.speed
                e.vx += (targetVx - e.vx) * (dt * 8f).coerceAtMost(1f)

                // Jump up to reach higher platforms occasionally
                if (e.onGround && e.type != EnemyType.SNIPER && dy < -110f && abs(dx) < 260f && random.nextFloat() < dt * 1.15f) {
                    e.vy = -660f
                    e.onGround = false
                }

                val prevY = e.y
                e.vy += gravity * dt
                e.x = (e.x + e.vx * dt).coerceIn(36f, worldWidth - 36f)
                e.y += e.vy * dt
                e.onGround = false
                for (p in platforms) {
                    if (!p.isJumpPad && e.x + 14f > p.left && e.x - 14f < p.right && e.vy >= 0f && prevY <= p.top + 8f && e.y >= p.top) {
                        e.y = p.top
                        e.vy = 0f
                        e.onGround = true
                    }
                }
                if (e.y > groundY) {
                    e.y = groundY
                    e.vy = 0f
                    e.onGround = true
                }
                if (abs(e.vx) > 20f && e.onGround) {
                    e.runCycle += dt * (abs(e.vx) / 34f)
                }
            }

            if (phase != GamePhase.PLAYING) continue

            // Combat behaviors
            if (e.type == EnemyType.RUNNER) {
                e.fireTimer -= dt
                if (dist < 56f && e.fireTimer <= 0f) {
                    damagePlayer(14f, e.facing * 260f)
                    e.fireTimer = e.type.fireCooldown
                }
            } else {
                if (e.telegraphTimer > 0f) {
                    e.telegraphTimer -= dt
                    // Sniper locks onto last angle for dodge fairness
                    if (e.type != EnemyType.SNIPER || e.telegraphTimer > 0.25f) {
                        e.telegraphAngle = e.aimAngle
                    }
                    if (e.telegraphTimer <= 0f) {
                        fireEnemyWeapon(e)
                    }
                } else {
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && dist < 880f) {
                        e.telegraphTimer = when (e.type) {
                            EnemyType.SNIPER -> 0.85f
                            EnemyType.BOSS -> 0.58f
                            else -> 0.36f
                        }
                        e.telegraphAngle = e.aimAngle
                        e.fireTimer = e.type.fireCooldown + random.nextFloat() * 0.45f
                    }
                }
            }

            if (e.hp <= 0f) {
                iterator.remove()
            }
        }
    }

    private fun fireEnemyWeapon(e: EnemyState) {
        val shoulderY = e.y - 44f * e.type.scale
        val angle = e.telegraphAngle
        val muzzleX = e.x + cos(angle) * 32f * e.type.scale
        val muzzleY = shoulderY + sin(angle) * 32f * e.type.scale
        val colorKind = enemyColorKind(e.type)
        e.muzzleFlashTimer = 0.08f

        when (e.type) {
            EnemyType.HEAVY -> {
                for (i in -1..1) {
                    val a = angle + i * 0.14f
                    projectiles.add(
                        Projectile(muzzleX, muzzleY, cos(a) * 520f, sin(a) * 520f, damage = 11f, fromPlayer = false, colorKind = colorKind, radius = 6f)
                    )
                }
            }
            EnemyType.SNIPER -> {
                projectiles.add(
                    Projectile(muzzleX, muzzleY, cos(angle) * 980f, sin(angle) * 980f, damage = 22f, fromPlayer = false, colorKind = colorKind, radius = 5.5f)
                )
            }
            EnemyType.BOSS -> {
                for (i in -2..2) {
                    val a = angle + i * 0.13f
                    projectiles.add(
                        Projectile(muzzleX, muzzleY, cos(a) * 560f, sin(a) * 560f, damage = 12f, fromPlayer = false, colorKind = colorKind, radius = 7f)
                    )
                }
                addShake(6f, 0.14f)
            }
            else -> {
                projectiles.add(
                    Projectile(muzzleX, muzzleY, cos(angle) * 560f, sin(angle) * 560f, damage = 10f, fromPlayer = false, colorKind = colorKind, radius = 5.5f)
                )
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val iterator = projectiles.iterator()
        while (iterator.hasNext()) {
            val pr = iterator.next()
            pr.prevX = pr.x
            pr.prevY = pr.y
            pr.x += pr.vx * dt
            pr.y += pr.vy * dt
            pr.life -= dt

            var remove = pr.life <= 0f || pr.x < -30f || pr.x > worldWidth + 30f || pr.y < -30f || pr.y > groundY + 12f

            if (!remove && pr.fromPlayer) {
                for (e in enemies) {
                    if (e.hp <= 0f) continue
                    val headX = e.x
                    val headY = e.y - 54f * e.type.scale
                    val headR = (15f * e.type.scale) + pr.radius
                    val bodyY = e.y - 28f * e.type.scale
                    val bodyR = (22f * e.type.scale) + pr.radius

                    val hitHead = segmentCircleIntersect(pr.prevX, pr.prevY, pr.x, pr.y, headX, headY, headR)
                    val hitBody = !hitHead && segmentCircleIntersect(pr.prevX, pr.prevY, pr.x, pr.y, e.x, bodyY, bodyR)
                    if (hitHead || hitBody) {
                        shotsHit += 1
                        damageEnemy(e, if (hitHead) pr.damage * 2f else pr.damage, hitHead, if (pr.vx >= 0f) 140f else -140f)
                        remove = true
                        break
                    }
                }
            } else if (!remove && !pr.fromPlayer && phase == GamePhase.PLAYING) {
                val playerHitY = player.y - 34f
                if (segmentCircleIntersect(pr.prevX, pr.prevY, pr.x, pr.y, player.x, playerHitY, 20f)) {
                    damagePlayer(pr.damage, if (pr.vx >= 0f) 180f else -180f)
                    remove = true
                }
            }

            if (remove) {
                if (pr.y >= groundY) {
                    emitBurst(pr.x, groundY - 2f, 4, colorKind = pr.colorKind, speedMin = 60f, speedMax = 160f)
                }
                iterator.remove()
            }
        }
    }

    private fun damageEnemy(e: EnemyState, amount: Float, isHeadshot: Boolean, knockbackVx: Float) {
        e.hp -= amount
        e.hitFlashTimer = 0.11f
        if (e.type != EnemyType.BOSS) {
            e.vx += knockbackVx * if (e.type == EnemyType.HEAVY) 0.35f else 1f
        }

        val hitY = e.y - (if (isHeadshot) 54f else 32f) * e.type.scale
        emitBurst(e.x, hitY, if (isHeadshot) 11 else 6, colorKind = if (isHeadshot) 0 else enemyColorKind(e.type), speedMin = 90f, speedMax = 290f)

        if (isHeadshot) {
            headshots += 1
            hitStopTimer = max(hitStopTimer, 0.028f)
            floatingTexts.add(FloatingText(e.x, hitY - 14f, "CRIT", colorKind = 0, isLarge = true))
            onEvent(GameEvent.HEADSHOT)
        } else {
            onEvent(GameEvent.HIT)
        }

        if (e.hp <= 0f) {
            kills += 1
            combo += 1
            comboTimer = comboDuration
            val mult = combo.coerceIn(1, 12)
            val earned = e.type.scoreValue * mult + if (isHeadshot) 50 else 0
            score += earned
            if (score > bestScore) {
                bestScore = score
                isNewBest = true
            }
            floatingTexts.add(FloatingText(e.x, e.y - 68f * e.type.scale, "+$earned", colorKind = 1, isLarge = e.type == EnemyType.BOSS))
            // Stylish geometric ink shatter (PG-13 clean, no gore)
            emitBurst(e.x, e.y - 34f * e.type.scale, if (e.type == EnemyType.BOSS) 36 else 18, colorKind = enemyColorKind(e.type), speedMin = 130f, speedMax = 430f)
            if (e.type == EnemyType.BOSS) {
                addShake(16f, 0.4f)
                screenFlashAlpha = 0.38f
                hitStopTimer = 0.08f
                onEvent(GameEvent.BOSS_DEFEAT)
            } else {
                addShake(5.5f, 0.1f)
                onEvent(GameEvent.ENEMY_DEFEAT)
            }
        }
    }

    private fun damagePlayer(amount: Float, knockbackVx: Float) {
        if (player.invulnTimer > 0f || phase != GamePhase.PLAYING) return
        player.hp = max(0f, player.hp - amount)
        player.invulnTimer = 0.65f
        player.vx += knockbackVx
        player.vy = -210f
        damageVignetteAlpha = 0.65f
        addShake(9f, 0.2f)
        emitBurst(player.x, player.y - 36f, 10, colorKind = 2, speedMin = 80f, speedMax = 260f)
        onEvent(GameEvent.PLAYER_HURT)

        if (player.hp <= 0f && !hurtResetDone) {
            hurtResetDone = true
            phase = GamePhase.GAME_OVER
            if (wave > bestWave) bestWave = wave
            emitBurst(player.x, player.y - 34f, 26, colorKind = 2, speedMin = 120f, speedMax = 380f)
            onEvent(GameEvent.GAME_OVER)
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            p.vy += 680f * p.gravityScale * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.angle += p.spin * dt
            if (p.y > groundY) {
                p.y = groundY
                p.vy *= -0.45f
                p.vx *= 0.72f
            }
            if (p.life <= 0f) it.remove()
        }
    }

    private fun updateShells(dt: Float) {
        val it = shells.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.life -= dt
            s.vy += 980f * dt
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.angle += s.spin * dt
            if (s.y > groundY - 2f) {
                s.y = groundY - 2f
                s.vy *= -0.35f
                s.vx *= 0.6f
                s.spin *= 0.5f
            }
            if (s.life <= 0f) it.remove()
        }
    }

    private fun updateAfterimages(dt: Float) {
        val it = afterimages.iterator()
        while (it.hasNext()) {
            val a = it.next()
            a.life -= dt
            if (a.life <= 0f) it.remove()
        }
    }

    private fun updateRailBeams(dt: Float) {
        val it = railBeams.iterator()
        while (it.hasNext()) {
            val r = it.next()
            r.life -= dt
            if (r.life <= 0f) it.remove()
        }
    }

    private fun updateFloatingTexts(dt: Float) {
        val it = floatingTexts.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.life -= dt
            f.y -= 52f * dt
            if (f.life <= 0f) it.remove()
        }
    }

    private fun updateCameraShake(dt: Float) {
        if (shakeTimer > 0f) {
            shakeTimer -= dt
            val strength = shakeIntensity * (shakeTimer / 0.25f).coerceIn(0f, 1f)
            shakeOffsetX = (random.nextFloat() * 2f - 1f) * strength
            shakeOffsetY = (random.nextFloat() * 2f - 1f) * strength
        } else {
            shakeOffsetX = 0f
            shakeOffsetY = 0f
        }
    }

    private fun addShake(intensity: Float, duration: Float) {
        shakeIntensity = max(shakeIntensity, intensity)
        shakeTimer = max(shakeTimer, duration)
    }

    private fun showBanner(text: String, isBoss: Boolean, duration: Float) {
        bannerText = text
        bannerIsBoss = isBoss
        bannerTimer = duration
    }

    private fun emitBurst(
        x: Float,
        y: Float,
        count: Int,
        colorKind: Int,
        speedMin: Float,
        speedMax: Float,
    ) {
        repeat(count) {
            val a = random.nextFloat() * 2f * PI.toFloat()
            val spd = speedMin + random.nextFloat() * (speedMax - speedMin)
            val life = 0.26f + random.nextFloat() * 0.42f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(a) * spd,
                    vy = sin(a) * spd - 60f,
                    size = 3f + random.nextFloat() * 5f,
                    life = life,
                    maxLife = life,
                    colorKind = colorKind,
                    gravityScale = if (random.nextBoolean()) 0.9f else 0.35f,
                    isLine = random.nextFloat() < 0.55f,
                    angle = a,
                    spin = (random.nextFloat() - 0.5f) * 12f,
                )
            )
        }
    }

    private fun enemyColorKind(type: EnemyType): Int = when (type) {
        EnemyType.RUNNER -> 2
        EnemyType.TROOPER -> 3
        EnemyType.HEAVY -> 4
        EnemyType.SNIPER -> 5
        EnemyType.DRONE -> 6
        EnemyType.BOSS -> 5
    }

    private fun segmentCircleIntersect(
        x1: Float, y1: Float, x2: Float, y2: Float,
        cx: Float, cy: Float, r: Float,
    ): Boolean {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        val t = if (lenSq < 0.0001f) 0f else (((cx - x1) * dx + (cy - y1) * dy) / lenSq).coerceIn(0f, 1f)
        val px = x1 + t * dx
        val py = y1 + t * dy
        val ddx = cx - px
        val ddy = cy - py
        return ddx * ddx + ddy * ddy <= r * r
    }

    fun buildHudSnapshot(): HudSnapshot {
        val boss = enemies.firstOrNull { it.type == EnemyType.BOSS }
        return HudSnapshot(
            phase = phase,
            hp = player.hp.toInt(),
            maxHp = player.maxHp.toInt(),
            score = score,
            bestScore = bestScore,
            isNewBest = isNewBest,
            wave = wave,
            bestWave = bestWave,
            kills = kills,
            headshots = headshots,
            shotsFired = shotsFired,
            shotsHit = shotsHit,
            combo = combo,
            comboProgress = (comboTimer / comboDuration).coerceIn(0f, 1f),
            activeWeapon = player.activeWeapon,
            ammoByWeapon = player.ammo.toMap(),
            dashReadyProgress = (1f - player.dashCooldown / 1.05f).coerceIn(0f, 1f),
            focusRemaining = (focusTimer / focusMaxDuration).coerceIn(0f, 1f),
            bossHpProgress = boss?.let { (it.hp / it.maxHp).coerceIn(0f, 1f) },
            bannerText = bannerText,
            bannerIsBoss = bannerIsBoss,
            aimMode = aimMode,
        )
    }
}
