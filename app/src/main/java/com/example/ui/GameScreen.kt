package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.PilotSessionController
import com.example.data.UiState
import com.example.game.GameCanvas
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.GameSnapshot
import com.example.game.MAX_POWERUP_QUEUE
import com.example.game.PowerUpType
import com.example.game.SectorAtmosphere
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldRepair
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.OnCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightWhite
import com.example.ui.theme.TelemetryMuted
import com.example.ui.theme.VioletChrono
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.isActive

@Composable
fun GameScreen(
    viewModel: PilotSessionController,
    onExitToHangar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val isSavingRun by viewModel.isSavingRun.collectAsStateWithLifecycle()
    val previousBest = (profileState as? UiState.Success)?.data?.highScore ?: 0L

    val haptics = LocalHapticFeedback.current
    val engine = remember { GameEngine() }
    var sessionKey by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf(engine.step(0f)) }
    var pulsePhase by remember { mutableFloatStateOf(0f) }
    var recordedSessionKey by remember { mutableIntStateOf(-1) }
    var showSwipeHint by remember { mutableStateOf(true) }

    BackHandler {
        when (snapshot.phase) {
            GamePhase.RUNNING -> engine.setPaused(true)
            GamePhase.PAUSED, GamePhase.GAME_OVER -> onExitToHangar()
        }
    }

    // 60fps Game Loop
    LaunchedEffect(sessionKey) {
        engine.reset()
        snapshot = engine.step(0f)
        showSwipeHint = true
        var lastNanos = 0L
        var prevLives = 3
        var prevHull = 100
        var prevCaptured = 0

        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos
                pulsePhase += dt

                val next = engine.step(dt)
                if (next.lives < prevLives || next.hull < prevHull) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                } else if (next.powerUpsCaptured > prevCaptured) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                prevLives = next.lives
                prevHull = next.hull
                prevCaptured = next.powerUpsCaptured

                snapshot = next
            }
        }
    }

    // Save telemetry once when game over occurs
    LaunchedEffect(snapshot.phase, sessionKey) {
        if (snapshot.phase == GamePhase.GAME_OVER && recordedSessionKey != sessionKey) {
            recordedSessionKey = sessionKey
            viewModel.recordMissionResult(
                score = snapshot.score,
                levelReached = snapshot.level,
                asteroidsDodged = snapshot.asteroidsDodged,
                powerUpsCaptured = snapshot.powerUpsCaptured
            )
        }
    }

    val sectorAtmosphere = remember(snapshot.level, snapshot.sectorProgress, pulsePhase) {
        SectorAtmosphere.blendedFor(
            level = snapshot.level,
            sectorProgress = snapshot.sectorProgress,
            pulsePhase = pulsePhase
        )
    }
    val sectorPhaseAngle = ((snapshot.level - 1) + snapshot.sectorProgress) * 0.85f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_galaxy_cosmos_1797295928712),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.9f,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val zoom = 1.14f + 0.04f * kotlin.math.sin(sectorPhaseAngle)
                    scaleX = zoom
                    scaleY = zoom
                    translationX = kotlin.math.sin(sectorPhaseAngle * 0.7f) * 28f
                    translationY = kotlin.math.cos(sectorPhaseAngle * 0.5f) * 24f
                }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            sectorAtmosphere.voidWash.copy(alpha = 0.56f),
                            sectorAtmosphere.primaryNebula.copy(alpha = 0.22f),
                            sectorAtmosphere.secondaryNebula.copy(alpha = 0.26f),
                            sectorAtmosphere.voidWash.copy(alpha = 0.52f)
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Dedicated Playfield above the Power-Up Dock (prevents any overlap with ship)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                ) {
                    val density = LocalDensity.current
                    val widthPx = with(density) { maxWidth.toPx() }
                    val heightPx = with(density) { maxHeight.toPx() }

                    LaunchedEffect(widthPx, heightPx) {
                        if (widthPx > 0f && heightPx > 0f) {
                            engine.setWorldHeight(heightPx / widthPx)
                        }
                    }

                    // Interactive Playfield Canvas + Swipe Steering + Double-Tap Power-Up
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(widthPx) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    if (widthPx > 0f) {
                                        showSwipeHint = false
                                        engine.moveShipByNormalizedDelta(dragAmount / widthPx)
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (engine.activateHeldPowerUp()) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    }
                                )
                            }
                    ) {
                        GameCanvas(
                            snapshot = snapshot,
                            pulsePhase = pulsePhase,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Top HUD
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Lives & Hull Card
                            Surface(
                                color = HudSurface.copy(alpha = 0.84f),
                                border = BorderStroke(1.dp, HudBorder),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    val livesDesc = stringResource(R.string.hud_lives_desc, snapshot.lives)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.semantics { contentDescription = livesDesc }
                                    ) {
                                        repeat(snapshot.maxLives) { idx ->
                                            val alive = idx < snapshot.lives
                                            Icon(
                                                imageVector = if (alive) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = null,
                                                tint = if (alive) CrimsonAlert else TelemetryMuted.copy(alpha = 0.45f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.hud_hull, snapshot.hull),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (snapshot.hull <= 25) CrimsonAlert else StarlightWhite
                                        )
                                    }

                                    val hullColor = when {
                                        snapshot.hull > 50 -> EmeraldRepair
                                        snapshot.hull > 25 -> SolarAmber
                                        else -> CrimsonAlert
                                    }
                                    LinearProgressIndicator(
                                        progress = { (snapshot.hull / 100f).coerceIn(0f, 1f) },
                                        color = hullColor,
                                        trackColor = HudSurfaceElevated,
                                        modifier = Modifier
                                            .width(124.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }

                            // Score & Sector Pill + Pause
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = HudSurface.copy(alpha = 0.84f),
                                    border = BorderStroke(1.dp, HudBorder),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "${snapshot.score}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = AmberGlow
                                        )
                                        Text(
                                            text = stringResource(R.string.hud_sector, snapshot.level),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanGlow
                                        )
                                    }
                                }

                                Surface(
                                    color = HudSurface.copy(alpha = 0.84f),
                                    border = BorderStroke(1.dp, HudBorder),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    IconButton(
                                        onClick = { engine.setPaused(snapshot.phase == GamePhase.RUNNING) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("pause_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Pause,
                                            contentDescription = stringResource(R.string.pause_game),
                                            tint = StarlightWhite
                                        )
                                    }
                                }
                            }
                        }

                        // Sector Wave Progress Bar
                        LinearProgressIndicator(
                            progress = { snapshot.sectorProgress },
                            color = ElectricCyan,
                            trackColor = HudSurface.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )

                        // Sector Transition Banner (stacked cleanly below HUD, clear of ship)
                        AnimatedVisibility(
                            visible = snapshot.sectorBannerText != null && snapshot.phase == GamePhase.RUNNING,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(top = 6.dp)
                        ) {
                            Surface(
                                color = HudSurface.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text(
                                    text = snapshot.sectorBannerText.orEmpty(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CyanGlow,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Swipe Controls Hint on Mission Start (stacked cleanly in upper arena)
                        AnimatedVisibility(
                            visible = showSwipeHint && snapshot.phase == GamePhase.RUNNING,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(top = 4.dp)
                        ) {
                            Surface(
                                color = HudSurface.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, HudBorder),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text(
                                    text = stringResource(R.string.swipe_hint),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StarlightWhite,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Dedicated Bottom Cockpit Dock (3-Slot Power-Up Queue + Active Buffs, never overlaps ship)
                Surface(
                    color = HudSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, HudBorder),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        PowerUpQueueDock(
                            heldPowerUps = snapshot.heldPowerUps,
                            shieldActive = snapshot.shieldActive,
                            chronoSec = snapshot.chronoRemainingSec,
                            onActivateSlot = { slotIndex ->
                                if (engine.activateHeldPowerUp(slotIndex)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                        )
                    }
                }
            }

            // Pause Overlay
            if (snapshot.phase == GamePhase.PAUSED) {
                PauseOverlay(
                    onResume = { engine.setPaused(false) },
                    onRestart = { sessionKey += 1 },
                    onExitToHangar = onExitToHangar
                )
            }

            // Game Over Debrief Overlay
            if (snapshot.phase == GamePhase.GAME_OVER) {
                GameOverOverlay(
                    snapshot = snapshot,
                    isNewRecord = snapshot.score > previousBest && snapshot.score > 0L,
                    isSavingRun = isSavingRun,
                    onPlayAgain = { sessionKey += 1 },
                    onExitToHangar = onExitToHangar
                )
            }
        }
    }
}

@Composable
private fun PowerUpQueueDock(
    heldPowerUps: List<PowerUpType>,
    shieldActive: Boolean,
    chronoSec: Float,
    onActivateSlot: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact Queue Header + Active Buff Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.powerup_bay_header, heldPowerUps.size),
                style = MaterialTheme.typography.labelSmall,
                color = if (heldPowerUps.isNotEmpty()) CyanGlow else TelemetryMuted
            )

            if (shieldActive || chronoSec > 0f) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (shieldActive) {
                        Surface(
                            color = ElectricCyan.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, ElectricCyan),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = stringResource(R.string.powerup_shield_name),
                                    tint = CyanGlow,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = PowerUpType.AEGIS_SHIELD.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow
                                )
                            }
                        }
                    }
                    if (chronoSec > 0f) {
                        Surface(
                            color = VioletChrono.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, VioletChrono),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "${chronoSec.toInt() + 1}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = StarlightWhite,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.powerup_bay_capture_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetryMuted.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 3 Interactive Power-Up Queue Slots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(MAX_POWERUP_QUEUE) { slotIndex ->
                val powerUp = heldPowerUps.getOrNull(slotIndex)
                PowerUpQueueSlotCard(
                    slotIndex = slotIndex,
                    powerUp = powerUp,
                    onClick = { onActivateSlot(slotIndex) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PowerUpQueueSlotCard(
    slotIndex: Int,
    powerUp: PowerUpType?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = powerUp?.accentColor ?: HudBorder
    val icon = when (powerUp) {
        PowerUpType.AEGIS_SHIELD -> Icons.Rounded.Shield
        PowerUpType.NANO_REPAIR -> Icons.Rounded.Favorite
        PowerUpType.CHRONO_SLOW -> Icons.Rounded.HourglassBottom
        PowerUpType.NOVA_PULSE -> Icons.Rounded.Bolt
        null -> Icons.Rounded.AutoAwesome
    }
    val slotDesc = stringResource(R.string.powerup_slot_desc, slotIndex + 1)

    Surface(
        onClick = onClick,
        enabled = powerUp != null,
        color = if (powerUp != null) {
            accent.copy(alpha = 0.22f)
        } else {
            HudSurfaceElevated.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = if (powerUp != null) 1.5.dp else 1.dp,
            color = if (powerUp != null) accent else HudBorder.copy(alpha = 0.65f)
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics { contentDescription = slotDesc }
            .testTag("powerup_slot_$slotIndex")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "0${slotIndex + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (powerUp != null) accent else TelemetryMuted.copy(alpha = 0.6f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (powerUp != null) accent else TelemetryMuted.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = powerUp?.shortLabel ?: stringResource(R.string.powerup_bay_empty),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (powerUp != null) FontWeight.Bold else FontWeight.Medium,
                color = if (powerUp != null) StarlightWhite else TelemetryMuted.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (powerUp != null) {
                    stringResource(R.string.powerup_bay_tap_to_use)
                } else {
                    "---"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (powerUp != null) accent else TelemetryMuted.copy(alpha = 0.4f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExitToHangar: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HudSurface),
            border = BorderStroke(1.dp, HudBorder),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
                .widthIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.paused_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = StarlightWhite
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = OnCyan),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("resume_button")
                ) {
                    Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.resume_game),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onRestart,
                    border = BorderStroke(1.dp, HudBorder),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Replay, contentDescription = null, tint = StarlightWhite)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.play_again),
                        style = MaterialTheme.typography.titleMedium,
                        color = StarlightWhite
                    )
                }

                OutlinedButton(
                    onClick = onExitToHangar,
                    border = BorderStroke(1.dp, HudBorder),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("return_hangar_button")
                ) {
                    Text(
                        text = stringResource(R.string.abort_to_hangar),
                        style = MaterialTheme.typography.labelLarge,
                        color = TelemetryMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    snapshot: GameSnapshot,
    isNewRecord: Boolean,
    isSavingRun: Boolean,
    onPlayAgain: () -> Unit,
    onExitToHangar: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.84f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HudSurface),
            border = BorderStroke(1.dp, if (isNewRecord) SolarAmber else CrimsonAlert.copy(alpha = 0.7f)),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
                .widthIn(max = 400.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isNewRecord) {
                    Surface(
                        color = SolarAmber.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, SolarAmber),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = stringResource(R.string.game_over_new_record),
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberGlow,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.game_over_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = CrimsonAlert,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "${snapshot.score} PTS",
                    style = MaterialTheme.typography.displayLarge,
                    color = AmberGlow
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    DebriefMetric(label = "SECTOR", value = "S${snapshot.level}")
                    DebriefMetric(label = "DODGED", value = "${snapshot.asteroidsDodged}")
                    DebriefMetric(label = "CAPTURED", value = "${snapshot.powerUpsCaptured}")
                }

                if (isSavingRun) {
                    Text(
                        text = stringResource(R.string.saving_telemetry),
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = OnCyan),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("play_again_button")
                ) {
                    Icon(imageVector = Icons.Rounded.Replay, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.play_again),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onExitToHangar,
                    border = BorderStroke(1.dp, HudBorder),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("return_hangar_button")
                ) {
                    Text(
                        text = stringResource(R.string.abort_to_hangar),
                        style = MaterialTheme.typography.labelLarge,
                        color = StarlightWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun DebriefMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TelemetryMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = StarlightWhite
        )
    }
}
