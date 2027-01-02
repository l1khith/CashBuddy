// NO-NETWORK
package com.cashbuddy.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Curated animation presets for [CashBuddyOrb] so screens pick intent instead of juggling booleans.
 */
enum class OrbBehavior {
    /** Still and crisp. Used for persistent chrome (TopBar, Export sheet, About idle). */
    STATIC,

    /** Single gentle vertical nod on appearance. Used for neutral snackbars / quiet confirmation. */
    NOD,

    /** Quiet periodic blink with an occasional gentle glance left -> center. */
    IDLE_WATCH,

    /** Horizontal glance left/right paired with a curious double-blink. */
    SEARCHING,

    /** Friendly one-shot wink on entry, then settles into quiet blink. */
    ENCOURAGE,

    /** Warm completion ripple + twinkle eyes + wink, then settles into quiet blink. */
    CELEBRATE,

    /** Wake up from closed eyes + warm spring pop + wink + gentle breath. */
    WELCOME,

    /** Calm breathing pulse + wake-up + quiet blink for lock/loading vault moments. */
    VAULT_WAIT,

    /** One-shot gentle horizontal shake with slightly narrowed eyes for soft caution/errors. */
    ALERT_SHAKE
}

/**
 * Minimal zero-asset geometric CashBuddy brand orb.
 * Pure monochrome circle with two vertical pill eyes that auto-inverts between dark and light themes.
 * All expressions (blink, double-blink, wink, twinkle, glance, wake-up, nod, shake, breath, ripple)
 * are drawn procedurally with Compose Canvas keyframes.
 */
@Composable
fun CashBuddyOrb(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    orbColor: Color = MaterialTheme.colorScheme.onBackground,
    eyeColor: Color = MaterialTheme.colorScheme.background,
    ringColor: Color? = null,
    behavior: OrbBehavior = OrbBehavior.STATIC,
    mood: OrbMood = OrbMood.NEUTRAL,
    animateBlink: Boolean = false,
    animateBreath: Boolean = false,
    animateWarmCompletion: Boolean = false,
    enableTapEasterEgg: Boolean = false,
    triggerId: Int = 0,
    contentDescription: String? = null
) {
    var localTapCount by remember { mutableIntStateOf(0) }
    val motionAllowed = LocalOrbMotionAllowed.current
    val effectiveBehavior = if (motionAllowed) behavior else OrbBehavior.STATIC

    val shouldBreath = motionAllowed &&
        (
            animateBreath ||
                effectiveBehavior == OrbBehavior.WELCOME ||
                effectiveBehavior == OrbBehavior.VAULT_WAIT
        )

    val shouldIdleBlink = motionAllowed &&
        (
            animateBlink ||
                effectiveBehavior == OrbBehavior.ENCOURAGE ||
                effectiveBehavior == OrbBehavior.CELEBRATE ||
                effectiveBehavior == OrbBehavior.WELCOME ||
                effectiveBehavior == OrbBehavior.VAULT_WAIT
        )

    val shouldWarmRipple = motionAllowed &&
        (
            animateWarmCompletion ||
                effectiveBehavior == OrbBehavior.CELEBRATE ||
                effectiveBehavior == OrbBehavior.WELCOME
        )

    val entranceScale = remember { Animatable(if (shouldWarmRipple) 0.82f else 1f) }
    val warmRippleProgress = remember { Animatable(0f) }
    val leftEyeOneShotY = remember {
        Animatable(
            if (effectiveBehavior == OrbBehavior.WELCOME || effectiveBehavior == OrbBehavior.VAULT_WAIT) 0.14f else 1f
        )
    }
    val rightEyeOneShotY = remember {
        Animatable(
            if (effectiveBehavior == OrbBehavior.WELCOME || effectiveBehavior == OrbBehavior.VAULT_WAIT) 0.14f else 1f
        )
    }
    val oneShotTiltDeg = remember { Animatable(0f) }
    val oneShotOffsetX = remember { Animatable(0f) }
    val oneShotOffsetY = remember { Animatable(0f) }
    val idleEyeOffsetX = remember { Animatable(0f) }
    val idleEyeOffsetY = remember { Animatable(0f) }
    val twinkleProgress = remember { Animatable(0f) }

    // One-shot entry animations tied to effectiveBehavior + triggerId so events always start/retrigger
    LaunchedEffect(motionAllowed, effectiveBehavior, animateWarmCompletion, triggerId) {
        entranceScale.snapTo(if (shouldWarmRipple) 0.82f else 1f)
        warmRippleProgress.snapTo(0f)
        oneShotTiltDeg.snapTo(0f)
        oneShotOffsetX.snapTo(0f)
        oneShotOffsetY.snapTo(0f)
        twinkleProgress.snapTo(0f)

        if (!motionAllowed) {
            leftEyeOneShotY.snapTo(1f)
            rightEyeOneShotY.snapTo(1f)
            return@LaunchedEffect
        }

        if (effectiveBehavior == OrbBehavior.WELCOME || effectiveBehavior == OrbBehavior.VAULT_WAIT) {
            leftEyeOneShotY.snapTo(0.14f)
            rightEyeOneShotY.snapTo(0.14f)
            launch {
                delay(120L)
                launch {
                    leftEyeOneShotY.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                }
                launch {
                    rightEyeOneShotY.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                }
                if (effectiveBehavior == OrbBehavior.WELCOME) {
                    oneShotOffsetY.animateTo(-0.06f, tween(160, easing = FastOutSlowInEasing))
                    oneShotOffsetY.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                }
            }
        } else {
            leftEyeOneShotY.snapTo(1f)
            rightEyeOneShotY.snapTo(1f)
        }

        if (shouldWarmRipple) {
            launch {
                entranceScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.58f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                warmRippleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing)
                )
            }
        }

        when (effectiveBehavior) {
            OrbBehavior.NOD -> {
                launch {
                    delay(80L)
                    oneShotOffsetY.animateTo(0.10f, tween(130, easing = FastOutSlowInEasing))
                    oneShotOffsetY.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                }
            }

            OrbBehavior.ENCOURAGE -> {
                launch {
                    delay(420L)
                    playWink(rightEyeOneShotY, oneShotTiltDeg, tiltSign = 1f)
                }
            }

            OrbBehavior.WELCOME -> {
                launch {
                    delay(620L)
                    playWink(rightEyeOneShotY, oneShotTiltDeg, tiltSign = 1f)
                }
            }

            OrbBehavior.CELEBRATE -> {
                launch {
                    delay(360L)
                    playTwinkle(twinkleProgress, leftEyeOneShotY, rightEyeOneShotY)
                    delay(260L)
                    playWink(rightEyeOneShotY, oneShotTiltDeg, tiltSign = 1f)
                }
            }

            OrbBehavior.ALERT_SHAKE -> {
                launch {
                    // Initial shake + gentle periodic cue so disconnected listener never looks frozen
                    while (true) {
                        delay(450L)
                        leftEyeOneShotY.snapTo(0.72f)
                        rightEyeOneShotY.snapTo(0.72f)
                        oneShotOffsetX.animateTo(-0.14f, tween(65))
                        oneShotOffsetX.animateTo(0.14f, tween(75))
                        oneShotOffsetX.animateTo(-0.10f, tween(65))
                        oneShotOffsetX.animateTo(0.08f, tween(65))
                        oneShotOffsetX.animateTo(0f, tween(70))
                        leftEyeOneShotY.animateTo(1f, tween(160))
                        rightEyeOneShotY.animateTo(1f, tween(160))
                        delay(1800L)
                        playQuickBlink(leftEyeOneShotY, rightEyeOneShotY)
                        delay(3600L)
                    }
                }
            }

            else -> {
                if (animateWarmCompletion && effectiveBehavior == OrbBehavior.STATIC) {
                    launch {
                        delay(520L)
                        leftEyeOneShotY.animateTo(0.14f, tween(90, easing = FastOutSlowInEasing))
                        rightEyeOneShotY.animateTo(0.14f, tween(90, easing = FastOutSlowInEasing))
                        launch { leftEyeOneShotY.animateTo(1f, tween(130, easing = FastOutSlowInEasing)) }
                        launch { rightEyeOneShotY.animateTo(1f, tween(130, easing = FastOutSlowInEasing)) }
                    }
                }
            }
        }
    }

    // Compressed ~7.5s natural reading saccade loop for IDLE_WATCH:
    // rest + blink -> down-left hold -> center hold -> down-right hold -> back + blink -> quiet rest
    // Every 3rd cycle adds a gentle 3 deg head tilt + tiny twinkle before settling to center.
    LaunchedEffect(motionAllowed, effectiveBehavior) {
        idleEyeOffsetX.snapTo(0f)
        idleEyeOffsetY.snapTo(0f)
        if (!motionAllowed || effectiveBehavior != OrbBehavior.IDLE_WATCH) {
            return@LaunchedEffect
        }
        var cycle = 0
        while (true) {
            cycle += 1
            // 1. 0.0s - 1.2s · Forward rest + quick natural blink at ~0.75s
            delay(750L)
            playQuickBlink(leftEyeOneShotY, rightEyeOneShotY)
            delay(450L)

            // 2. 1.2s - 3.45s · Read down (clearly visible saccade jumps + calm holds)
            launch { idleEyeOffsetX.animateTo(-0.14f, tween(140, easing = FastOutSlowInEasing)) }
            idleEyeOffsetY.animateTo(0.09f, tween(140, easing = FastOutSlowInEasing))
            delay(850L) // down-left hold

            idleEyeOffsetX.animateTo(0f, tween(120, easing = FastOutSlowInEasing))
            delay(250L) // center hold

            idleEyeOffsetX.animateTo(0.14f, tween(140, easing = FastOutSlowInEasing))
            delay(750L) // down-right hold

            // 3. 3.45s - 5.2s · Return to center + subtle arrival blink
            launch { idleEyeOffsetX.animateTo(0f, tween(160, easing = FastOutSlowInEasing)) }
            idleEyeOffsetY.animateTo(0f, tween(160, easing = FastOutSlowInEasing))
            delay(180L)
            playQuickBlink(leftEyeOneShotY, rightEyeOneShotY)
            delay(1200L)

            // 4. 5.2s - 7.5s · Quiet forward rest; every 3rd cycle adds gentle 3 deg tilt + twinkle
            if (cycle % 3 == 0) {
                delay(500L)
                launch {
                    oneShotTiltDeg.animateTo(3f, tween(180, easing = FastOutSlowInEasing))
                    delay(320L)
                    oneShotTiltDeg.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                }
                playTwinkle(twinkleProgress, leftEyeOneShotY, rightEyeOneShotY)
                delay(900L)
            } else {
                delay(2300L)
            }
        }
    }

    // Tap easter egg: alternates Wink <-> Twinkle when motion is allowed
    LaunchedEffect(localTapCount, motionAllowed) {
        if (motionAllowed && localTapCount > 0) {
            if (localTapCount % 2 == 1) {
                playWink(rightEyeOneShotY, oneShotTiltDeg, tiltSign = 1f)
            } else {
                playTwinkle(twinkleProgress, leftEyeOneShotY, rightEyeOneShotY)
            }
        }
    }

    val breathScale = if (shouldBreath) {
        val transition = rememberInfiniteTransition(label = "orb_breath")
        val animated by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.045f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_breath_scale"
        )
        animated
    } else {
        1f
    }

    val idleBlinkScaleY = if (shouldIdleBlink) {
        val transition = rememberInfiniteTransition(label = "orb_blink")
        val animated by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 4800
                    1f at 0
                    1f at 4400
                    0.15f at 4480
                    1f at 4580
                    1f at 4800
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_blink_scale_y"
        )
        animated
    } else {
        1f
    }

    val searchDoubleBlinkY = if (motionAllowed && effectiveBehavior == OrbBehavior.SEARCHING) {
        val transition = rememberInfiniteTransition(label = "orb_double_blink")
        val animated by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 6200
                    1f at 0
                    1f at 5000
                    0.15f at 5070
                    1f at 5160
                    1f at 5310
                    0.15f at 5380
                    1f at 5470
                    1f at 6200
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_double_blink_y"
        )
        animated
    } else {
        1f
    }

    val glanceOffsetX = if (motionAllowed) {
        when (effectiveBehavior) {
            OrbBehavior.SEARCHING -> {
                val transition = rememberInfiniteTransition(label = "orb_search_glance")
                val animated by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        animation = keyframes {
                            durationMillis = 4600
                            0f at 0
                            -0.11f at 600
                            -0.11f at 1300
                            0.11f at 2200
                            0.11f at 2900
                            0f at 3600
                            0f at 4600
                        },
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "orb_search_glance_x"
                )
                animated
            }

            else -> 0f
        }
    } else {
        0f
    }

    val hasRing = ringColor != null || shouldWarmRipple
    val outerSize = if (hasRing) size * 1.55f else size

    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    val tapModifier = if (enableTapEasterEgg && motionAllowed) {
        val interactionSource = remember { MutableInteractionSource() }
        semanticsModifier.clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            localTapCount += 1
        }
    } else {
        semanticsModifier
    }

    Box(
        modifier = tapModifier.size(outerSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(outerSize)
                .graphicsLayer {
                    val combinedScale = entranceScale.value * breathScale
                    scaleX = combinedScale
                    scaleY = combinedScale
                    rotationZ = oneShotTiltDeg.value
                    translationX = oneShotOffsetX.value * size.toPx()
                    translationY = oneShotOffsetY.value * size.toPx()
                }
        ) {
            val orbDiameter = size.toPx()
            val radius = orbDiameter / 2f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            // Ambient outer halo ring (optional status/hero accent)
            if (ringColor != null) {
                val ambientRadius = radius * 1.32f
                drawCircle(
                    color = ringColor.copy(alpha = ringColor.alpha * 0.55f),
                    radius = ambientRadius
                )
                drawCircle(
                    color = ringColor,
                    radius = ambientRadius,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Warm completion ripple wave radiating outward and fading smoothly
            if (shouldWarmRipple && warmRippleProgress.value > 0f && warmRippleProgress.value < 1f) {
                val t = warmRippleProgress.value
                val rippleColor = ringColor ?: orbColor
                val rippleRadius = radius + (this.size.minDimension / 2f - radius) * t
                val rippleAlpha = (1f - t) * 0.28f
                drawCircle(
                    color = rippleColor.copy(alpha = rippleAlpha),
                    radius = rippleRadius,
                    style = Stroke(width = 2.dp.toPx() * (1f - t * 0.5f))
                )
            }

            // Gulla arched vault silhouette (feet + dome body + coin slot + expressive eyes)
            val d = orbDiameter
            val bodyW = d * 0.84f
            val bodyH = d * 0.80f
            val footH = d * 0.12f
            val footW = d * 0.17f

            val left = cx - bodyW / 2f
            val right = cx + bodyW / 2f
            val top = cy - (bodyH + footH) / 2f
            val bodyBottom = top + bodyH

            // 1. Two tiny vault feet (tucked cleanly under the body)
            val footCorner = CornerRadius(footW * 0.45f, footW * 0.45f)
            drawRoundRect(
                color = orbColor,
                topLeft = Offset(left + bodyW * 0.14f, bodyBottom - footH * 0.45f),
                size = Size(footW, footH + footH * 0.45f),
                cornerRadius = footCorner
            )
            drawRoundRect(
                color = orbColor,
                topLeft = Offset(right - bodyW * 0.14f - footW, bodyBottom - footH * 0.45f),
                size = Size(footW, footH + footH * 0.45f),
                cornerRadius = footCorner
            )

            // 2. Arched "Gullak" vault body (round dome top, flatter rounded bottom)
            val bodyPath = Path().apply {
                val bottomR = bodyW * 0.22f
                val archStartY = top + bodyH * 0.48f

                moveTo(left, archStartY)
                cubicTo(
                    left,
                    top,
                    right,
                    top,
                    right,
                    archStartY
                )
                lineTo(right, bodyBottom - bottomR)
                quadraticTo(right, bodyBottom, right - bottomR, bodyBottom)
                lineTo(left + bottomR, bodyBottom)
                quadraticTo(left, bodyBottom, left, bodyBottom - bottomR)
                close()
            }
            drawPath(path = bodyPath, color = orbColor)

            // 3. Top coin-slot indent (carved in eyeColor so it reads like a physical slot)
            val slotW = bodyW * 0.34f
            val slotH = (d * 0.065f).coerceAtLeast(1.4.dp.toPx())
            drawRoundRect(
                color = eyeColor,
                topLeft = Offset(cx - slotW / 2f, top + bodyH * 0.14f),
                size = Size(slotW, slotH),
                cornerRadius = CornerRadius(slotH / 2f, slotH / 2f)
            )

            // 4. Expressive eyes — wired directly to existing glance/blink/wink animations + mood
            val eyeW = bodyW * 0.145f
            val baseEyeH = bodyH * 0.28f
            val eyeGap = bodyW * 0.16f
            val glancePx = (glanceOffsetX + idleEyeOffsetX.value) * bodyW
            val glancePy = idleEyeOffsetY.value * bodyH
            val baseEyeCenterY = top + bodyH * 0.56f + glancePy
            val eyeCorner = CornerRadius(eyeW / 2f, eyeW / 2f)

            val (leftMoodFactor, leftMoodShiftY, rightMoodFactor, rightMoodShiftY) = when (mood) {
                OrbMood.NEUTRAL -> arrayOf(1f, 0f, 1f, 0f)
                OrbMood.HAPPY -> arrayOf(0.80f, -bodyH * 0.03f, 0.80f, -bodyH * 0.03f)
                OrbMood.SAD -> arrayOf(0.78f, bodyH * 0.03f, 0.78f, bodyH * 0.03f)
                OrbMood.DOUBTFUL -> arrayOf(1f, 0f, 0.65f, -bodyH * 0.045f)
            }

            val leftEyeScaleY = (idleBlinkScaleY * searchDoubleBlinkY * leftEyeOneShotY.value * leftMoodFactor).coerceIn(0.12f, 1.2f)
            val rightEyeScaleY = (idleBlinkScaleY * searchDoubleBlinkY * rightEyeOneShotY.value * rightMoodFactor).coerceIn(0.12f, 1.2f)
            val leftEyeH = (baseEyeH * leftEyeScaleY).coerceAtLeast(1.5.dp.toPx())
            val rightEyeH = (baseEyeH * rightEyeScaleY).coerceAtLeast(1.5.dp.toPx())

            // Left eye
            drawRoundRect(
                color = eyeColor,
                topLeft = Offset(cx - eyeGap / 2f - eyeW + glancePx, baseEyeCenterY + leftMoodShiftY - leftEyeH / 2f),
                size = Size(eyeW, leftEyeH),
                cornerRadius = eyeCorner
            )
            // Right eye
            drawRoundRect(
                color = eyeColor,
                topLeft = Offset(cx + eyeGap / 2f + glancePx, baseEyeCenterY + rightMoodShiftY - rightEyeH / 2f),
                size = Size(eyeW, rightEyeH),
                cornerRadius = eyeCorner
            )

            // 5. Mood-aware mouth (always drawn for expressive moods; NEUTRAL bar only at >= 36.dp)
            val mouthStroke = (d * 0.052f).coerceAtLeast(1.2.dp.toPx())
            val mouthW = bodyW * 0.28f
            val mouthY = top + bodyH * 0.77f + glancePy * 0.5f
            val mouthCx = cx + glancePx * 0.4f

            when (mood) {
                OrbMood.NEUTRAL -> {
                    if (size >= 36.dp) {
                        drawLine(
                            color = eyeColor.copy(alpha = 0.85f),
                            start = Offset(mouthCx - mouthW * 0.39f, mouthY),
                            end = Offset(mouthCx + mouthW * 0.39f, mouthY),
                            strokeWidth = (d * 0.04f).coerceAtLeast(1.2.dp.toPx()),
                            cap = StrokeCap.Round
                        )
                    }
                }

                OrbMood.HAPPY -> {
                    val smilePath = Path().apply {
                        moveTo(mouthCx - mouthW / 2f, mouthY - bodyH * 0.02f)
                        quadraticTo(mouthCx, mouthY + bodyH * 0.11f, mouthCx + mouthW / 2f, mouthY - bodyH * 0.02f)
                    }
                    drawPath(
                        path = smilePath,
                        color = eyeColor,
                        style = Stroke(width = mouthStroke, cap = StrokeCap.Round)
                    )
                }

                OrbMood.SAD -> {
                    val frownPath = Path().apply {
                        moveTo(mouthCx - mouthW / 2f, mouthY + bodyH * 0.06f)
                        quadraticTo(mouthCx, mouthY - bodyH * 0.06f, mouthCx + mouthW / 2f, mouthY + bodyH * 0.06f)
                    }
                    drawPath(
                        path = frownPath,
                        color = eyeColor,
                        style = Stroke(width = mouthStroke, cap = StrokeCap.Round)
                    )
                }

                OrbMood.DOUBTFUL -> {
                    drawLine(
                        color = eyeColor,
                        start = Offset(mouthCx - mouthW * 0.45f, mouthY + bodyH * 0.025f),
                        end = Offset(mouthCx + mouthW * 0.45f, mouthY - bodyH * 0.035f),
                        strokeWidth = mouthStroke,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Twinkle sparkle glint drawn purely with two crisp perpendicular strokes
            val twinkle = twinkleProgress.value
            if (twinkle > 0.01f) {
                val sparkleAlpha = (1f - kotlin.math.abs(twinkle * 2f - 1f)).coerceIn(0f, 1f)
                val sparkleRadius = orbDiameter * 0.085f * (0.6f + 0.6f * sparkleAlpha)
                val strokeW = (orbDiameter * 0.032f).coerceAtLeast(1.dp.toPx())
                val sparkleColor = orbColor.copy(alpha = sparkleAlpha)

                // Glint positioned just outside the upper-right rim so it contrasts cleanly against the background
                val sx = cx + radius * 0.88f
                val sy = cy - radius * 0.88f
                drawLine(
                    color = sparkleColor,
                    start = Offset(sx - sparkleRadius, sy),
                    end = Offset(sx + sparkleRadius, sy),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = sparkleColor,
                    start = Offset(sx, sy - sparkleRadius),
                    end = Offset(sx, sy + sparkleRadius),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private suspend fun playQuickBlink(
    leftEyeY: Animatable<Float, *>,
    rightEyeY: Animatable<Float, *>
) {
    coroutineScopeLaunch {
        launch {
            leftEyeY.animateTo(0.14f, tween(durationMillis = 75, easing = FastOutSlowInEasing))
            leftEyeY.animateTo(1f, tween(durationMillis = 105, easing = FastOutSlowInEasing))
        }
        launch {
            rightEyeY.animateTo(0.14f, tween(durationMillis = 75, easing = FastOutSlowInEasing))
            rightEyeY.animateTo(1f, tween(durationMillis = 105, easing = FastOutSlowInEasing))
        }
    }
}

private suspend fun playWink(
    eyeY: Animatable<Float, *>,
    tiltDeg: Animatable<Float, *>,
    tiltSign: Float
) {
    coroutineScopeLaunch {
        launch {
            eyeY.animateTo(0.12f, tween(durationMillis = 100, easing = FastOutSlowInEasing))
            delay(140L)
            eyeY.animateTo(1f, tween(durationMillis = 130, easing = FastOutSlowInEasing))
        }
        launch {
            tiltDeg.animateTo(3.5f * tiltSign, tween(durationMillis = 110, easing = FastOutSlowInEasing))
            delay(120L)
            tiltDeg.animateTo(0f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
        }
    }
}

private suspend fun playTwinkle(
    twinkleProgress: Animatable<Float, *>,
    leftEyeY: Animatable<Float, *>,
    rightEyeY: Animatable<Float, *>
) {
    coroutineScopeLaunch {
        launch {
            twinkleProgress.snapTo(0f)
            twinkleProgress.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
            twinkleProgress.snapTo(0f)
        }
        launch {
            leftEyeY.animateTo(1.18f, tween(durationMillis = 150, easing = FastOutSlowInEasing))
            leftEyeY.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
        }
        launch {
            rightEyeY.animateTo(1.18f, tween(durationMillis = 150, easing = FastOutSlowInEasing))
            rightEyeY.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
        }
    }
}

private suspend fun coroutineScopeLaunch(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
    kotlinx.coroutines.coroutineScope(block)
}
