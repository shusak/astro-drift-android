package com.example

import com.example.game.AsteroidSize
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.MAX_POWERUP_QUEUE
import com.example.game.PowerUpType
import com.example.game.SectorAtmosphere
import com.example.game.SectorInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun asteroidSizesHaveInverseSpeedsAndComparableDamage() {
        assertTrue(AsteroidSize.SMALL.speedMultiplier > AsteroidSize.MEDIUM.speedMultiplier)
        assertTrue(AsteroidSize.MEDIUM.speedMultiplier > AsteroidSize.LARGE.speedMultiplier)

        assertTrue(AsteroidSize.SMALL.damage < AsteroidSize.MEDIUM.damage)
        assertTrue(AsteroidSize.MEDIUM.damage < AsteroidSize.LARGE.damage)
        assertEquals(25, AsteroidSize.SMALL.damage)
        assertEquals(50, AsteroidSize.MEDIUM.damage)
        assertEquals(100, AsteroidSize.LARGE.damage)
    }

    @Test
    fun playerStartsWithThreeLivesAndCannotUsePowerUpBeforeCapture() {
        val engine = GameEngine(Random(42))
        val initial = engine.step(0f)

        assertEquals(3, initial.lives)
        assertEquals(100, initial.hull)
        assertEquals(GamePhase.RUNNING, initial.phase)
        assertTrue(initial.heldPowerUps.isEmpty())
        assertFalse(engine.activateHeldPowerUp())
        assertFalse(engine.activateHeldPowerUp(1))
    }

    @Test
    fun swipeMovesShipWithinScreenBounds() {
        val engine = GameEngine(Random(7))
        val start = engine.step(0f)
        assertEquals(0.5f, start.shipX, 0.001f)

        engine.moveShipByNormalizedDelta(-2.0f)
        val leftClamped = engine.step(0.016f)
        assertTrue(leftClamped.shipX > 0f && leftClamped.shipX < 0.2f)

        engine.moveShipByNormalizedDelta(3.0f)
        val rightClamped = engine.step(0.016f)
        assertTrue(rightClamped.shipX > 0.8f && rightClamped.shipX < 1f)
    }

    @Test
    fun survivalAdvancesThroughLevelsAndGeneratesSpecialPowerUps() {
        val engine = GameEngine(Random(123))
        engine.reset(1.78f)
        val sector1Duration = SectorInfo.forLevel(1).durationSec

        var sawPowerUpCarrier = false
        var latest = engine.step(0f)
        val steps = ((sector1Duration + 2f) / 0.04f).toInt()
        for (i in 0 until steps) {
            latest = engine.step(0.04f)
            if (latest.asteroids.any { it.powerUpType != null }) {
                sawPowerUpCarrier = true
            }
            if (latest.phase == GamePhase.GAME_OVER) break
        }

        assertTrue(sawPowerUpCarrier)
        assertTrue(latest.level >= 2 || latest.lives < 3)
        assertNotNull(PowerUpType.AEGIS_SHIELD)
    }

    @Test
    fun powerUpQueueHoldsUpToThreeAndAllowsPerSlotActivation() {
        val engine = GameEngine(Random(321))
        engine.reset(1.78f)
        var maxObservedQueue = 0

        // Steer towards incoming crystal power-up carriers to build a multi-item queue
        for (frame in 0 until 2600) {
            val snap = engine.step(0.03f)
            if (snap.phase == GamePhase.GAME_OVER) {
                engine.reset(1.78f)
                continue
            }
            if (snap.heldPowerUps.size > maxObservedQueue) {
                maxObservedQueue = snap.heldPowerUps.size
            }
            val carrier = snap.asteroids.firstOrNull { it.isPowerUpCarrier && it.y < snap.shipY }
            if (carrier != null) {
                engine.moveShipByNormalizedDelta((carrier.x - snap.shipX) * 0.45f)
            }
            if (snap.heldPowerUps.size == MAX_POWERUP_QUEUE) {
                // Activate middle slot (index 1) and confirm queue shrinks by 1
                assertTrue(engine.activateHeldPowerUp(1))
                val afterActivate = engine.step(0f)
                assertEquals(MAX_POWERUP_QUEUE - 1, afterActivate.heldPowerUps.size)
                break
            }
        }

        assertTrue(maxObservedQueue in 1..MAX_POWERUP_QUEUE)
    }

    @Test
    fun sectorAtmospheresDifferAndTransformSmoothlyAcrossSector() {
        val sector1Start = SectorAtmosphere.blendedFor(level = 1, sectorProgress = 0f, pulsePhase = 0f)
        val sector1Mid = SectorAtmosphere.blendedFor(level = 1, sectorProgress = 0.5f, pulsePhase = 0f)
        val sector1End = SectorAtmosphere.blendedFor(level = 1, sectorProgress = 1f, pulsePhase = 0f)
        val sector2Start = SectorAtmosphere.blendedFor(level = 2, sectorProgress = 0f, pulsePhase = 0f)

        assertNotEquals(sector1Start.primaryNebula, sector1Mid.primaryNebula)
        assertNotEquals(sector1Start.primaryNebula, sector2Start.primaryNebula)
        // End of sector 1 arrives seamlessly at sector 2's starting palette
        assertEquals(sector2Start.primaryNebula, sector1End.primaryNebula)
        assertEquals(sector2Start.secondaryNebula, sector1End.secondaryNebula)
    }

    @Test
    fun prolongedSimulationWithPowerUpsDoesNotThrowConcurrentModification() {
        val engine = GameEngine(Random(999))
        engine.reset(1.78f)

        for (frame in 0 until 4000) {
            val delta = if ((frame / 30) % 2 == 0) 0.025f else -0.025f
            engine.moveShipByNormalizedDelta(delta)
            val snap = engine.step(0.03f)
            if (snap.phase == GamePhase.GAME_OVER) {
                engine.reset(1.78f)
            }
        }
    }
}
