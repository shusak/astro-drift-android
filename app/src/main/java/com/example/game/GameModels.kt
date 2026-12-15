package com.example.game

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldRepair
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightWhite
import com.example.ui.theme.VioletChrono
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val MAX_POWERUP_QUEUE = 3

enum class AsteroidSize(
    val radiusNorm: Float,
    val speedMultiplier: Float,
    val damage: Int,
    val dodgeScore: Int,
    val vertexCount: Int
) {
    SMALL(
        radiusNorm = 0.036f,
        speedMultiplier = 1.68f,
        damage = 25,
        dodgeScore = 20,
        vertexCount = 8
    ),
    MEDIUM(
        radiusNorm = 0.066f,
        speedMultiplier = 1.0f,
        damage = 50,
        dodgeScore = 35,
        vertexCount = 12
    ),
    LARGE(
        radiusNorm = 0.108f,
        speedMultiplier = 0.56f,
        damage = 100,
        dodgeScore = 65,
        vertexCount = 15
    )
}

enum class PowerUpType(
    val shortLabel: String,
    val accentColor: Color
) {
    AEGIS_SHIELD("SHIELD", ElectricCyan),
    NANO_REPAIR("REPAIR", EmeraldRepair),
    CHRONO_SLOW("CHRONO", VioletChrono),
    NOVA_PULSE("NOVA", SolarAmber)
}

data class AsteroidCrater(
    val relX: Float,
    val relY: Float,
    val relRadius: Float,
    val shade: Float
)

data class AsteroidEntity(
    val id: Long,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val rotationDeg: Float,
    val angularVelocity: Float,
    val size: AsteroidSize,
    val powerUpType: PowerUpType? = null,
    val vertexOffsets: List<Float> = emptyList(),
    val craters: List<AsteroidCrater> = emptyList()
) {
    val isPowerUpCarrier: Boolean get() = powerUpType != null
}

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val life: Float,
    val maxLife: Float,
    val color: Color,
    val streak: Boolean = false
)

data class ShockwaveRing(
    val x: Float,
    val y: Float,
    val startRadius: Float,
    val endRadius: Float,
    val life: Float,
    val maxLife: Float,
    val color: Color
)

data class FloatingCallout(
    val id: Long,
    val text: String,
    val x: Float,
    val y: Float,
    val color: Color,
    val life: Float,
    val maxLife: Float
)

data class StarDot(
    val x: Float,
    val y: Float,
    val speed: Float,
    val radiusPx: Float,
    val alpha: Float,
    val color: Color,
    val hasFlare: Boolean,
    val twinkleOffset: Float
)

data class SectorAtmosphere(
    val primaryNebula: Color,
    val secondaryNebula: Color,
    val auroraGlow: Color,
    val voidWash: Color,
    val starTint: Color,
    val cloudAnchorX: Float,
    val cloudAnchorY: Float,
    val bandTiltDeg: Float
) {
    companion object {
        private val presets = listOf(
            // Sector 1: Orbital Debris - Deep Sapphire & Electric Cyan
            SectorAtmosphere(
                primaryNebula = Color(0xFF1D4ED8),
                secondaryNebula = Color(0xFF0E7490),
                auroraGlow = CyanGlow,
                voidWash = Color(0xFF040B1C),
                starTint = Color(0xFFBAE6FD),
                cloudAnchorX = 0.24f,
                cloudAnchorY = 0.28f,
                bandTiltDeg = -22f
            ),
            // Sector 2: Kuiper Belt - Glacial Teal & Emerald Ice
            SectorAtmosphere(
                primaryNebula = Color(0xFF0F766E),
                secondaryNebula = Color(0xFF1E3A8A),
                auroraGlow = EmeraldRepair,
                voidWash = Color(0xFF031518),
                starTint = Color(0xFFA7F3D0),
                cloudAnchorX = 0.76f,
                cloudAnchorY = 0.34f,
                bandTiltDeg = 18f
            ),
            // Sector 3: Iron Storm - Molten Bronze & Crimson Ember
            SectorAtmosphere(
                primaryNebula = Color(0xFF9A3412),
                secondaryNebula = Color(0xFF7F1D1D),
                auroraGlow = SolarAmber,
                voidWash = Color(0xFF16080A),
                starTint = Color(0xFFFDE68A),
                cloudAnchorX = 0.32f,
                cloudAnchorY = 0.48f,
                bandTiltDeg = -34f
            ),
            // Sector 4: Nebula Rift - Royal Violet & Magenta Plasma
            SectorAtmosphere(
                primaryNebula = Color(0xFF6D28D9),
                secondaryNebula = Color(0xFF9D174D),
                auroraGlow = VioletChrono,
                voidWash = Color(0xFF12071F),
                starTint = Color(0xFFE9D5FF),
                cloudAnchorX = 0.68f,
                cloudAnchorY = 0.26f,
                bandTiltDeg = 28f
            ),
            // Sector 5: Magnetar Surge - Solar Gold & Cobalt Arc
            SectorAtmosphere(
                primaryNebula = Color(0xFFB45309),
                secondaryNebula = Color(0xFF1E40AF),
                auroraGlow = AmberGlow,
                voidWash = Color(0xFF130D06),
                starTint = Color(0xFFFEF08A),
                cloudAnchorX = 0.45f,
                cloudAnchorY = 0.38f,
                bandTiltDeg = -14f
            ),
            // Sector 6+: Deep Void - Abyssal Indigo & Stellar Rose
            SectorAtmosphere(
                primaryNebula = Color(0xFF312E81),
                secondaryNebula = Color(0xFF86198F),
                auroraGlow = ElectricCyan,
                voidWash = Color(0xFF090517),
                starTint = StarlightWhite,
                cloudAnchorX = 0.60f,
                cloudAnchorY = 0.44f,
                bandTiltDeg = 36f
            )
        )

        fun baseForLevel(level: Int): SectorAtmosphere {
            val idx = ((level - 1).coerceAtLeast(0)) % presets.size
            return presets[idx]
        }

        fun blendedFor(level: Int, sectorProgress: Float, pulsePhase: Float): SectorAtmosphere {
            val current = baseForLevel(level)
            val next = baseForLevel(level + 1)
            val rawT = sectorProgress.coerceIn(0f, 1f)
            // Smooth ease-in-out curve across the sector so it slowly morphs toward the next sector
            val smoothT = rawT * rawT * (3f - 2f * rawT)
            val driftX = 0.06f * sin(pulsePhase * 0.25f)
            val driftY = 0.05f * cos(pulsePhase * 0.19f)

            return SectorAtmosphere(
                primaryNebula = lerp(current.primaryNebula, next.primaryNebula, smoothT),
                secondaryNebula = lerp(current.secondaryNebula, next.secondaryNebula, smoothT),
                auroraGlow = lerp(current.auroraGlow, next.auroraGlow, smoothT),
                voidWash = lerp(current.voidWash, next.voidWash, smoothT),
                starTint = lerp(current.starTint, next.starTint, smoothT),
                cloudAnchorX = (current.cloudAnchorX + (next.cloudAnchorX - current.cloudAnchorX) * smoothT + driftX)
                    .coerceIn(0.1f, 0.9f),
                cloudAnchorY = (current.cloudAnchorY + (next.cloudAnchorY - current.cloudAnchorY) * smoothT + driftY)
                    .coerceIn(0.12f, 0.85f),
                bandTiltDeg = current.bandTiltDeg + (next.bandTiltDeg - current.bandTiltDeg) * smoothT +
                    sin(rawT * PI.toFloat()) * 6f
            )
        }
    }
}

data class SectorInfo(
    val level: Int,
    val title: String,
    val durationSec: Float,
    val baseSpeed: Float,
    val spawnIntervalSec: Float,
    val largeChance: Float,
    val mediumChance: Float
) {
    companion object {
        fun forLevel(level: Int): SectorInfo {
            val title = when (level) {
                1 -> "ORBITAL DEBRIS"
                2 -> "KUIPER BELT"
                3 -> "IRON STORM"
                4 -> "NEBULA RIFT"
                5 -> "MAGNETAR SURGE"
                else -> "DEEP VOID $level"
            }
            val duration = (22f + (level - 1) * 2.5f).coerceAtMost(35f)
            val baseSpeed = (0.38f + (level - 1) * 0.055f).coerceAtMost(0.82f)
            val spawnInterval = (0.86f - (level - 1) * 0.075f).coerceAtLeast(0.34f)
            val largeChance = (0.12f + (level - 1) * 0.03f).coerceAtMost(0.30f)
            val mediumChance = (0.34f + (level - 1) * 0.02f).coerceAtMost(0.42f)
            return SectorInfo(
                level = level,
                title = title,
                durationSec = duration,
                baseSpeed = baseSpeed,
                spawnIntervalSec = spawnInterval,
                largeChance = largeChance,
                mediumChance = mediumChance
            )
        }
    }
}

enum class GamePhase {
    RUNNING,
    PAUSED,
    GAME_OVER
}

data class GameSnapshot(
    val phase: GamePhase = GamePhase.RUNNING,
    val worldHeight: Float = 1.78f,
    val shipX: Float = 0.5f,
    val shipY: Float = 1.56f,
    val shipRadius: Float = 0.046f,
    val shipBankDeg: Float = 0f,
    val shipThrustBoost: Float = 0f,
    val lives: Int = 3,
    val maxLives: Int = 3,
    val hull: Int = 100,
    val score: Long = 0L,
    val level: Int = 1,
    val sectorTitle: String = "ORBITAL DEBRIS",
    val sectorProgress: Float = 0f,
    val asteroidsDodged: Int = 0,
    val powerUpsCaptured: Int = 0,
    val heldPowerUps: List<PowerUpType> = emptyList(),
    val shieldActive: Boolean = false,
    val chronoRemainingSec: Float = 0f,
    val invulnerableSec: Float = 0f,
    val damageFlashAlpha: Float = 0f,
    val screenShake: Float = 0f,
    val novaWaveRadius: Float = -1f,
    val sectorBannerText: String? = null,
    val sectorBannerTimer: Float = 0f,
    val asteroids: List<AsteroidEntity> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val shockwaves: List<ShockwaveRing> = emptyList(),
    val callouts: List<FloatingCallout> = emptyList(),
    val stars: List<StarDot> = emptyList()
)
