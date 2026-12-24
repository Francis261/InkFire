package com.example.ui.game

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.example.audio.SoundEngine
import com.example.data.GamePreferences
import com.example.game.AimMode
import com.example.game.GameEngine
import com.example.game.GameEvent
import com.example.game.GamePhase
import com.example.game.HudSnapshot
import com.example.game.PlayerInput
import com.example.game.WeaponType
import com.example.ui.theme.ArenaThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = GamePreferences(application)
    private val soundEngine = SoundEngine(initialEnabled = prefs.soundEnabled)

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        application.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        application.getSystemService(Vibrator::class.java)
    }

    private var _soundEnabled = MutableStateFlow(prefs.soundEnabled)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    private var _hapticsEnabled = MutableStateFlow(prefs.hapticsEnabled)
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private var _themeMode = MutableStateFlow(prefs.themeMode)
    val themeMode: StateFlow<ArenaThemeMode> = _themeMode.asStateFlow()

    val engine: GameEngine = GameEngine(
        onEvent = { event -> handleGameEvent(event) }
    ).apply {
        bestScore = prefs.bestScore
        bestWave = prefs.bestWave
        aimMode = prefs.aimMode
    }

    private val _hudState = MutableStateFlow(engine.buildHudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    // Lightweight frame counter read ONLY inside the Canvas draw lambda to avoid full-tree recomposition
    var frameCounter by mutableLongStateOf(0L)
        private set

    private var moveX = 0f
    private var moveY = 0f
    private var aimX = 0f
    private var aimY = 0f
    private var aimActive = false
    private var fireHeld = false
    private var lastHudSyncTime = 0f
    private var elapsed = 0f

    fun stepFrame(dt: Float) {
        engine.step(dt)
        frameCounter += 1L
        elapsed += dt

        // Sync HUD snapshot when discrete values change or at ~15Hz for smooth gauges
        val next = engine.buildHudSnapshot()
        val discreteChanged =
            next.phase != _hudState.value.phase ||
                next.hp != _hudState.value.hp ||
                next.score != _hudState.value.score ||
                next.wave != _hudState.value.wave ||
                next.activeWeapon != _hudState.value.activeWeapon ||
                next.ammoByWeapon != _hudState.value.ammoByWeapon ||
                next.combo != _hudState.value.combo ||
                next.bannerText != _hudState.value.bannerText ||
                next.aimMode != _hudState.value.aimMode
        if (discreteChanged || elapsed - lastHudSyncTime >= 0.065f) {
            _hudState.value = next
            lastHudSyncTime = elapsed
            if (next.phase == GamePhase.GAME_OVER) {
                persistRecords()
            }
        }
    }

    fun startGame() {
        soundEngine.playClick()
        resetInputState()
        engine.startNewGame()
        syncHudNow()
    }

    fun pauseGame() {
        if (engine.phase == GamePhase.PLAYING) {
            engine.setPaused(true)
            resetInputState()
            syncHudNow()
        }
    }

    fun resumeGame() {
        soundEngine.playClick()
        engine.setPaused(false)
        syncHudNow()
    }

    fun returnToMenu() {
        soundEngine.playClick()
        persistRecords()
        resetInputState()
        engine.returnToMenu()
        syncHudNow()
    }

    fun onMoveVector(x: Float, y: Float) {
        moveX = x
        moveY = y
        pushInput()
    }

    fun onAimVector(x: Float, y: Float, active: Boolean) {
        aimX = x
        aimY = y
        aimActive = active
        pushInput()
    }

    fun onFirePressed(pressed: Boolean) {
        fireHeld = pressed
        pushInput()
    }

    fun onJump() {
        engine.requestJump()
    }

    fun onDropThrough() {
        engine.requestDropThrough()
    }

    fun onDash() {
        engine.requestDash()
    }

    fun onSelectWeapon(weapon: WeaponType) {
        soundEngine.playClick()
        engine.selectWeapon(weapon)
        syncHudNow()
    }

    fun onCanvasTapWorld(worldX: Float, worldY: Float) {
        engine.aimAndShootAtWorldPoint(worldX, worldY)
    }

    fun toggleSound() {
        val next = !_soundEnabled.value
        _soundEnabled.value = next
        soundEngine.enabled = next
        prefs.soundEnabled = next
        if (next) soundEngine.playClick()
    }

    fun toggleHaptics() {
        val next = !_hapticsEnabled.value
        _hapticsEnabled.value = next
        prefs.hapticsEnabled = next
        if (next) vibrate(18L, 80)
    }

    fun toggleTheme() {
        val next = if (_themeMode.value == ArenaThemeMode.NOIR) ArenaThemeMode.PAPER else ArenaThemeMode.NOIR
        _themeMode.value = next
        prefs.themeMode = next
        soundEngine.playClick()
    }

    fun toggleAimMode() {
        val next = if (engine.aimMode == AimMode.SMART) AimMode.MANUAL else AimMode.SMART
        engine.aimMode = next
        prefs.aimMode = next
        soundEngine.playClick()
        syncHudNow()
    }

    private fun pushInput() {
        engine.updateInput(
            PlayerInput(
                moveX = moveX,
                moveY = moveY,
                aimX = aimX,
                aimY = aimY,
                aimActive = aimActive,
                fireHeld = fireHeld,
            )
        )
    }

    private fun resetInputState() {
        moveX = 0f
        moveY = 0f
        aimX = 0f
        aimY = 0f
        aimActive = false
        fireHeld = false
        pushInput()
    }

    private fun syncHudNow() {
        _hudState.value = engine.buildHudSnapshot()
    }

    private fun persistRecords() {
        if (engine.bestScore > prefs.bestScore) prefs.bestScore = engine.bestScore
        if (engine.bestWave > prefs.bestWave) prefs.bestWave = engine.bestWave
    }

    private fun handleGameEvent(event: GameEvent) {
        soundEngine.play(event)
        if (!_hapticsEnabled.value) return
        when (event) {
            GameEvent.SHOT_SHOTGUN, GameEvent.SHOT_RAILGUN -> vibrate(28L, 170)
            GameEvent.HEADSHOT -> vibrate(24L, 150)
            GameEvent.PLAYER_HURT, GameEvent.BOSS_DEFEAT -> vibrate(50L, 220)
            GameEvent.DASH -> vibrate(16L, 110)
            GameEvent.CRATE_PICKUP, GameEvent.WAVE_CLEAR -> vibrate(20L, 100)
            GameEvent.GAME_OVER -> {
                persistRecords()
                vibrate(90L, 240)
            }
            else -> Unit
        }
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        try {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {
            // Ignore restricted vibrator calls
        }
    }

    override fun onCleared() {
        persistRecords()
        soundEngine.release()
        super.onCleared()
    }
}
