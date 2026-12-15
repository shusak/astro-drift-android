package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightWhite
import com.example.ui.theme.VioletChrono
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameCanvas(
    snapshot: GameSnapshot,
    pulsePhase: Float,
    modifier: Modifier = Modifier
) {
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(8f, 0f, 2f, android.graphics.Color.BLACK)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Screen shake offset
        val shakeMag = snapshot.screenShake * w * 0.014f
        val shakeX = if (shakeMag > 0.2f) sin(pulsePhase * 42f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.2f) cos(pulsePhase * 37f) * shakeMag else 0f

        translate(left = shakeX, top = shakeY) {
            // 0. Slowly Transforming Sector Nebula & Aurora Veil
            val atmosphere = SectorAtmosphere.blendedFor(
                level = snapshot.level,
                sectorProgress = snapshot.sectorProgress,
                pulsePhase = pulsePhase
            )
            val primaryCenter = Offset(atmosphere.cloudAnchorX * w, atmosphere.cloudAnchorY * h)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        atmosphere.primaryNebula.copy(alpha = 0.30f),
                        atmosphere.primaryNebula.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = primaryCenter,
                    radius = w * 0.82f
                ),
                radius = w * 0.82f,
                center = primaryCenter
            )

            val secondaryCenter = Offset(
                (1f - atmosphere.cloudAnchorX) * w,
                (0.72f - atmosphere.cloudAnchorY * 0.38f) * h
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        atmosphere.secondaryNebula.copy(alpha = 0.26f),
                        atmosphere.auroraGlow.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = secondaryCenter,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = secondaryCenter
            )

            rotate(degrees = atmosphere.bandTiltDeg, pivot = Offset(w * 0.5f, h * 0.45f)) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            atmosphere.auroraGlow.copy(alpha = 0.11f),
                            atmosphere.primaryNebula.copy(alpha = 0.15f),
                            atmosphere.secondaryNebula.copy(alpha = 0.09f),
                            Color.Transparent
                        ),
                        startY = h * 0.15f,
                        endY = h * 0.75f
                    ),
                    topLeft = Offset(-w * 0.35f, h * 0.15f),
                    size = Size(w * 1.7f, h * 0.6f)
                )
            }

            // 1. Multi-layer Parallax Twinkling Starfield + 4-point Diffraction Flares
            for (star in snapshot.stars) {
                val twinkle = 0.72f + 0.28f * sin(pulsePhase * 3.4f + star.twinkleOffset)
                val alpha = (star.alpha * twinkle).coerceIn(0.15f, 1f)
                val center = Offset(star.x * w, star.y * w)
                if (star.hasFlare) {
                    val flareLen = star.radiusPx * 4.4f * twinkle
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(star.color.copy(alpha = alpha * 0.7f), Color.Transparent),
                            center = center,
                            radius = flareLen * 0.9f
                        ),
                        radius = flareLen * 0.9f,
                        center = center
                    )
                    drawLine(
                        color = star.color.copy(alpha = alpha * 0.85f),
                        start = Offset(center.x - flareLen, center.y),
                        end = Offset(center.x + flareLen, center.y),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = star.color.copy(alpha = alpha * 0.85f),
                        start = Offset(center.x, center.y - flareLen),
                        end = Offset(center.x, center.y + flareLen),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = star.color.copy(alpha = alpha),
                    radius = star.radiusPx,
                    center = center
                )
            }

            // 2. Chrono Slow atmospheric time-warp vignette
            if (snapshot.chronoRemainingSec > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            VioletChrono.copy(alpha = 0.28f)
                        ),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = h * 0.7f
                    )
                )
            }

            // 3. Expanding Shockwave Rings
            for (sw in snapshot.shockwaves) {
                val progress = 1f - (sw.life / sw.maxLife).coerceIn(0f, 1f)
                val radPx = (sw.startRadius + (sw.endRadius - sw.startRadius) * progress) * w
                val alpha = (1f - progress).coerceIn(0f, 1f)
                drawCircle(
                    color = sw.color.copy(alpha = alpha * 0.75f),
                    radius = radPx.coerceAtLeast(1f),
                    center = Offset(sw.x * w, sw.y * w),
                    style = Stroke(width = (6f * (1f - progress * 0.6f)).coerceAtLeast(1.5f))
                )
            }

            // 4. Nova Pulse massive shockwave ring
            if (snapshot.novaWaveRadius >= 0f) {
                val cx = snapshot.shipX * w
                val cy = snapshot.shipY * w
                val radPx = snapshot.novaWaveRadius * w
                drawCircle(
                    color = AmberGlow.copy(alpha = 0.85f),
                    radius = radPx,
                    center = Offset(cx, cy),
                    style = Stroke(width = 10f)
                )
                drawCircle(
                    color = SolarAmber.copy(alpha = 0.28f),
                    radius = (radPx * 0.92f).coerceAtLeast(1f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 22f)
                )
            }

            // 5. Asteroids (Sculpted Hazards + Faceted Crystal Power-Ups)
            for (asteroid in snapshot.asteroids) {
                if (asteroid.isPowerUpCarrier && asteroid.powerUpType != null) {
                    drawSpecialPowerUpAsteroid(
                        asteroid = asteroid,
                        powerUpType = asteroid.powerUpType,
                        w = w,
                        pulsePhase = pulsePhase
                    )
                } else {
                    drawHazardAsteroid(asteroid = asteroid, w = w, pulsePhase = pulsePhase)
                }
            }

            // 6. Velocity-Streaked Particles & Sparks
            for (p in snapshot.particles) {
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                val px = p.x * w
                val py = p.y * w
                val rPx = (p.radius * w).coerceAtLeast(2f)
                if (p.streak) {
                    drawLine(
                        color = p.color.copy(alpha = alpha * 0.9f),
                        start = Offset(px, py),
                        end = Offset(px - p.vx * w * 0.032f, py - p.vy * w * 0.032f),
                        strokeWidth = rPx * 1.4f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = p.color.copy(alpha = alpha),
                    radius = rPx,
                    center = Offset(px, py)
                )
            }

            // 7. Sculpted Starfighter
            drawHighCraftStarfighter(
                cx = snapshot.shipX * w,
                cy = snapshot.shipY * w,
                r = snapshot.shipRadius * w,
                bankDeg = snapshot.shipBankDeg,
                thrustBoost = snapshot.shipThrustBoost,
                shieldActive = snapshot.shieldActive,
                invulnerableSec = snapshot.invulnerableSec,
                chronoActive = snapshot.chronoRemainingSec > 0f,
                pulsePhase = pulsePhase
            )

            // 8. Floating Combat Callouts
            for (callout in snapshot.callouts) {
                val alpha = ((callout.life / callout.maxLife) * 1.3f).coerceIn(0f, 1f)
                textPaint.color = callout.color.copy(alpha = alpha).toArgb()
                textPaint.textSize = w * 0.036f
                drawContext.canvas.nativeCanvas.drawText(
                    callout.text,
                    callout.x * w,
                    callout.y * w,
                    textPaint
                )
            }

            // 9. Damage screen vignette flash
            if (snapshot.damageFlashAlpha > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            CrimsonAlert.copy(alpha = snapshot.damageFlashAlpha * 0.65f)
                        ),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = h * 0.65f
                    )
                )
            }
        }
    }
}

private fun DrawScope.drawHazardAsteroid(
    asteroid: AsteroidEntity,
    w: Float,
    pulsePhase: Float
) {
    val cx = asteroid.x * w
    val cy = asteroid.y * w
    val r = asteroid.radius * w
    val offsets = asteroid.vertexOffsets
    val count = offsets.size.coerceAtLeast(6)

    val path = Path()
    for (i in 0 until count) {
        val angle = (i.toFloat() / count) * (2f * PI.toFloat())
        val rad = r * offsets[i % offsets.size]
        val px = cos(angle) * rad
        val py = sin(angle) * rad
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()

    val (litColor, midColor, shadowColor, rimColor) = when (asteroid.size) {
        AsteroidSize.SMALL -> listOf(
            Color(0xFFE2E8F0),
            Color(0xFF64748B),
            Color(0xFF1E293B),
            Color(0xFFF59E0B)
        )
        AsteroidSize.MEDIUM -> listOf(
            Color(0xFF94A3B8),
            Color(0xFF475569),
            Color(0xFF18181B),
            Color(0xFFCBD5E1)
        )
        AsteroidSize.LARGE -> listOf(
            Color(0xFF6B4C4C),
            Color(0xFF311B1D),
            Color(0xFF12090B),
            Color(0xFFEF4444)
        )
    }

    translate(left = cx, top = cy) {
        // Fiery meteoroid wake behind fast Small shards
        if (asteroid.size == AsteroidSize.SMALL) {
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        SolarAmber.copy(alpha = 0.45f),
                        AmberGlow.copy(alpha = 0.85f)
                    ),
                    startY = -r * 3.4f,
                    endY = 0f
                ),
                start = Offset(0f, -r * 3.4f),
                end = Offset(0f, -r * 0.25f),
                strokeWidth = r * 0.72f,
                cap = StrokeCap.Round
            )
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, StarlightWhite.copy(alpha = 0.8f)),
                    startY = -r * 2.0f,
                    endY = 0f
                ),
                start = Offset(0f, -r * 2.0f),
                end = Offset(0f, -r * 0.2f),
                strokeWidth = r * 0.28f,
                cap = StrokeCap.Round
            )
        }

        // Subtle outer drop-halo for high contrast against starry galaxies
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (asteroid.size == AsteroidSize.LARGE) {
                        CrimsonAlert.copy(alpha = 0.34f + 0.1f * sin(pulsePhase * 4f))
                    } else {
                        Color.Black.copy(alpha = 0.55f)
                    },
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = r * 1.55f
            ),
            radius = r * 1.55f,
            center = Offset.Zero
        )

        rotate(degrees = asteroid.rotationDeg, pivot = Offset.Zero) {
            // 3D directional lighting gradient across sculpted body
            drawPath(
                path = path,
                brush = Brush.radialGradient(
                    colors = listOf(litColor, midColor, shadowColor),
                    center = Offset(-r * 0.35f, -r * 0.35f),
                    radius = r * 1.55f
                )
            )

            // Clip craters & ridges inside asteroid silhouette
            clipPath(path) {
                for (crater in asteroid.craters) {
                    val crX = crater.relX * r
                    val crY = crater.relY * r
                    val crR = crater.relRadius * r
                    // Outer sunlit crater lip
                    drawCircle(
                        color = litColor.copy(alpha = 0.28f),
                        radius = crR * 1.12f,
                        center = Offset(crX + crR * 0.14f, crY + crR * 0.14f)
                    )
                    // Deep crater bowl
                    drawCircle(
                        color = Color(0xFF090B12).copy(alpha = crater.shade),
                        radius = crR,
                        center = Offset(crX, crY)
                    )
                }

                // Molten magma veins & glowing core cracks on Large monoliths
                if (asteroid.size == AsteroidSize.LARGE) {
                    val magmaPulse = 0.72f + 0.28f * sin(pulsePhase * 5.5f + asteroid.id)
                    val magmaCore = Color(0xFFFDE047).copy(alpha = magmaPulse)
                    val magmaEdge = Color(0xFFF97316).copy(alpha = 0.9f)

                    val cracks = listOf(
                        Offset(-r * 0.52f, -r * 0.18f) to Offset(r * 0.05f, r * 0.15f),
                        Offset(r * 0.05f, r * 0.15f) to Offset(r * 0.52f, -r * 0.28f),
                        Offset(r * 0.05f, r * 0.15f) to Offset(-r * 0.12f, r * 0.58f),
                        Offset(-r * 0.28f, -r * 0.52f) to Offset(-r * 0.08f, -r * 0.05f)
                    )
                    for ((start, end) in cracks) {
                        drawLine(
                            color = magmaEdge,
                            start = start,
                            end = end,
                            strokeWidth = 7f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = magmaCore,
                            start = start,
                            end = end,
                            strokeWidth = 2.6f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Crisp beveled outer rim
            drawPath(
                path = path,
                color = rimColor.copy(alpha = if (asteroid.size == AsteroidSize.LARGE) 0.9f else 0.65f),
                style = Stroke(
                    width = if (asteroid.size == AsteroidSize.LARGE) 4f else 2.4f,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

private fun DrawScope.drawSpecialPowerUpAsteroid(
    asteroid: AsteroidEntity,
    powerUpType: PowerUpType,
    w: Float,
    pulsePhase: Float
) {
    val cx = asteroid.x * w
    val cy = asteroid.y * w
    val r = asteroid.radius * w
    val accent = powerUpType.accentColor
    val pulse = 1f + 0.12f * sin(pulsePhase * 6.5f)

    translate(left = cx, top = cy) {
        // Dark contrast halo + vibrant energy bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.55f),
                    accent.copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = r * 2.1f * pulse
            ),
            radius = r * 2.1f * pulse,
            center = Offset.Zero
        )

        // Outer rotating segmented capture ring
        rotate(degrees = -pulsePhase * 55f, pivot = Offset.Zero) {
            val arcSize = Size(r * 2.7f * pulse, r * 2.7f * pulse)
            val topLeft = Offset(-arcSize.width / 2f, -arcSize.height / 2f)
            for (seg in 0 until 4) {
                drawArc(
                    color = accent.copy(alpha = 0.88f),
                    startAngle = seg * 90f + 12f,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }
        }

        // Inner faceted 3D crystal shell
        rotate(degrees = asteroid.rotationDeg, pivot = Offset.Zero) {
            val topFacet = Path().apply {
                moveTo(0f, -r)
                lineTo(r * 0.85f, -r * 0.2f)
                lineTo(0f, r * 0.15f)
                lineTo(-r * 0.85f, -r * 0.2f)
                close()
            }
            val leftFacet = Path().apply {
                moveTo(-r * 0.85f, -r * 0.2f)
                lineTo(0f, r * 0.15f)
                lineTo(0f, r)
                lineTo(-r * 0.65f, r * 0.45f)
                close()
            }
            val rightFacet = Path().apply {
                moveTo(r * 0.85f, -r * 0.2f)
                lineTo(r * 0.65f, r * 0.45f)
                lineTo(0f, r)
                lineTo(0f, r * 0.15f)
                close()
            }
            val outline = Path().apply {
                moveTo(0f, -r)
                lineTo(r * 0.85f, -r * 0.2f)
                lineTo(r * 0.65f, r * 0.45f)
                lineTo(0f, r)
                lineTo(-r * 0.65f, r * 0.45f)
                lineTo(-r * 0.85f, -r * 0.2f)
                close()
            }

            drawPath(topFacet, color = accent.copy(alpha = 0.92f))
            drawPath(leftFacet, color = accent.copy(alpha = 0.65f))
            drawPath(rightFacet, color = Color(0xFF0F172A).copy(alpha = 0.85f))
            drawPath(
                outline,
                color = StarlightWhite.copy(alpha = 0.95f),
                style = Stroke(width = 2.6f, join = StrokeJoin.Round)
            )
        }

        // Crisp glowing inner emblem icon
        drawCircle(
            color = Color(0xFF060914).copy(alpha = 0.72f),
            radius = r * 0.46f,
            center = Offset.Zero
        )
        val ir = r * 0.28f
        when (powerUpType) {
            PowerUpType.AEGIS_SHIELD -> {
                val shield = Path().apply {
                    moveTo(0f, -ir)
                    lineTo(ir * 0.9f, -ir * 0.45f)
                    lineTo(ir * 0.7f, ir * 0.55f)
                    lineTo(0f, ir * 1.05f)
                    lineTo(-ir * 0.7f, ir * 0.55f)
                    lineTo(-ir * 0.9f, -ir * 0.45f)
                    close()
                }
                drawPath(shield, color = StarlightWhite, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
            }
            PowerUpType.NANO_REPAIR -> {
                drawLine(StarlightWhite, Offset(0f, -ir), Offset(0f, ir), strokeWidth = 3.6f, cap = StrokeCap.Round)
                drawLine(StarlightWhite, Offset(-ir, 0f), Offset(ir, 0f), strokeWidth = 3.6f, cap = StrokeCap.Round)
            }
            PowerUpType.CHRONO_SLOW -> {
                val hg = Path().apply {
                    moveTo(-ir * 0.75f, -ir * 0.85f)
                    lineTo(ir * 0.75f, -ir * 0.85f)
                    lineTo(-ir * 0.75f, ir * 0.85f)
                    lineTo(ir * 0.75f, ir * 0.85f)
                    close()
                }
                drawPath(hg, color = StarlightWhite, style = Stroke(width = 2.4f, join = StrokeJoin.Round))
            }
            PowerUpType.NOVA_PULSE -> {
                val star = Path().apply {
                    moveTo(0f, -ir * 1.15f)
                    lineTo(ir * 0.32f, -ir * 0.32f)
                    lineTo(ir * 1.15f, 0f)
                    lineTo(ir * 0.32f, ir * 0.32f)
                    lineTo(0f, ir * 1.15f)
                    lineTo(-ir * 0.32f, ir * 0.32f)
                    lineTo(-ir * 1.15f, 0f)
                    lineTo(-ir * 0.32f, -ir * 0.32f)
                    close()
                }
                drawPath(star, color = StarlightWhite)
            }
        }
    }
}

fun DrawScope.drawHighCraftStarfighter(
    cx: Float,
    cy: Float,
    r: Float,
    bankDeg: Float,
    thrustBoost: Float,
    shieldActive: Boolean,
    invulnerableSec: Float,
    chronoActive: Boolean,
    pulsePhase: Float
) {
    if (invulnerableSec > 0f && ((pulsePhase * 18f).toInt() % 2 == 0)) {
        return
    }

    translate(left = cx, top = cy) {
        // Active Aegis Shield rotating hexagonal lattice
        if (shieldActive) {
            val shieldPulse = 1.52f + 0.06f * sin(pulsePhase * 8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        ElectricCyan.copy(alpha = 0.22f),
                        CyanGlow.copy(alpha = 0.58f)
                    ),
                    center = Offset.Zero,
                    radius = r * shieldPulse
                ),
                radius = r * shieldPulse,
                center = Offset.Zero
            )
            rotate(degrees = pulsePhase * 40f, pivot = Offset.Zero) {
                val hex = Path().apply {
                    for (i in 0 until 6) {
                        val a = (i * 60f) * (PI.toFloat() / 180f)
                        val px = cos(a) * r * shieldPulse
                        val py = sin(a) * r * shieldPulse
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(hex, color = CyanGlow.copy(alpha = 0.85f), style = Stroke(width = 3f))
            }
        }

        // Soft contrast halo behind fighter
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                center = Offset.Zero,
                radius = r * 1.55f
            ),
            radius = r * 1.55f,
            center = Offset.Zero
        )

        rotate(degrees = bankDeg, pivot = Offset.Zero) {
            val plumeLen = r * (0.95f + thrustBoost * 0.65f + 0.18f * sin(pulsePhase * 36f))
            val plumeColor = if (chronoActive) VioletChrono else ElectricCyan

            // Twin Plasma Afterburner Plumes
            for (side in listOf(-1f, 1f)) {
                val nx = side * r * 0.34f
                val ny = r * 0.82f
                val plume = Path().apply {
                    moveTo(nx - r * 0.13f, ny)
                    lineTo(nx, ny + plumeLen)
                    lineTo(nx + r * 0.13f, ny)
                    close()
                }
                drawPath(
                    path = plume,
                    brush = Brush.verticalGradient(
                        colors = listOf(StarlightWhite, plumeColor, Color.Transparent),
                        startY = ny,
                        endY = ny + plumeLen
                    )
                )
            }

            // Outer Wings Armor Layer
            val wingPath = Path().apply {
                moveTo(0f, -r * 1.15f)
                lineTo(r * 0.32f, -r * 0.32f)
                lineTo(r * 1.18f, r * 0.48f)
                lineTo(r * 1.04f, r * 0.78f)
                lineTo(r * 0.44f, r * 0.62f)
                lineTo(r * 0.28f, r * 0.86f)
                lineTo(-r * 0.28f, r * 0.86f)
                lineTo(-r * 0.44f, r * 0.62f)
                lineTo(-r * 1.04f, r * 0.78f)
                lineTo(-r * 1.18f, r * 0.48f)
                lineTo(-r * 0.32f, -r * 0.32f)
                close()
            }
            drawPath(
                path = wingPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF334155), Color(0xFF0F172A)),
                    start = Offset(-r * 0.6f, -r),
                    end = Offset(r * 0.6f, r)
                )
            )
            drawPath(
                path = wingPath,
                color = ElectricCyan,
                style = Stroke(width = 3.2f, join = StrokeJoin.Round)
            )

            // Raised Center Fuselage Spine
            val spinePath = Path().apply {
                moveTo(0f, -r * 1.24f)
                lineTo(r * 0.26f, -r * 0.15f)
                lineTo(r * 0.22f, r * 0.82f)
                lineTo(-r * 0.22f, r * 0.82f)
                lineTo(-r * 0.26f, -r * 0.15f)
                close()
            }
            drawPath(
                path = spinePath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF475569), Color(0xFF1E293B)),
                    start = Offset(-r * 0.2f, -r),
                    end = Offset(r * 0.2f, r)
                )
            )

            // Solar Amber Wing Panel Accents & Engine Nozzles
            drawLine(
                color = SolarAmber,
                start = Offset(-r * 0.42f, r * 0.04f),
                end = Offset(-r * 0.96f, r * 0.48f),
                strokeWidth = 3.4f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = SolarAmber,
                start = Offset(r * 0.42f, r * 0.04f),
                end = Offset(r * 0.96f, r * 0.48f),
                strokeWidth = 3.4f,
                cap = StrokeCap.Round
            )

            // Glass Cockpit Canopy with Specular Reflection
            val canopyPath = Path().apply {
                moveTo(0f, -r * 0.68f)
                lineTo(r * 0.17f, -r * 0.1f)
                lineTo(0f, r * 0.24f)
                lineTo(-r * 0.17f, -r * 0.1f)
                close()
            }
            drawPath(
                path = canopyPath,
                brush = Brush.linearGradient(
                    colors = listOf(StarlightWhite, CyanGlow, ElectricCyan),
                    start = Offset(-r * 0.12f, -r * 0.6f),
                    end = Offset(r * 0.12f, r * 0.2f)
                )
            )

            // Pulsing Wingtip Navigation Strobes
            val strobeAlpha = 0.5f + 0.5f * sin(pulsePhase * 10f)
            drawCircle(
                color = CrimsonAlert.copy(alpha = strobeAlpha),
                radius = r * 0.085f,
                center = Offset(-r * 1.12f, r * 0.52f)
            )
            drawCircle(
                color = CyanGlow.copy(alpha = strobeAlpha),
                radius = r * 0.085f,
                center = Offset(r * 1.12f, r * 0.52f)
            )
        }
    }
}
