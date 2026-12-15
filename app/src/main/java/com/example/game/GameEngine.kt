package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldRepair
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightWhite
import com.example.ui.theme.VioletChrono
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(
    private val random: Random = Random.Default
) {
    private var nextId = 1L
    private var worldHeight = 1.78f
    private var shipX = 0.5f
    private var shipVelocityX = 0f
    private var shipBankDeg = 0f
    private var shipThrustBoost = 0f
    private val shipRadius = 0.046f

    private var lives = 3
    private val maxLives = 3
    private var hull = 100
    private var score = 0L
    private var scoreAccumulator = 0f
    private var level = 1
    private var sectorElapsed = 0f
    private var spawnTimer = 0.45f
    private var powerUpTimer = 5.5f

    private var asteroidsDodged = 0
    private var powerUpsCaptured = 0

    private val heldPowerUps = mutableListOf<PowerUpType>()
    private var shieldActive = false
    private var chronoRemainingSec = 0f
    private var invulnerableSec = 0f
    private var damageFlashAlpha = 0f
    private var screenShake = 0f
    private var novaWaveRadius = -1f
    private var sectorBannerText: String? = "SECTOR 1 • ORBITAL DEBRIS"
    private var sectorBannerTimer = 2.4f
    private var thrusterSpawnAccum = 0f

    private var phase = GamePhase.RUNNING

    private val asteroids = mutableListOf<AsteroidEntity>()
    private val particles = mutableListOf<Particle>()
    private val shockwaves = mutableListOf<ShockwaveRing>()
    private val callouts = mutableListOf<FloatingCallout>()
    private val stars = MutableList(90) { createStar(initial = true) }

    fun reset(newWorldHeight: Float = worldHeight) {
        worldHeight = newWorldHeight.coerceIn(1.1f, 2.8f)
        shipX = 0.5f
        shipVelocityX = 0f
        shipBankDeg = 0f
        shipThrustBoost = 0f
        lives = 3
        hull = 100
        score = 0L
        scoreAccumulator = 0f
        level = 1
        sectorElapsed = 0f
        spawnTimer = 0.45f
        powerUpTimer = 5.5f
        asteroidsDodged = 0
        powerUpsCaptured = 0
        heldPowerUps.clear()
        shieldActive = false
        chronoRemainingSec = 0f
        invulnerableSec = 0f
        damageFlashAlpha = 0f
        screenShake = 0f
        novaWaveRadius = -1f
        sectorBannerText = "SECTOR 1 • ORBITAL DEBRIS"
        sectorBannerTimer = 2.4f
        phase = GamePhase.RUNNING
        asteroids.clear()
        particles.clear()
        shockwaves.clear()
        callouts.clear()
    }

    fun setWorldHeight(heightNorm: Float) {
        val clamped = heightNorm.coerceIn(1.1f, 2.8f)
        if (abs(clamped - worldHeight) > 0.01f) {
            worldHeight = clamped
        }
    }

    fun setPaused(paused: Boolean) {
        if (phase == GamePhase.GAME_OVER) return
        phase = if (paused) GamePhase.PAUSED else GamePhase.RUNNING
    }

    fun moveShipByNormalizedDelta(deltaX: Float) {
        if (phase != GamePhase.RUNNING) return
        val margin = shipRadius + 0.025f
        val previousX = shipX
        shipX = (shipX + deltaX).coerceIn(margin, 1f - margin)
        val actualDelta = shipX - previousX
        shipVelocityX = (actualDelta * 48f).coerceIn(-2.8f, 2.8f)
        shipThrustBoost = (abs(shipVelocityX) / 2.2f).coerceIn(0f, 1f)
    }

    fun activateHeldPowerUp(slotIndex: Int = 0): Boolean {
        if (phase != GamePhase.RUNNING) return false
        if (slotIndex !in heldPowerUps.indices) return false
        val powerUp = heldPowerUps.removeAt(slotIndex)
        applyPowerUp(powerUp)
        return true
    }

    private fun currentShipY(): Float = (worldHeight - 0.145f).coerceAtLeast(0.55f)

    fun step(dtRaw: Float): GameSnapshot {
        val dt = dtRaw.coerceIn(0f, 0.05f)
        val shipY = currentShipY()

        if (phase != GamePhase.RUNNING) {
            return buildSnapshot(shipY)
        }

        val sector = SectorInfo.forLevel(level)

        // Smooth ship banking & velocity decay
        val targetBank = (shipVelocityX * 14f).coerceIn(-26f, 26f)
        shipBankDeg += (targetBank - shipBankDeg) * (dt * 14f).coerceAtMost(1f)
        shipVelocityX *= (1f - dt * 10f).coerceAtLeast(0f)
        shipThrustBoost *= (1f - dt * 6f).coerceAtLeast(0f)

        // Timers
        if (chronoRemainingSec > 0f) chronoRemainingSec = (chronoRemainingSec - dt).coerceAtLeast(0f)
        if (invulnerableSec > 0f) invulnerableSec = (invulnerableSec - dt).coerceAtLeast(0f)
        if (damageFlashAlpha > 0f) damageFlashAlpha = (damageFlashAlpha - dt * 2.2f).coerceAtLeast(0f)
        if (screenShake > 0f) screenShake = (screenShake - dt * 2.8f).coerceAtLeast(0f)
        if (sectorBannerTimer > 0f) {
            sectorBannerTimer = (sectorBannerTimer - dt).coerceAtLeast(0f)
            if (sectorBannerTimer == 0f) sectorBannerText = null
        }

        // Nova Pulse expanding wave
        if (novaWaveRadius >= 0f) {
            novaWaveRadius += dt * 2.3f
            if (novaWaveRadius > worldHeight + 0.45f) {
                novaWaveRadius = -1f
            }
        }

        // Survival score tick
        scoreAccumulator += dt * (18f + level * 6f)
        if (scoreAccumulator >= 1f) {
            val pts = scoreAccumulator.toLong()
            score += pts
            scoreAccumulator -= pts
        }

        // Level progression
        sectorElapsed += dt
        if (sectorElapsed >= sector.durationSec) {
            sectorElapsed -= sector.durationSec
            val bonus = 250L * level
            score += bonus
            level += 1
            val nextSector = SectorInfo.forLevel(level)
            sectorBannerText = "SECTOR ${nextSector.level} • ${nextSector.title}"
            sectorBannerTimer = 2.6f
            addCallout("SECTOR CLEAR +$bonus", shipX, shipY - 0.14f, AmberGlow)
        }

        // Starfield parallax
        val starSpeedFactor = if (chronoRemainingSec > 0f) 0.42f else 1f
        for (i in stars.indices) {
            val s = stars[i]
            val ny = s.y + s.speed * starSpeedFactor * dt
            stars[i] = if (ny > worldHeight + 0.04f) {
                createStar(initial = false)
            } else {
                s.copy(y = ny)
            }
        }

        // Dual ion thruster exhaust sparks
        thrusterSpawnAccum += dt
        if (thrusterSpawnAccum >= 0.022f) {
            thrusterSpawnAccum = 0f
            val thrusterColor = if (chronoRemainingSec > 0f) VioletChrono else ElectricCyan
            val nozzleOffset = shipRadius * 0.34f
            for (side in listOf(-1f, 1f)) {
                particles.add(
                    Particle(
                        x = shipX + side * nozzleOffset + (random.nextFloat() - 0.5f) * 0.008f,
                        y = shipY + shipRadius * 0.88f,
                        vx = (random.nextFloat() - 0.5f) * 0.04f - shipVelocityX * 0.03f,
                        vy = 0.28f + random.nextFloat() * 0.18f + shipThrustBoost * 0.14f,
                        radius = 0.0045f + random.nextFloat() * 0.0035f,
                        life = 0.22f,
                        maxLife = 0.22f,
                        color = if (random.nextFloat() < 0.35f) StarlightWhite else thrusterColor,
                        streak = true
                    )
                )
            }
        }

        // Spawn regular asteroids
        val chronoFactor = if (chronoRemainingSec > 0f) 0.42f else 1f
        spawnTimer -= dt * chronoFactor
        if (spawnTimer <= 0f) {
            spawnHazardAsteroid(sector)
            val jitter = 0.8f + random.nextFloat() * 0.4f
            spawnTimer = sector.spawnIntervalSec * jitter
        }

        // Spawn special power-up crystal asteroid
        powerUpTimer -= dt
        if (powerUpTimer <= 0f) {
            spawnSpecialPowerUpAsteroid(sector)
            powerUpTimer = (7.2f + random.nextFloat() * 3.8f - level * 0.2f).coerceAtLeast(5.0f)
        }

        // Move asteroids & collect collisions without mutating list during iteration
        val capturedCarriers = mutableListOf<AsteroidEntity>()
        val collidedHazards = mutableListOf<AsteroidEntity>()
        val iterator = asteroids.listIterator()
        while (iterator.hasNext()) {
            val a = iterator.next()
            val factor = if (a.isPowerUpCarrier) 0.85f else chronoFactor
            val nx = a.x + a.vx * factor * dt
            val ny = a.y + a.vy * factor * dt
            val nRot = (a.rotationDeg + a.angularVelocity * factor * dt) % 360f

            var nvx = a.vx
            var clampedX = nx
            if (clampedX < a.radius && nvx < 0f) {
                clampedX = a.radius
                nvx = -nvx
            } else if (clampedX > 1f - a.radius && nvx > 0f) {
                clampedX = 1f - a.radius
                nvx = -nvx
            }

            if (ny - a.radius > worldHeight + 0.06f) {
                if (!a.isPowerUpCarrier) {
                    asteroidsDodged += 1
                    score += a.size.dodgeScore
                }
                iterator.remove()
                continue
            }

            val updated = a.copy(
                x = clampedX,
                y = ny,
                vx = nvx,
                rotationDeg = nRot
            )

            val dist = hypot(updated.x - shipX, updated.y - shipY)
            val hitThreshold = shipRadius * 0.82f + updated.radius * (if (updated.isPowerUpCarrier) 1.25f else 0.86f)
            if (dist <= hitThreshold) {
                if (updated.isPowerUpCarrier && updated.powerUpType != null) {
                    capturedCarriers.add(updated)
                    iterator.remove()
                } else if (invulnerableSec <= 0f) {
                    collidedHazards.add(updated)
                    iterator.remove()
                } else {
                    iterator.set(updated)
                }
            } else {
                iterator.set(updated)
            }
        }

        for (carrier in capturedCarriers) {
            handlePowerUpCapture(carrier)
        }
        for (hazard in collidedHazards) {
            if (phase != GamePhase.RUNNING || invulnerableSec > 0f) break
            handleHazardImpact(hazard, shipY)
        }

        // Update particles
        val pIter = particles.listIterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            val rem = p.life - dt
            if (rem <= 0f) {
                pIter.remove()
            } else {
                pIter.set(
                    p.copy(
                        x = p.x + p.vx * dt,
                        y = p.y + p.vy * dt,
                        life = rem
                    )
                )
            }
        }

        // Update shockwave rings
        val sIter = shockwaves.listIterator()
        while (sIter.hasNext()) {
            val sw = sIter.next()
            val rem = sw.life - dt
            if (rem <= 0f) {
                sIter.remove()
            } else {
                sIter.set(sw.copy(life = rem))
            }
        }

        // Update floating callouts
        val cIter = callouts.listIterator()
        while (cIter.hasNext()) {
            val c = cIter.next()
            val rem = c.life - dt
            if (rem <= 0f) {
                cIter.remove()
            } else {
                cIter.set(c.copy(y = c.y - dt * 0.08f, life = rem))
            }
        }

        return buildSnapshot(shipY)
    }

    private fun handlePowerUpCapture(carrier: AsteroidEntity) {
        val capturedType = carrier.powerUpType ?: return
        powerUpsCaptured += 1
        score += 75L

        spawnBurst(carrier.x, carrier.y, capturedType.accentColor, count = 24)
        shockwaves.add(
            ShockwaveRing(
                x = carrier.x,
                y = carrier.y,
                startRadius = carrier.radius * 0.5f,
                endRadius = carrier.radius * 3.0f,
                life = 0.42f,
                maxLife = 0.42f,
                color = capturedType.accentColor
            )
        )

        if (heldPowerUps.size >= MAX_POWERUP_QUEUE) {
            val overflow = heldPowerUps.removeAt(0)
            applyPowerUp(overflow)
        }
        heldPowerUps.add(capturedType)
        addCallout(
            "QUEUED ${capturedType.shortLabel} (${heldPowerUps.size}/$MAX_POWERUP_QUEUE)",
            carrier.x,
            carrier.y,
            capturedType.accentColor
        )
    }

    private fun applyPowerUp(type: PowerUpType) {
        val shipY = currentShipY()
        when (type) {
            PowerUpType.AEGIS_SHIELD -> {
                shieldActive = true
                spawnBurst(shipX, shipY, ElectricCyan, count = 18)
                shockwaves.add(ShockwaveRing(shipX, shipY, 0.03f, 0.16f, 0.35f, 0.35f, CyanGlow))
                addCallout("AEGIS SHIELD ARMED", shipX, shipY - 0.1f, CyanGlow)
            }
            PowerUpType.NANO_REPAIR -> {
                if (hull >= 90 && lives < maxLives) {
                    lives += 1
                    hull = 100
                    addCallout("+1 LIFE RESTORED", shipX, shipY - 0.1f, EmeraldRepair)
                } else {
                    hull = (hull + 50).coerceAtMost(100)
                    addCallout("+50 HULL REPAIRED", shipX, shipY - 0.1f, EmeraldRepair)
                }
                spawnBurst(shipX, shipY, EmeraldRepair, count = 20)
                shockwaves.add(ShockwaveRing(shipX, shipY, 0.03f, 0.18f, 0.38f, 0.38f, EmeraldRepair))
            }
            PowerUpType.CHRONO_SLOW -> {
                chronoRemainingSec = 6.0f
                spawnBurst(shipX, shipY, VioletChrono, count = 20)
                shockwaves.add(ShockwaveRing(shipX, shipY, 0.04f, 0.35f, 0.5f, 0.5f, VioletChrono))
                addCallout("CHRONO SLOW 6s", shipX, shipY - 0.1f, VioletChrono)
            }
            PowerUpType.NOVA_PULSE -> {
                novaWaveRadius = 0.05f
                var shattered = 0
                val iter = asteroids.iterator()
                while (iter.hasNext()) {
                    val a = iter.next()
                    if (!a.isPowerUpCarrier) {
                        spawnBurst(a.x, a.y, SolarAmber, count = 16)
                        shockwaves.add(
                            ShockwaveRing(
                                x = a.x,
                                y = a.y,
                                startRadius = a.radius * 0.4f,
                                endRadius = a.radius * 2.2f,
                                life = 0.32f,
                                maxLife = 0.32f,
                                color = AmberGlow
                            )
                        )
                        shattered += 1
                        asteroidsDodged += 1
                        iter.remove()
                    }
                }
                val bonus = shattered * 50L
                score += bonus
                addCallout("NOVA PULSE +$bonus", shipX, shipY - 0.12f, AmberGlow)
            }
        }
    }

    private fun handleHazardImpact(asteroid: AsteroidEntity, shipY: Float) {
        if (shieldActive) {
            shieldActive = false
            invulnerableSec = 0.6f
            screenShake = 0.35f
            spawnBurst(asteroid.x, asteroid.y, CyanGlow, count = 26)
            shockwaves.add(
                ShockwaveRing(
                    x = shipX,
                    y = shipY,
                    startRadius = shipRadius,
                    endRadius = shipRadius * 3.4f,
                    life = 0.36f,
                    maxLife = 0.36f,
                    color = CyanGlow
                )
            )
            addCallout("SHIELD BLOCKED!", shipX, shipY - 0.09f, CyanGlow)
            return
        }

        val dmg = asteroid.size.damage
        hull -= dmg
        damageFlashAlpha = (0.35f + dmg / 160f).coerceAtMost(0.85f)
        screenShake = when (asteroid.size) {
            AsteroidSize.SMALL -> 0.35f
            AsteroidSize.MEDIUM -> 0.65f
            AsteroidSize.LARGE -> 1.0f
        }
        spawnBurst(asteroid.x, asteroid.y, CrimsonAlert, count = 26)
        shockwaves.add(
            ShockwaveRing(
                x = asteroid.x,
                y = asteroid.y,
                startRadius = asteroid.radius * 0.4f,
                endRadius = asteroid.radius * 2.4f,
                life = 0.34f,
                maxLife = 0.34f,
                color = CrimsonAlert
            )
        )

        if (hull <= 0) {
            lives -= 1
            spawnBurst(shipX, shipY, SolarAmber, count = 36)
            shockwaves.add(
                ShockwaveRing(
                    x = shipX,
                    y = shipY,
                    startRadius = shipRadius * 0.5f,
                    endRadius = shipRadius * 4.5f,
                    life = 0.55f,
                    maxLife = 0.55f,
                    color = SolarAmber
                )
            )
            if (lives <= 0) {
                lives = 0
                hull = 0
                phase = GamePhase.GAME_OVER
                addCallout("HULL DESTROYED", shipX, shipY - 0.09f, CrimsonAlert)
            } else {
                hull = 100
                invulnerableSec = 1.65f
                addCallout("LIFE LOST! ($lives LEFT)", shipX, shipY - 0.09f, CrimsonAlert)
            }
        } else {
            invulnerableSec = 0.45f
            addCallout("-${dmg} HULL", asteroid.x, asteroid.y, CrimsonAlert)
        }
    }

    private fun spawnHazardAsteroid(sector: SectorInfo) {
        val roll = random.nextFloat()
        val size = when {
            roll < sector.largeChance -> AsteroidSize.LARGE
            roll < sector.largeChance + sector.mediumChance -> AsteroidSize.MEDIUM
            else -> AsteroidSize.SMALL
        }
        val radius = size.radiusNorm * (0.94f + random.nextFloat() * 0.12f)
        val x = (radius + 0.02f) + random.nextFloat() * (1f - 2f * (radius + 0.02f))
        val vy = sector.baseSpeed * size.speedMultiplier * (0.92f + random.nextFloat() * 0.18f)
        val driftRange = if (level >= 3) 0.16f else 0.08f
        val vx = (random.nextFloat() - 0.5f) * driftRange

        val craterCount = when (size) {
            AsteroidSize.SMALL -> 2
            AsteroidSize.MEDIUM -> 4
            AsteroidSize.LARGE -> 6
        }
        val craters = List(craterCount) {
            val angle = random.nextFloat() * 2f * PI.toFloat()
            val dist = 0.15f + random.nextFloat() * 0.42f
            AsteroidCrater(
                relX = cos(angle) * dist,
                relY = sin(angle) * dist,
                relRadius = 0.12f + random.nextFloat() * 0.15f,
                shade = 0.45f + random.nextFloat() * 0.45f
            )
        }

        asteroids.add(
            AsteroidEntity(
                id = nextId++,
                x = x,
                y = -radius - 0.04f,
                vx = vx,
                vy = vy,
                radius = radius,
                rotationDeg = random.nextFloat() * 360f,
                angularVelocity = (random.nextFloat() - 0.5f) * (if (size == AsteroidSize.LARGE) 38f else 110f),
                size = size,
                powerUpType = null,
                vertexOffsets = List(size.vertexCount) { 0.78f + random.nextFloat() * 0.30f },
                craters = craters
            )
        )
    }

    private fun spawnSpecialPowerUpAsteroid(sector: SectorInfo) {
        val allTypes = PowerUpType.entries
        val type = allTypes[random.nextInt(allTypes.size)]
        val radius = 0.05f
        val x = (radius + 0.06f) + random.nextFloat() * (1f - 2f * (radius + 0.06f))
        val vy = sector.baseSpeed * 0.85f
        asteroids.add(
            AsteroidEntity(
                id = nextId++,
                x = x,
                y = -radius - 0.05f,
                vx = (random.nextFloat() - 0.5f) * 0.08f,
                vy = vy,
                radius = radius,
                rotationDeg = 0f,
                angularVelocity = 62f,
                size = AsteroidSize.MEDIUM,
                powerUpType = type,
                vertexOffsets = List(6) { 1f }
            )
        )
    }

    private fun spawnBurst(x: Float, y: Float, color: Color, count: Int) {
        repeat(count) { i ->
            val angle = random.nextFloat() * (2f * PI.toFloat())
            val speed = 0.12f + random.nextFloat() * 0.42f
            val life = 0.32f + random.nextFloat() * 0.38f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    radius = 0.004f + random.nextFloat() * 0.007f,
                    life = life,
                    maxLife = life,
                    color = if (i % 4 == 0) StarlightWhite else color,
                    streak = i % 2 == 0
                )
            )
        }
    }

    private fun addCallout(text: String, x: Float, y: Float, color: Color) {
        val maxCalloutY = (worldHeight - 0.25f).coerceAtLeast(0.26f)
        callouts.add(
            FloatingCallout(
                id = nextId++,
                text = text,
                x = x.coerceIn(0.18f, 0.82f),
                y = y.coerceIn(0.22f, maxCalloutY),
                color = color,
                life = 1.05f,
                maxLife = 1.05f
            )
        )
    }

    private fun createStar(initial: Boolean): StarDot {
        val layer = random.nextFloat()
        val paletteRoll = random.nextFloat()
        val sectorStar = SectorAtmosphere.baseForLevel(level).starTint
        val starColor = when {
            paletteRoll < 0.22f -> Color(0xFFBAE6FD) // Ice blue giant
            paletteRoll < 0.36f -> Color(0xFFFDE68A) // Warm gold star
            paletteRoll < 0.48f -> sectorStar // Sector-harmonized starlight
            else -> StarlightWhite
        }
        return StarDot(
            x = random.nextFloat(),
            y = if (initial) random.nextFloat() * worldHeight else -0.02f,
            speed = 0.05f + layer * 0.28f,
            radiusPx = 1.0f + layer * 2.5f,
            alpha = 0.35f + layer * 0.65f,
            color = starColor,
            hasFlare = layer > 0.86f,
            twinkleOffset = random.nextFloat() * 12f
        )
    }

    private fun buildSnapshot(shipY: Float): GameSnapshot {
        val sector = SectorInfo.forLevel(level)
        return GameSnapshot(
            phase = phase,
            worldHeight = worldHeight,
            shipX = shipX,
            shipY = shipY,
            shipRadius = shipRadius,
            shipBankDeg = shipBankDeg,
            shipThrustBoost = shipThrustBoost,
            lives = lives,
            maxLives = maxLives,
            hull = hull,
            score = score,
            level = level,
            sectorTitle = sector.title,
            sectorProgress = (sectorElapsed / sector.durationSec).coerceIn(0f, 1f),
            asteroidsDodged = asteroidsDodged,
            powerUpsCaptured = powerUpsCaptured,
            heldPowerUps = heldPowerUps.toList(),
            shieldActive = shieldActive,
            chronoRemainingSec = chronoRemainingSec,
            invulnerableSec = invulnerableSec,
            damageFlashAlpha = damageFlashAlpha,
            screenShake = screenShake,
            novaWaveRadius = novaWaveRadius,
            sectorBannerText = sectorBannerText,
            sectorBannerTimer = sectorBannerTimer,
            asteroids = asteroids.toList(),
            particles = particles.toList(),
            shockwaves = shockwaves.toList(),
            callouts = callouts.toList(),
            stars = stars.toList()
        )
    }
}
