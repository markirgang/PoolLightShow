package com.example.poolcontroller.ui.main

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.poolcontroller.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Live Pool & Fire Interactive Arena
 * Real-time matching visual simulation showing active water jets, gushers,
 * dancing fire pit flames, glowing spillway cascade, and lightshow choreography.
 */
@Composable
fun PoolLiveArena(
    fountainStates: BooleanArray,
    showActive: Boolean,
    activeShow: Int,
    isMusicPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val firePitOn = fountainStates.getOrElse(0) { false }
    val spillwayOn = fountainStates.getOrElse(1) { false }
    val fireLightOn = fountainStates.getOrElse(2) { false }
    val fountainOn = fountainStates.getOrElse(3) { false }
    val southGusherOn = fountainStates.getOrElse(4) { false }
    val northGusherOn = fountainStates.getOrElse(5) { false }

    val activeCount = fountainStates.count { it }

    // Infinite Animation Transitions
    val infiniteTransition = rememberInfiniteTransition(label = "PoolArenaTransition")

    // Continuous wave phase
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "WavePhase"
    )

    // Fast flame animation phase
    val flamePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(450, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "FlamePhase"
    )

    // Pulsing light glow
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseGlow"
    )

    // Gusher bubbling pulse
    val gusherPulse by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "GusherPulse"
    )

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PoolCardBackground),
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(20.dp), spotColor = if (showActive) PoolAccent else PoolPrimary)
            .border(
                1.5.dp,
                if (showActive) Brush.horizontalGradient(listOf(PoolPrimary, PoolAccent, PoolSecondary))
                else if (firePitOn) Brush.horizontalGradient(listOf(FireOrange, FireAmber, PoolPrimary))
                else Brush.horizontalGradient(listOf(PoolPrimary.copy(alpha = 0.4f), Color(0xFF1E293B))),
                RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row: Arena Title & Dynamic Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (showActive) PoolAccent
                                else if (activeCount > 0) StatusGreen
                                else TextMuted
                            )
                    )
                    Text(
                        text = "LIVE POOL & FIRE ARENA",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextWhite,
                        letterSpacing = 0.5.sp
                    )
                }

                // Dynamic Status Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        showActive -> PoolAccent.copy(alpha = 0.2f)
                        firePitOn && fountainOn -> FireOrange.copy(alpha = 0.2f)
                        activeCount > 0 -> PoolPrimary.copy(alpha = 0.2f)
                        else -> Color(0xFF1E293B)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            showActive -> PoolAccent
                            firePitOn && fountainOn -> FireOrange
                            activeCount > 0 -> PoolPrimary
                            else -> Color(0xFF334155)
                        }
                    )
                ) {
                    Text(
                        text = when {
                            showActive -> "CHOREOGRAPHY ACTIVE"
                            firePitOn && (fountainOn || southGusherOn || northGusherOn) -> "FIRE & WATER LIVE"
                            firePitOn -> "FIRE PIT BURNING"
                            fountainOn || southGusherOn || northGusherOn -> "WATER FEATURES ON"
                            else -> "STANDBY MODE"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            showActive -> PoolAccent
                            firePitOn && (fountainOn || southGusherOn || northGusherOn) -> FireAmber
                            firePitOn -> FireOrange
                            activeCount > 0 -> PoolPrimary
                            else -> TextMuted
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // The Visual Simulation Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF070D1E),
                                Color(0xFF0B1730),
                                Color(0xFF0F2248)
                            )
                        )
                    )
                    .border(1.dp, Color(0xFF1E2F52), RoundedCornerShape(14.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // 1. Ambient Background Glows
                    if (fireLightOn || firePitOn) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    if (firePitOn) FireOrange.copy(alpha = 0.35f * pulseGlow) else LightGold.copy(alpha = 0.25f * pulseGlow),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.20f, h * 0.35f),
                                radius = w * 0.45f
                            )
                        )
                    }

                    if (showActive) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    PoolAccent.copy(alpha = 0.22f * pulseGlow),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.5f, h * 0.5f),
                                radius = w * 0.5f
                            )
                        )
                    }

                    // 2. Pool Water Surface Base (Waterline at 65% of height)
                    val waterLineY = h * 0.65f

                    // Pool Basin Geometry
                    val poolPath = Path().apply {
                        moveTo(0f, waterLineY)
                        // Deep curve into pool basin
                        lineTo(0f, h)
                        lineTo(w, h)
                        lineTo(w, waterLineY)
                        close()
                    }

                    val waterGrad = Brush.verticalGradient(
                        colors = listOf(
                            if (showActive) Color(0xFF005B8C) else Color(0xFF003865),
                            if (firePitOn) Color(0xFF0C2442) else Color(0xFF001F3F),
                            Color(0xFF001124)
                        ),
                        startY = waterLineY,
                        endY = h
                    )
                    drawPath(poolPath, waterGrad)

                    // 3. Fire Pit & Spillway Structure (Left side: x: 10% to 30%)
                    val pitX = w * 0.18f
                    val pitY = waterLineY - 14.dp.toPx()
                    val pitW = 54.dp.toPx()
                    val pitH = 22.dp.toPx()

                    // Stone Basin Ledge
                    drawRoundRect(
                        color = Color(0xFF26334D),
                        topLeft = Offset(pitX - pitW / 2, pitY),
                        size = Size(pitW, pitH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF3B4D70),
                        topLeft = Offset(pitX - pitW / 2 + 2, pitY + 2),
                        size = Size(pitW - 4, 6.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )

                    // Fire Pit Flame Simulation
                    if (firePitOn) {
                        drawFirePitAnimation(
                            centerX = pitX,
                            baseY = pitY + 2.dp.toPx(),
                            width = pitW * 0.75f,
                            phase = flamePhase,
                            pulse = pulseGlow
                        )
                    }

                    // Spillway Waterfall Simulation (Cascades down from Fire Pit into Pool)
                    if (spillwayOn) {
                        drawSpillwayAnimation(
                            startX = pitX + pitW * 0.28f,
                            startY = pitY + pitH * 0.6f,
                            endY = waterLineY + 12.dp.toPx(),
                            width = 16.dp.toPx(),
                            phase = wavePhase
                        )
                    }

                    // 4. South Gusher (Left-Center: x = 40%)
                    val gusherSX = w * 0.42f
                    if (southGusherOn || (showActive && (activeShow == 1 || activeShow == 3))) {
                        val activeScale = if (showActive && activeShow == 1) {
                            if ((wavePhase * 2).toInt() % 2 == 0) 1.15f else 0.2f
                        } else 1.0f

                        drawGusherAnimation(
                            centerX = gusherSX,
                            waterLineY = waterLineY,
                            height = 42.dp.toPx() * gusherPulse * activeScale,
                            gusherColor = WaterCyan,
                            phase = wavePhase
                        )
                    }

                    // 5. Main Center Fountain (Center: x = 62%)
                    val fountainX = w * 0.64f
                    if (fountainOn || showActive) {
                        val activeScale = if (showActive && activeShow == 2) {
                            (sin(wavePhase.toDouble()).toFloat() * 0.4f + 0.8f)
                        } else 1.0f

                        drawFountainSprayAnimation(
                            centerX = fountainX,
                            waterLineY = waterLineY,
                            sprayHeight = 58.dp.toPx() * activeScale,
                            sprayColor = WaterCyan,
                            phase = wavePhase
                        )
                    }

                    // 6. North Gusher (Right: x = 84%)
                    val gusherNX = w * 0.84f
                    if (northGusherOn || (showActive && (activeShow == 1 || activeShow == 3))) {
                        val activeScale = if (showActive && activeShow == 1) {
                            if ((wavePhase * 2).toInt() % 2 == 1) 1.15f else 0.2f
                        } else 1.0f

                        drawGusherAnimation(
                            centerX = gusherNX,
                            waterLineY = waterLineY,
                            height = 42.dp.toPx() * (1.7f - gusherPulse) * activeScale,
                            gusherColor = WaterBlue,
                            phase = wavePhase + 1.2f
                        )
                    }

                    // 7. Dynamic Animated Water Surface Waves
                    drawWaterWaves(
                        width = w,
                        waterLineY = waterLineY,
                        bottomY = h,
                        phase = wavePhase,
                        isAgitated = fountainOn || southGusherOn || northGusherOn || showActive
                    )

                    // 8. Fire Pit Light Fixture Halo Glow
                    if (fireLightOn) {
                        drawLightFixtureHalo(
                            x = pitX,
                            y = pitY + pitH + 4.dp.toPx(),
                            radius = 24.dp.toPx() * pulseGlow
                        )
                    }
                }
            }

            // Quick Status Feature Chips Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FeatureStatusChip("Fire Pit", firePitOn, FireOrange)
                FeatureStatusChip("Spillway", spillwayOn, FireAmber)
                FeatureStatusChip("Light", fireLightOn, LightGold)
                FeatureStatusChip("Fountain", fountainOn, WaterCyan)
                FeatureStatusChip("S. Gusher", southGusherOn, WaterTeal)
                FeatureStatusChip("N. Gusher", northGusherOn, WaterBlue)
            }
        }
    }
}

@Composable
private fun FeatureStatusChip(
    label: String,
    isActive: Boolean,
    activeColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isActive) activeColor.copy(alpha = 0.15f) else Color(0xFF0F172A),
        border = BorderStroke(1.dp, if (isActive) activeColor.copy(alpha = 0.6f) else Color(0xFF1E293B)),
        modifier = Modifier.height(26.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (isActive) activeColor else TextMuted.copy(alpha = 0.4f))
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                color = if (isActive) TextWhite else TextMuted
            )
        }
    }
}

// =========================================================================
// CANVAS DRAWING HELPER FUNCTIONS
// =========================================================================

/**
 * Animated Fire Pit Dancing Flame Tongues and Floating Embers
 */
private fun DrawScope.drawFirePitAnimation(
    centerX: Float,
    baseY: Float,
    width: Float,
    phase: Float,
    pulse: Float
) {
    // 1. Ambient warmth back glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(FireOrange.copy(alpha = 0.45f * pulse), Color.Transparent),
            center = Offset(centerX, baseY - 16.dp.toPx()),
            radius = width * 1.5f
        )
    )

    // 2. Outer Red Flame Core
    val flameH = 34.dp.toPx() * (0.85f + 0.25f * sin(phase * 2 * PI.toFloat()))
    val flamePathOuter = Path().apply {
        moveTo(centerX - width / 2, baseY)
        cubicTo(
            centerX - width * 0.4f, baseY - flameH * 0.4f,
            centerX - width * 0.2f, baseY - flameH * 0.8f,
            centerX + sin(phase * 4 * PI.toFloat()) * 4f, baseY - flameH
        )
        cubicTo(
            centerX + width * 0.2f, baseY - flameH * 0.8f,
            centerX + width * 0.4f, baseY - flameH * 0.4f,
            centerX + width / 2, baseY
        )
        close()
    }
    drawPath(flamePathOuter, FireRed.copy(alpha = 0.85f))

    // 3. Middle Vivid Orange Flame
    val flameMidH = flameH * 0.78f
    val flamePathMid = Path().apply {
        moveTo(centerX - width * 0.35f, baseY)
        cubicTo(
            centerX - width * 0.25f, baseY - flameMidH * 0.4f,
            centerX - width * 0.1f, baseY - flameMidH * 0.75f,
            centerX - sin(phase * 3 * PI.toFloat()) * 3f, baseY - flameMidH
        )
        cubicTo(
            centerX + width * 0.1f, baseY - flameMidH * 0.75f,
            centerX + width * 0.25f, baseY - flameMidH * 0.4f,
            centerX + width * 0.35f, baseY
        )
        close()
    }
    drawPath(flamePathMid, FireOrange)

    // 4. Inner Bright Yellow Heart
    val flameInnerH = flameH * 0.52f
    val flamePathInner = Path().apply {
        moveTo(centerX - width * 0.2f, baseY)
        lineTo(centerX, baseY - flameInnerH)
        lineTo(centerX + width * 0.2f, baseY)
        close()
    }
    drawPath(flamePathInner, Color(0xFFFFF066))

    // 5. Floating Ember Particles
    for (i in 0 until 5) {
        val emberOffset = (phase + i * 0.2f) % 1.0f
        val emberX = centerX + sin((phase * 2 + i).toDouble()).toFloat() * (width * 0.4f)
        val emberY = baseY - (emberOffset * flameH * 1.5f)
        val alpha = (1f - emberOffset).coerceIn(0f, 1f)
        drawCircle(
            color = if (i % 2 == 0) Color(0xFFFFD54F).copy(alpha = alpha) else FireOrange.copy(alpha = alpha),
            radius = (1.5f + (i % 2) * 1f).dp.toPx(),
            center = Offset(emberX, emberY)
        )
    }
}

/**
 * Animated Spillway Waterfall Cascade
 */
private fun DrawScope.drawSpillwayAnimation(
    startX: Float,
    startY: Float,
    endY: Float,
    width: Float,
    phase: Float
) {
    val cascadeHeight = endY - startY
    val streamPath = Path().apply {
        moveTo(startX - width / 2, startY)
        cubicTo(
            startX - width * 0.4f, startY + cascadeHeight * 0.4f,
            startX - width * 0.5f, startY + cascadeHeight * 0.8f,
            startX - width * 0.7f, endY
        )
        lineTo(startX + width * 0.7f, endY)
        cubicTo(
            startX + width * 0.5f, startY + cascadeHeight * 0.8f,
            startX + width * 0.4f, startY + cascadeHeight * 0.4f,
            startX + width / 2, startY
        )
        close()
    }

    val streamBrush = Brush.verticalGradient(
        colors = listOf(
            FireAmber.copy(alpha = 0.85f),
            WaterTeal.copy(alpha = 0.75f),
            WaterCyan.copy(alpha = 0.9f)
        ),
        startY = startY,
        endY = endY
    )
    drawPath(streamPath, streamBrush)

    // Animated water flow streaks
    for (i in 0 until 3) {
        val streamY = startY + ((phase * 150f + i * 14f) % cascadeHeight)
        drawLine(
            color = Color.White.copy(alpha = 0.7f),
            start = Offset(startX - width * 0.2f + (i * 4f), streamY),
            end = Offset(startX - width * 0.2f + (i * 4f), (streamY + 6.dp.toPx()).coerceAtMost(endY)),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Splash mist ring at pool entry
    drawOval(
        color = WaterCyan.copy(alpha = 0.6f),
        topLeft = Offset(startX - width, endY - 3.dp.toPx()),
        size = Size(width * 2f, 6.dp.toPx())
    )
}

/**
 * Animated High-Arc Main Fountain Spray
 */
private fun DrawScope.drawFountainSprayAnimation(
    centerX: Float,
    waterLineY: Float,
    sprayHeight: Float,
    sprayColor: Color,
    phase: Float
) {
    if (sprayHeight <= 2f) return

    // Central Upward Jet Column
    drawLine(
        brush = Brush.verticalGradient(
            listOf(sprayColor.copy(alpha = 0.9f), Color.White),
            startY = waterLineY,
            endY = waterLineY - sprayHeight
        ),
        start = Offset(centerX, waterLineY),
        end = Offset(centerX, waterLineY - sprayHeight),
        strokeWidth = 3.5.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Left Arching Spray
    val leftPath = Path().apply {
        moveTo(centerX, waterLineY - sprayHeight * 0.9f)
        cubicTo(
            centerX - 16.dp.toPx(), waterLineY - sprayHeight * 1.05f,
            centerX - 36.dp.toPx(), waterLineY - sprayHeight * 0.6f,
            centerX - 42.dp.toPx(), waterLineY
        )
    }
    drawPath(
        leftPath,
        brush = Brush.verticalGradient(listOf(Color.White, sprayColor)),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    )

    // Right Arching Spray
    val rightPath = Path().apply {
        moveTo(centerX, waterLineY - sprayHeight * 0.9f)
        cubicTo(
            centerX + 16.dp.toPx(), waterLineY - sprayHeight * 1.05f,
            centerX + 36.dp.toPx(), waterLineY - sprayHeight * 0.6f,
            centerX + 42.dp.toPx(), waterLineY
        )
    }
    drawPath(
        rightPath,
        brush = Brush.verticalGradient(listOf(Color.White, sprayColor)),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    )

    // Animated Falling Droplet Particles
    for (i in 0 until 6) {
        val dropProgress = (phase * 1.2f + i * 0.18f) % 1.0f
        val isLeft = i % 2 == 0
        val dropX = if (isLeft) centerX - dropProgress * 42.dp.toPx() else centerX + dropProgress * 42.dp.toPx()
        val dropY = (waterLineY - sprayHeight) + (dropProgress * dropProgress * sprayHeight)

        drawCircle(
            color = Color.White.copy(alpha = (1f - dropProgress * 0.7f)),
            radius = 1.6.dp.toPx(),
            center = Offset(dropX, dropY)
        )
    }

    // Splash Base Ring
    drawOval(
        color = sprayColor.copy(alpha = 0.5f),
        topLeft = Offset(centerX - 14.dp.toPx(), waterLineY - 2.dp.toPx()),
        size = Size(28.dp.toPx(), 5.dp.toPx())
    )
}

/**
 * Animated High-Pressure Bubbling Gusher Geyser
 */
private fun DrawScope.drawGusherAnimation(
    centerX: Float,
    waterLineY: Float,
    height: Float,
    gusherColor: Color,
    phase: Float
) {
    if (height <= 2f) return

    val gusherWidth = 14.dp.toPx()
    val topY = waterLineY - height

    // Vertical Geyser Pillar
    val geyserPath = Path().apply {
        moveTo(centerX - gusherWidth / 2, waterLineY)
        cubicTo(
            centerX - gusherWidth * 0.7f, waterLineY - height * 0.5f,
            centerX - gusherWidth * 0.9f, topY + height * 0.2f,
            centerX - gusherWidth * 0.5f, topY
        )
        cubicTo(
            centerX, topY - 4.dp.toPx(),
            centerX + gusherWidth * 0.5f, topY,
            centerX + gusherWidth * 0.5f, topY
        )
        cubicTo(
            centerX + gusherWidth * 0.9f, topY + height * 0.2f,
            centerX + gusherWidth * 0.7f, waterLineY - height * 0.5f,
            centerX + gusherWidth / 2, waterLineY
        )
        close()
    }

    drawPath(
        geyserPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White, gusherColor.copy(alpha = 0.85f), gusherColor),
            startY = topY,
            endY = waterLineY
        )
    )

    // Animated Frothy Geyser Crown Top
    drawOval(
        color = Color.White.copy(alpha = 0.9f),
        topLeft = Offset(centerX - gusherWidth * 0.8f, topY - 3.dp.toPx()),
        size = Size(gusherWidth * 1.6f, 6.dp.toPx())
    )

    // Rising Bubbles Inside Column
    for (i in 0 until 4) {
        val bubbleOffset = (phase * 1.5f + i * 0.25f) % 1.0f
        val bubbleY = waterLineY - (bubbleOffset * height)
        val bubbleX = centerX + sin((phase * 3 + i).toDouble()).toFloat() * (gusherWidth * 0.25f)
        drawCircle(
            color = Color.White.copy(alpha = 0.8f),
            radius = (1.2f + (i % 2) * 0.8f).dp.toPx(),
            center = Offset(bubbleX, bubbleY)
        )
    }

    // Splash Base Ring
    drawOval(
        color = gusherColor.copy(alpha = 0.6f),
        topLeft = Offset(centerX - gusherWidth, waterLineY - 2.dp.toPx()),
        size = Size(gusherWidth * 2f, 5.dp.toPx())
    )
}

/**
 * Animated Real-Time Water Wave Surface Undulation
 */
private fun DrawScope.drawWaterWaves(
    width: Float,
    waterLineY: Float,
    bottomY: Float,
    phase: Float,
    isAgitated: Boolean
) {
    val waveAmp = if (isAgitated) 4.5.dp.toPx() else 2.5.dp.toPx()
    val wavePath = Path().apply {
        moveTo(0f, waterLineY)
        val steps = 30
        for (i in 0..steps) {
            val x = (i.toFloat() / steps) * width
            val normX = (i.toFloat() / steps) * (4 * PI.toFloat())
            val y = waterLineY + sin(normX + phase) * waveAmp + cos(normX * 0.5f - phase) * (waveAmp * 0.4f)
            lineTo(x, y)
        }
        lineTo(width, bottomY)
        lineTo(0f, bottomY)
        close()
    }

    // Shimmering surface highlight
    drawPath(
        wavePath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0x6600E5FF),
                Color(0x330091FF),
                Color.Transparent
            ),
            startY = waterLineY - 4.dp.toPx(),
            endY = waterLineY + 24.dp.toPx()
        )
    )

    // Crisp water surface line
    val waveLinePath = Path().apply {
        moveTo(0f, waterLineY)
        val steps = 30
        for (i in 0..steps) {
            val x = (i.toFloat() / steps) * width
            val normX = (i.toFloat() / steps) * (4 * PI.toFloat())
            val y = waterLineY + sin(normX + phase) * waveAmp + cos(normX * 0.5f - phase) * (waveAmp * 0.4f)
            lineTo(x, y)
        }
    }
    drawPath(
        waveLinePath,
        color = Color(0xAA00F5D4),
        style = Stroke(width = 1.5.dp.toPx())
    )
}

/**
 * Animated Radiant Halo for Fire Pit Light Fixture
 */
private fun DrawScope.drawLightFixtureHalo(
    x: Float,
    y: Float,
    radius: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                LightGold.copy(alpha = 0.5f),
                LightYellow.copy(alpha = 0.2f),
                Color.Transparent
            ),
            center = Offset(x, y),
            radius = radius
        )
    )
    drawCircle(
        color = Color.White,
        radius = 3.dp.toPx(),
        center = Offset(x, y)
    )
}
