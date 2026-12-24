package com.example.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.GamePhase
import com.example.game.WeaponType
import com.example.ui.theme.ArenaThemeMode
import com.example.ui.theme.LocalArenaPalette

@Composable
fun InkfireApp(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArenaPalette.current
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    val focusRequester = remember { FocusRequester() }

    // Hardware keyboard state for optional desktop / emulator keyboard play
    var keyLeft by remember { mutableStateOf(false) }
    var keyRight by remember { mutableStateOf(false) }

    // Back button pauses during play or closes pause overlay
    BackHandler(enabled = hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.PAUSED) {
        when (hud.phase) {
            GamePhase.PLAYING -> viewModel.pauseGame()
            GamePhase.PAUSED -> viewModel.resumeGame()
            else -> Unit
        }
    }

    // Auto-pause cleanly when app goes to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.pauseGame()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 60/120fps frame loop driven by Choreographer via withFrameNanos
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    viewModel.stepFrame(dt)
                }
                lastNanos = nowNanos
            }
        }
    }

    LaunchedEffect(hud.phase) {
        if (hud.phase == GamePhase.PLAYING) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (hud.phase != GamePhase.PLAYING) return@onPreviewKeyEvent false
                val isDown = event.type == KeyEventType.KeyDown
                val isUp = event.type == KeyEventType.KeyUp
                if (!isDown && !isUp) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.A, Key.DirectionLeft -> {
                        keyLeft = isDown
                        viewModel.onMoveVector((if (keyRight) 1f else 0f) - (if (keyLeft) 1f else 0f), 0f)
                        true
                    }
                    Key.D, Key.DirectionRight -> {
                        keyRight = isDown
                        viewModel.onMoveVector((if (keyRight) 1f else 0f) - (if (keyLeft) 1f else 0f), 0f)
                        true
                    }
                    Key.W, Key.DirectionUp, Key.Spacebar -> {
                        if (isDown) viewModel.onJump()
                        true
                    }
                    Key.S, Key.DirectionDown -> {
                        if (isDown) viewModel.onDropThrough()
                        true
                    }
                    Key.ShiftLeft, Key.ShiftRight -> {
                        if (isDown) viewModel.onDash()
                        true
                    }
                    Key.F, Key.Enter -> {
                        viewModel.onFirePressed(isDown)
                        true
                    }
                    Key.One -> { if (isDown) viewModel.onSelectWeapon(WeaponType.PISTOL); true }
                    Key.Two -> { if (isDown) viewModel.onSelectWeapon(WeaponType.SMG); true }
                    Key.Three -> { if (isDown) viewModel.onSelectWeapon(WeaponType.SHOTGUN); true }
                    Key.Four -> { if (isDown) viewModel.onSelectWeapon(WeaponType.RAILGUN); true }
                    Key.Escape -> { if (isDown) viewModel.pauseGame(); true }
                    else -> false
                }
            },
    ) {
        // Generated skyline background matching Noir vs Paper aesthetic
        val backdropRes = if (themeMode == ArenaThemeMode.NOIR) {
            R.drawable.img_arena_skyline_1798079148121
        } else {
            R.drawable.img_arena_paper_1798079159360
        }
        Image(
            painter = painterResource(id = backdropRes),
            contentDescription = stringResource(R.string.cd_arena_backdrop),
            contentScale = ContentScale.Crop,
            alpha = if (themeMode == ArenaThemeMode.NOIR) 0.72f else 0.78f,
            modifier = Modifier.fillMaxSize(),
        )

        // Latest transform shared between renderer & tap-to-shoot gesture detector
        val latestTransform = remember { arrayOf(ViewportTransform(1f, 0f, 0f)) }

        // Main GPU-accelerated Canvas arena
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hud.phase) {
                    if (hud.phase == GamePhase.PLAYING) {
                        detectTapGestures { offset ->
                            val (wx, wy) = latestTransform[0].screenToWorld(offset.x, offset.y)
                            viewModel.onCanvasTapWorld(wx, wy)
                        }
                    }
                },
        ) {
            // Read frameCounter inside draw lambda so only Canvas redraws each frame
            val tick = viewModel.frameCounter
            if (tick >= 0L) {
                val transform = computeViewportTransform(viewModel.engine, size.width, size.height)
                latestTransform[0] = transform
                drawArenaScene(viewModel.engine, palette, transform)
            }
        }

        // Active game HUD + dual-thumb controls
        if (hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.PAUSED) {
            GameHud(
                hud = hud,
                soundEnabled = soundEnabled,
                onToggleSound = viewModel::toggleSound,
                onPause = viewModel::pauseGame,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        if (hud.phase == GamePhase.PLAYING) {
            GameControlsOverlay(
                activeWeapon = hud.activeWeapon,
                ammoByWeapon = hud.ammoByWeapon,
                dashReadyProgress = hud.dashReadyProgress,
                onMoveChange = viewModel::onMoveVector,
                onAimChange = viewModel::onAimVector,
                onJump = viewModel::onJump,
                onDash = viewModel::onDash,
                onFirePressed = viewModel::onFirePressed,
                onSelectWeapon = viewModel::onSelectWeapon,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // Live-arena Title overlay
        AnimatedVisibility(
            visible = hud.phase == GamePhase.MENU,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            TitleMenuOverlay(
                bestScore = hud.bestScore,
                bestWave = hud.bestWave,
                themeMode = themeMode,
                soundEnabled = soundEnabled,
                aimMode = hud.aimMode,
                onPlay = viewModel::startGame,
                onToggleTheme = viewModel::toggleTheme,
                onToggleSound = viewModel::toggleSound,
                onToggleAim = viewModel::toggleAimMode,
            )
        }

        // Pause settings sheet
        AnimatedVisibility(
            visible = hud.phase == GamePhase.PAUSED,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            PauseOverlay(
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                themeMode = themeMode,
                aimMode = hud.aimMode,
                onResume = viewModel::resumeGame,
                onRestart = viewModel::startGame,
                onQuitMenu = viewModel::returnToMenu,
                onToggleSound = viewModel::toggleSound,
                onToggleHaptics = viewModel::toggleHaptics,
                onToggleTheme = viewModel::toggleTheme,
                onToggleAim = viewModel::toggleAimMode,
            )
        }

        // Game Over stats summary
        AnimatedVisibility(
            visible = hud.phase == GamePhase.GAME_OVER,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            GameOverOverlay(
                hud = hud,
                onRetry = viewModel::startGame,
                onMenu = viewModel::returnToMenu,
            )
        }
    }
}
