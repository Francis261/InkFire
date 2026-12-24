package com.example

import com.example.game.AimMode
import com.example.game.EnemyState
import com.example.game.EnemyType
import com.example.game.GameEngine
import com.example.game.GameEvent
import com.example.game.GamePhase
import com.example.game.PlayerInput
import com.example.game.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun startGame_transitionsToPlayingAndSpawnsWave() {
        val events = mutableListOf<GameEvent>()
        val engine = GameEngine(random = Random(1), onEvent = events::add)

        assertEquals(GamePhase.MENU, engine.phase)
        engine.startNewGame()
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(1, engine.wave)
        assertEquals(100, engine.player.hp.toInt())

        // Advance simulation enough for initial spawn
        repeat(40) { engine.step(1f / 60f) }
        assertTrue("Expected wave enemies to spawn", engine.enemies.isNotEmpty())
    }

    @Test
    fun moveAndJump_updatesPlayerCoordinates() {
        val engine = GameEngine(random = Random(2))
        engine.startNewGame()
        val startX = engine.player.x
        val startY = engine.player.y

        engine.updateInput(PlayerInput(moveX = 1f))
        engine.requestJump()
        repeat(20) { engine.step(1f / 60f) }

        assertTrue("Player should move right", engine.player.x > startX + 30f)
        assertTrue("Player should rise during jump", engine.player.y < startY - 30f)
    }

    @Test
    fun pauseAndResume_freezesSimulation() {
        val engine = GameEngine(random = Random(3))
        engine.startNewGame()
        engine.updateInput(PlayerInput(moveX = 1f))
        engine.setPaused(true)
        val pausedX = engine.player.x

        repeat(20) { engine.step(1f / 60f) }
        assertEquals(pausedX, engine.player.x, 0.001f)

        engine.setPaused(false)
        repeat(15) { engine.step(1f / 60f) }
        assertTrue(engine.player.x > pausedX)
    }

    @Test
    fun weaponSelectionAndFiring_consumesAmmoAndFiresRailBeam() {
        val events = mutableListOf<GameEvent>()
        val engine = GameEngine(random = Random(4), onEvent = events::add)
        engine.startNewGame()
        engine.aimMode = AimMode.MANUAL

        engine.selectWeapon(WeaponType.RAILGUN)
        assertEquals(WeaponType.RAILGUN, engine.player.activeWeapon)
        val ammoBefore = engine.player.ammo[WeaponType.RAILGUN] ?: 0

        engine.aimAndShootAtWorldPoint(engine.player.x + 300f, engine.player.y - 46f)
        engine.step(1f / 60f)

        assertEquals(ammoBefore - 1, engine.player.ammo[WeaponType.RAILGUN])
        assertTrue(events.contains(GameEvent.SHOT_RAILGUN))
        assertTrue(engine.railBeams.isNotEmpty())
    }

    @Test
    fun dash_grantsHorizontalBurstAndStartsCooldown() {
        val events = mutableListOf<GameEvent>()
        val engine = GameEngine(random = Random(5), onEvent = events::add)
        engine.startNewGame()
        val startX = engine.player.x

        engine.requestDash()
        repeat(8) { engine.step(1f / 60f) }

        assertTrue(events.contains(GameEvent.DASH))
        assertTrue(engine.player.x > startX + 50f)
        assertTrue(engine.player.dashCooldown > 0f)
    }

    @Test
    fun railgunHeadshot_triggersCriticalAndScore() {
        val events = mutableListOf<GameEvent>()
        val engine = GameEngine(random = Random(6), onEvent = events::add)
        engine.startNewGame()
        engine.aimMode = AimMode.MANUAL

        val target = EnemyState(id = 999, type = EnemyType.TROOPER, x = engine.player.x + 220f, y = engine.player.y, hp = 50f)
        engine.enemies.add(target)

        engine.selectWeapon(WeaponType.RAILGUN)
        val headY = target.y - 54f * target.type.scale
        engine.aimAndShootAtWorldPoint(target.x, headY)
        engine.step(1f / 60f)

        assertTrue("Expected headshot event", events.contains(GameEvent.HEADSHOT))
        assertTrue("Expected score increase", engine.score > 0)
        assertEquals(1, engine.headshots)
    }
}
