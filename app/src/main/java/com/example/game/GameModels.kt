package com.example.game

import androidx.compose.runtime.Immutable
import com.example.R

enum class GamePhase {
    MENU,
    PLAYING,
    PAUSED,
    GAME_OVER,
}

enum class AimMode {
    SMART,
    MANUAL,
}

enum class WeaponType(
    val labelRes: Int,
    val fireRate: Float,
    val damage: Float,
    val bulletSpeed: Float,
    val pellets: Int,
    val spreadRad: Float,
    val recoilKick: Float,
    val shakeAmount: Float,
    val maxAmmo: Int,
    val barrelLength: Float,
    val isPiercing: Boolean = false,
) {
    PISTOL(
        labelRes = R.string.label_weapon_pistol,
        fireRate = 0.22f,
        damage = 28f,
        bulletSpeed = 1280f,
        pellets = 1,
        spreadRad = 0.025f,
        recoilKick = 7f,
        shakeAmount = 3.2f,
        maxAmmo = -1, // infinite
        barrelLength = 34f,
    ),
    SMG(
        labelRes = R.string.label_weapon_smg,
        fireRate = 0.088f,
        damage = 16f,
        bulletSpeed = 1180f,
        pellets = 1,
        spreadRad = 0.095f,
        recoilKick = 5f,
        shakeAmount = 2.4f,
        maxAmmo = 90,
        barrelLength = 38f,
    ),
    SHOTGUN(
        labelRes = R.string.label_weapon_shotgun,
        fireRate = 0.56f,
        damage = 20f,
        bulletSpeed = 1040f,
        pellets = 5,
        spreadRad = 0.26f,
        recoilKick = 14f,
        shakeAmount = 9.5f,
        maxAmmo = 24,
        barrelLength = 44f,
    ),
    RAILGUN(
        labelRes = R.string.label_weapon_railgun,
        fireRate = 0.72f,
        damage = 96f,
        bulletSpeed = 2400f,
        pellets = 1,
        spreadRad = 0.0f,
        recoilKick = 16f,
        shakeAmount = 12f,
        maxAmmo = 10,
        barrelLength = 52f,
        isPiercing = true,
    ),
}

enum class EnemyType(
    val maxHp: Float,
    val speed: Float,
    val scoreValue: Int,
    val scale: Float,
    val fireCooldown: Float,
    val preferredRange: Float,
    val isFlying: Boolean = false,
) {
    RUNNER(maxHp = 48f, speed = 285f, scoreValue = 100, scale = 0.96f, fireCooldown = 1.1f, preferredRange = 46f),
    TROOPER(maxHp = 72f, speed = 155f, scoreValue = 150, scale = 1.0f, fireCooldown = 1.65f, preferredRange = 360f),
    HEAVY(maxHp = 165f, speed = 98f, scoreValue = 280, scale = 1.24f, fireCooldown = 2.1f, preferredRange = 290f),
    SNIPER(maxHp = 58f, speed = 115f, scoreValue = 220, scale = 0.95f, fireCooldown = 2.8f, preferredRange = 540f),
    DRONE(maxHp = 65f, speed = 185f, scoreValue = 200, scale = 0.85f, fireCooldown = 1.9f, preferredRange = 260f, isFlying = true),
    BOSS(maxHp = 950f, speed = 92f, scoreValue = 1500, scale = 1.75f, fireCooldown = 1.7f, preferredRange = 340f),
}

enum class CrateType {
    MEDKIT,
    AMMO,
    FOCUS,
}

enum class GameEvent {
    SHOT_PISTOL,
    SHOT_SMG,
    SHOT_SHOTGUN,
    SHOT_RAILGUN,
    JUMP,
    DASH,
    HEADSHOT,
    HIT,
    ENEMY_DEFEAT,
    BOSS_DEFEAT,
    PLAYER_HURT,
    CRATE_PICKUP,
    WAVE_CLEAR,
    BOSS_SPAWN,
    GAME_OVER,
}

data class Platform(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val oneWay: Boolean = true,
    val isJumpPad: Boolean = false,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

data class Vec2(var x: Float = 0f, var y: Float = 0f)

class PlayerState {
    var x: Float = 600f
    var y: Float = 560f
    var vx: Float = 0f
    var vy: Float = 0f
    var onGround: Boolean = false
    var facing: Float = 1f // 1f right, -1f left
    var aimAngle: Float = 0f
    var hp: Float = 100f
    val maxHp: Float = 100f
    var coyoteTimer: Float = 0f
    var jumpBufferTimer: Float = 0f
    var dropThroughTimer: Float = 0f
    var fireCooldown: Float = 0f
    var recoilOffset: Float = 0f
    var muzzleFlashTimer: Float = 0f
    var invulnTimer: Float = 0f
    var dashTimer: Float = 0f
    var dashCooldown: Float = 0f
    var dashDirX: Float = 1f
    var runCycle: Float = 0f
    var activeWeapon: WeaponType = WeaponType.PISTOL
    val ammo: MutableMap<WeaponType, Int> = mutableMapOf(
        WeaponType.PISTOL to -1,
        WeaponType.SMG to 45,
        WeaponType.SHOTGUN to 10,
        WeaponType.RAILGUN to 4,
    )
    val scarf: Array<Vec2> = Array(6) { Vec2(600f - it * 10f, 520f) }
    var targetEnemyId: Int? = null
}

class EnemyState(
    val id: Int,
    val type: EnemyType,
    var x: Float,
    var y: Float,
    var hp: Float = type.maxHp,
) {
    val maxHp: Float = hp
    var vx: Float = 0f
    var vy: Float = 0f
    var onGround: Boolean = false
    var facing: Float = -1f
    var aimAngle: Float = Math.PI.toFloat()
    var runCycle: Float = (id * 1.3f)
    var fireTimer: Float = 0.7f + (id % 3) * 0.35f
    var telegraphTimer: Float = 0f
    var telegraphAngle: Float = 0f
    var hitFlashTimer: Float = 0f
    var muzzleFlashTimer: Float = 0f
    var attackBurstLeft: Int = 0
    var patrolPhase: Float = id * 0.9f
    var hoverBaseY: Float = y
}

class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val damage: Float,
    val fromPlayer: Boolean,
    val colorKind: Int, // 0=gold, 1=cyan, 2=vermilion, 3=amber, 4=violet, 5=magenta, 6=teal
    var life: Float = 1.6f,
    var radius: Float = 5f,
    var prevX: Float = x,
    var prevY: Float = y,
)

class RailBeam(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    var life: Float = 0.24f,
    val maxLife: Float = 0.24f,
    val isPlayer: Boolean = true,
)

class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var life: Float,
    val maxLife: Float,
    val colorKind: Int,
    val gravityScale: Float = 1f,
    val isLine: Boolean = false,
    var angle: Float = 0f,
    var spin: Float = 0f,
)

class ShellCasing(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var spin: Float,
    var life: Float = 1.4f,
    val colorKind: Int = 0,
)

class FloatingText(
    var x: Float,
    var y: Float,
    val text: String,
    val colorKind: Int, // 0=gold crit, 1=white score, 2=emerald heal, 3=cyan ammo
    var life: Float = 0.72f,
    val maxLife: Float = 0.72f,
    val isLarge: Boolean = false,
)

class SupplyCrate(
    val id: Int,
    var x: Float,
    var y: Float,
    var vy: Float = 95f,
    val type: CrateType,
    var onGround: Boolean = false,
    var life: Float = 16f,
    var bobPhase: Float = 0f,
)

class Afterimage(
    val x: Float,
    val y: Float,
    val facing: Float,
    val aimAngle: Float,
    val runCycle: Float,
    val onGround: Boolean,
    var life: Float = 0.22f,
    val maxLife: Float = 0.22f,
)

data class PlayerInput(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val aimX: Float = 0f,
    val aimY: Float = 0f,
    val aimActive: Boolean = false,
    val jumpHeld: Boolean = false,
    val fireHeld: Boolean = false,
)

@Immutable
data class HudSnapshot(
    val phase: GamePhase = GamePhase.MENU,
    val hp: Int = 100,
    val maxHp: Int = 100,
    val score: Int = 0,
    val bestScore: Int = 0,
    val isNewBest: Boolean = false,
    val wave: Int = 1,
    val bestWave: Int = 1,
    val kills: Int = 0,
    val headshots: Int = 0,
    val shotsFired: Int = 0,
    val shotsHit: Int = 0,
    val combo: Int = 0,
    val comboProgress: Float = 0f,
    val activeWeapon: WeaponType = WeaponType.PISTOL,
    val ammoByWeapon: Map<WeaponType, Int> = mapOf(
        WeaponType.PISTOL to -1,
        WeaponType.SMG to 45,
        WeaponType.SHOTGUN to 10,
        WeaponType.RAILGUN to 4,
    ),
    val dashReadyProgress: Float = 1f,
    val focusRemaining: Float = 0f,
    val bossHpProgress: Float? = null,
    val bannerText: String? = null,
    val bannerIsBoss: Boolean = false,
    val aimMode: AimMode = AimMode.SMART,
) {
    val accuracyPercent: Int
        get() = if (shotsFired <= 0) 0 else ((shotsHit.toFloat() / shotsFired) * 100f).toInt().coerceIn(0, 100)
}
