package com.example.ui.splash

import android.graphics.BlurMaskFilter
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val EaseExpoOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val EaseQuintOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val EaseLaser = CubicBezierEasing(0.32f, 0f, 0.18f, 1f)

private data class BokehOrb(
    val startXFraction: Float,
    val startYFraction: Float,
    val radiusDp: Float,
    val vxPerSec: Float,
    val vyPerSec: Float,
    val alpha: Float,
    val isHot: Boolean
)

@Composable
fun SanFlixSplashScreen(
    onSplashFinished: () -> Unit
) {
    val density = LocalDensity.current

    // Master animation channels matching exact studio choreography
    val vignetteProgress = remember { Animatable(0f) }
    val flareSliceTime = remember { Animatable(0f) }
    val flareRazorTime = remember { Animatable(0f) }
    val focusPullTime = remember { Animatable(0f) }
    val chromaTime = remember { Animatable(0f) }
    val glintTime = remember { Animatable(0f) }
    val wordmarkTime = remember { Animatable(0f) }
    val proPillTime = remember { Animatable(0f) }
    val captionTime = remember { Animatable(0f) }
    val laserProgress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    // Continuous clock for smooth 60/120fps bokeh orbs & expanding liquid ripples
    var elapsedMs by remember { mutableLongStateOf(0L) }

    // Deterministic cinematic bokeh orb particles
    val bokehOrbs = remember {
        val rng = Random(4207)
        List(24) {
            val depth = rng.nextFloat()
            BokehOrb(
                startXFraction = rng.nextFloat(),
                startYFraction = rng.nextFloat(),
                radiusDp = 1.6f + depth * 9.5f,
                vxPerSec = (rng.nextFloat() - 0.5f) * (9f + depth * 15f),
                vyPerSec = -(7f + depth * 17f),
                alpha = (1f - depth * 0.65f) * (0.16f + rng.nextFloat() * 0.18f),
                isHot = rng.nextFloat() > 0.68f
            )
        }
    }

    // Continuous 3D gentle parallax tilt & orbiting rim specular sweep
    val infiniteTransition = rememberInfiniteTransition(label = "splash_ambient")
    val rimOrbitPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rim_orbit"
    )
    val tiltX by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 5500
                0f at 0 using FastOutSlowInEasing
                3f at 1375 using FastOutSlowInEasing
                -2f at 2750 using FastOutSlowInEasing
                2f at 4125 using FastOutSlowInEasing
                0f at 5500
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "tilt_x"
    )
    val tiltY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 5500
                0f at 0 using FastOutSlowInEasing
                -4f at 1375 using FastOutSlowInEasing
                3f at 2750 using FastOutSlowInEasing
                4f at 4125 using FastOutSlowInEasing
                0f at 5500
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "tilt_y"
    )

    // Synthesize native deep sub-bass cinema thud + anamorphic glass shimmer
    var activeAudioTrack by remember { mutableLongStateOf(0L) }
    val audioTrackRef = remember { arrayOfNulls<AudioTrack>(1) }
    DisposableEffect(Unit) {
        onDispose {
            try {
                audioTrackRef[0]?.stop()
                audioTrackRef[0]?.release()
                audioTrackRef[0] = null
            } catch (_: Exception) {
            }
        }
    }

    // Frame-synced bokeh & liquid ripple timer
    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                elapsedMs = (frameNanos - startNanos) / 1_000_000L
            }
        }
    }

    // Master Studio Animation & Audio Timeline
    LaunchedEffect(Unit) {
        // Synthesize and fire cinema intro sound on background dispatcher
        launch(Dispatchers.Default) {
            try {
                val track = buildAndPlayCinemaIntroAudio()
                audioTrackRef[0] = track
                activeAudioTrack = System.currentTimeMillis()
            } catch (_: Exception) {
            }
        }

        // Studio Ambient Vignette (delay 200ms, 1400ms)
        launch {
            delay(200)
            vignetteProgress.animateTo(1f, tween(1400, easing = FastOutSlowInEasing))
        }

        // 1. Anamorphic Horizontal Lens Flare (delay 80ms)
        launch {
            delay(80)
            flareSliceTime.animateTo(1f, tween(1450, easing = EaseExpoOut))
        }
        launch {
            delay(80)
            flareRazorTime.animateTo(1f, tween(1350, easing = EaseExpoOut))
        }

        // 2. Optical Focus Pull + Chromatic Aberration Snap (delay 160ms)
        launch {
            delay(160)
            focusPullTime.animateTo(1f, tween(950, easing = EaseExpoOut))
        }
        launch {
            delay(160)
            chromaTime.animateTo(1f, tween(880, easing = EaseExpoOut))
        }

        // 3. Silky Liquid Specular Glint Sweep (delay 920ms, 1150ms)
        launch {
            delay(920)
            glintTime.animateTo(1f, tween(1150, easing = EaseQuintOut))
        }

        // 4. Kinetic Expanding Typography (delay 880ms / 1150ms / 1280ms)
        launch {
            delay(880)
            wordmarkTime.animateTo(1f, tween(850, easing = EaseExpoOut))
        }
        launch {
            delay(1150)
            proPillTime.animateTo(1f, tween(650, easing = EaseQuintOut))
        }
        launch {
            delay(1280)
            captionTime.animateTo(1f, tween(800, easing = EaseExpoOut))
        }

        // 5. Tapered Bottom Laser Progress Indicator (delay 150ms, 2400ms)
        launch {
            delay(150)
            laserProgress.animateTo(1f, tween(2400, easing = EaseLaser))
        }

        // Hold crisp final beat briefly, then smoothly dissolve into app
        delay(2780)
        exitAlpha.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        onSplashFinished()
    }

    // Derived Focus Pull values (matching exact CSS keyframes)
    val fp = focusPullTime.value
    val logoAlpha = when {
        fp <= 0.45f -> lerp(0f, 0.92f, fp / 0.45f)
        fp <= 0.72f -> lerp(0.92f, 1f, (fp - 0.45f) / 0.27f)
        else -> 1f
    }
    val logoScale = when {
        fp <= 0.45f -> lerp(1.32f, 1.04f, fp / 0.45f)
        fp <= 0.72f -> lerp(1.04f, 0.985f, (fp - 0.45f) / 0.27f)
        else -> lerp(0.985f, 1.0f, (fp - 0.72f) / 0.28f)
    }
    val logoBlurDp = when {
        fp <= 0.45f -> lerp(16f, 4f, fp / 0.45f)
        fp <= 0.72f -> lerp(4f, 0f, (fp - 0.45f) / 0.27f)
        else -> 0f
    }

    // Derived Chromatic Aberration values
    val ct = chromaTime.value
    val chromaAlpha = when {
        ct <= 0.001f -> 0f
        ct <= 0.55f -> lerp(0.85f, 0.55f, ct / 0.55f)
        else -> lerp(0.55f, 0f, (ct - 0.55f) / 0.45f)
    }
    val chromaOffsetX = when {
        ct <= 0.55f -> lerp(14f, 4f, ct / 0.55f)
        else -> lerp(4f, 0f, (ct - 0.55f) / 0.45f)
    }
    val chromaOffsetY = when {
        ct <= 0.55f -> lerp(4f, 1f, ct / 0.55f)
        else -> lerp(1f, 0f, (ct - 0.55f) / 0.45f)
    }
    val chromaScale = when {
        ct <= 0.55f -> lerp(1.06f, 1.01f, ct / 0.55f)
        else -> lerp(1.01f, 1f, (ct - 0.55f) / 0.45f)
    }

    // Derived Anamorphic Lens Flare values
    val fs = flareSliceTime.value
    val flareOuterAlpha = when {
        fs <= 0.28f -> lerp(0f, 1f, fs / 0.28f)
        fs <= 0.65f -> lerp(1f, 0.72f, (fs - 0.28f) / 0.37f)
        else -> lerp(0.72f, 0.16f, (fs - 0.65f) / 0.35f)
    }
    val flareOuterScaleX = when {
        fs <= 0.28f -> lerp(0.04f, 1.08f, fs / 0.28f)
        fs <= 0.65f -> lerp(1.08f, 0.95f, (fs - 0.28f) / 0.37f)
        else -> lerp(0.95f, 0.65f, (fs - 0.65f) / 0.35f)
    }
    val flareOuterScaleY = when {
        fs <= 0.28f -> lerp(2.2f, 1.0f, fs / 0.28f)
        fs <= 0.65f -> lerp(1.0f, 0.85f, (fs - 0.28f) / 0.37f)
        else -> lerp(0.85f, 0.6f, (fs - 0.65f) / 0.35f)
    }

    val fr = flareRazorTime.value
    val flareRazorAlpha = when {
        fr <= 0.25f -> lerp(0f, 1f, fr / 0.25f)
        fr <= 0.55f -> lerp(1f, 0.85f, (fr - 0.25f) / 0.30f)
        else -> lerp(0.85f, 0f, (fr - 0.55f) / 0.45f)
    }
    val flareRazorScaleX = when {
        fr <= 0.25f -> lerp(0.02f, 1.12f, fr / 0.25f)
        fr <= 0.55f -> lerp(1.12f, 0.8f, (fr - 0.25f) / 0.30f)
        else -> lerp(0.8f, 0.2f, (fr - 0.55f) / 0.45f)
    }

    // Derived Kinetic Typography values
    val wt = wordmarkTime.value
    val pt = proPillTime.value
    val proPillScale = if (pt <= 0.75f) {
        lerp(0.70f, 1.05f, pt / 0.75f)
    } else {
        lerp(1.05f, 1.0f, (pt - 0.75f) / 0.25f)
    }
    val capT = captionTime.value

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .alpha(exitAlpha.value)
            .testTag("sanflix_splash_screen")
    ) {
        val isLargeScreen = maxWidth >= 600.dp
        val logoBoxSize = if (isLargeScreen) 176.dp else 152.dp
        val logoCornerDp = if (isLargeScreen) 42.dp else 36.dp

        // LAYER 0 + 1 + 2: Studio Ambient Vignette, Depth-of-Field Bokeh Orbs, Liquid Ripples & Anamorphic Lens Flare
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.44f
            val maxDim = max(size.width, size.height)

            // 0. Studio Ambient Vignette
            val vigAlpha = vignetteProgress.value
            if (vigAlpha > 0.001f) {
                val vigScale = lerp(0.85f, 1f, vigAlpha)
                drawRect(
                    brush = Brush.radialGradient(
                        0.00f to Color(0xFFE50914).copy(alpha = 0.22f * vigAlpha),
                        0.38f to Color(0xFF5A0006).copy(alpha = 0.08f * vigAlpha),
                        0.76f to Color.Black.copy(alpha = 0.96f * vigAlpha),
                        center = Offset(cx, cy),
                        radius = (maxDim * 0.65f) * vigScale
                    )
                )
            }

            // 1. Depth-of-Field Micro-Bokeh Orbs
            val elapsedSec = elapsedMs / 1000f
            for (orb in bokehOrbs) {
                val pad = 20.dp.toPx()
                val spanW = size.width + pad * 2f
                val spanH = size.height + pad * 2f
                val rawX = orb.startXFraction * size.width + orb.vxPerSec * density.density * elapsedSec
                val rawY = orb.startYFraction * size.height + orb.vyPerSec * density.density * elapsedSec
                val x = ((rawX + pad) % spanW + spanW) % spanW - pad
                val y = ((rawY + pad) % spanH + spanH) % spanH - pad
                val r = orb.radiusDp.dp.toPx()

                val orbBrush = if (orb.isHot) {
                    Brush.radialGradient(
                        0.00f to Color(0xFFFF828C).copy(alpha = orb.alpha),
                        0.55f to Color(0xFFE50914).copy(alpha = orb.alpha * 0.55f),
                        1.00f to Color.Transparent,
                        center = Offset(x, y),
                        radius = r
                    )
                } else {
                    Brush.radialGradient(
                        0.00f to Color(0xFFE50914).copy(alpha = orb.alpha),
                        0.60f to Color(0xFF8C000A).copy(alpha = orb.alpha * 0.45f),
                        1.00f to Color.Transparent,
                        center = Offset(x, y),
                        radius = r
                    )
                }
                drawCircle(brush = orbBrush, radius = r, center = Offset(x, y))
            }

            // 2. Twin Expanding Liquid Ripple Shockwaves (triggered at 340ms and 480ms)
            drawLiquidRippleWave(
                center = Offset(cx, cy),
                elapsedSinceTriggerMs = elapsedMs - 340L,
                startRadiusPx = 58.dp.toPx(),
                maxRadiusPx = maxDim * 0.52f,
                initialAlpha = 0.72f,
                initialStrokePx = 2.6.dp.toPx()
            )
            drawLiquidRippleWave(
                center = Offset(cx, cy),
                elapsedSinceTriggerMs = elapsedMs - 480L,
                startRadiusPx = 54.dp.toPx(),
                maxRadiusPx = maxDim * 0.42f,
                initialAlpha = 0.42f,
                initialStrokePx = 1.4.dp.toPx()
            )

            // 3. Anamorphic Horizontal Lens Flare Streak at y = 44%
            if (flareOuterAlpha > 0.005f) {
                val outerW = size.width * 1.55f * flareOuterScaleX
                val outerH = 38.dp.toPx() * flareOuterScaleY
                drawOval(
                    brush = Brush.radialGradient(
                        0.00f to Color(0xFFFF4652).copy(alpha = 0.65f * flareOuterAlpha),
                        0.35f to Color(0xFFE50914).copy(alpha = 0.35f * flareOuterAlpha),
                        0.65f to Color(0xFFB4000C).copy(alpha = 0.08f * flareOuterAlpha),
                        0.85f to Color.Transparent,
                        center = Offset(cx, cy),
                        radius = max(outerW * 0.5f, 1f)
                    ),
                    topLeft = Offset(cx - outerW * 0.5f, cy - outerH * 0.5f),
                    size = Size(outerW, outerH)
                )
            }

            if (flareRazorAlpha > 0.005f) {
                val razorW = size.width * 1.02f * flareRazorScaleX
                val razorH = 2.4.dp.toPx()
                val left = cx - razorW * 0.5f
                val right = cx + razorW * 0.5f

                // Crimson halo around razor core
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.00f to Color.Transparent,
                        0.20f to Color(0xFFE50914).copy(alpha = 0.25f * flareRazorAlpha),
                        0.50f to Color(0xFFFF3B47).copy(alpha = 0.85f * flareRazorAlpha),
                        0.80f to Color(0xFFE50914).copy(alpha = 0.25f * flareRazorAlpha),
                        1.00f to Color.Transparent,
                        startX = left,
                        endX = right
                    ),
                    topLeft = Offset(left, cy - 6.dp.toPx()),
                    size = Size(razorW, 12.dp.toPx())
                )

                // White-hot razor streak
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.00f to Color.Transparent,
                        0.15f to Color(0xFFE50914).copy(alpha = 0.2f * flareRazorAlpha),
                        0.45f to Color(0xFFFFB4B9).copy(alpha = 0.9f * flareRazorAlpha),
                        0.50f to Color.White.copy(alpha = flareRazorAlpha),
                        0.55f to Color(0xFFFFB4B9).copy(alpha = 0.9f * flareRazorAlpha),
                        0.85f to Color(0xFFE50914).copy(alpha = 0.2f * flareRazorAlpha),
                        1.00f to Color.Transparent,
                        startX = left,
                        endX = right
                    ),
                    topLeft = Offset(left, cy - razorH * 0.5f),
                    size = Size(razorW, razorH)
                )
            }
        }

        // MAIN CENTERED STAGE: 3D Metallic Logo + Kinetic Wordmark + Silver Tagline
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // 2. Optical Focus-Pull 3D Metallic Logo Container
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(logoBoxSize + 44.dp)
            ) {
                // Soft ambient crimson halo + deep studio drop shadow behind squircle
                Canvas(
                    modifier = Modifier
                        .size(logoBoxSize + 44.dp)
                        .alpha(logoAlpha)
                ) {
                    val glowRadius = size.minDimension * 0.5f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color(0xFFE50914).copy(alpha = 0.44f),
                            0.52f to Color(0xFFE50914).copy(alpha = 0.16f),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = center
                    )
                }

                // Optical stage with Focus-Pull scale, blur, and subtle 3D parallax breath
                val breathBlend = ((elapsedMs - 1200L).coerceAtLeast(0L) / 400f).coerceIn(0f, 1f)
                val baseStageModifier = Modifier
                    .size(logoBoxSize)
                    .graphicsLayer {
                        alpha = logoAlpha
                        scaleX = logoScale
                        scaleY = logoScale
                        rotationX = tiltX * breathBlend
                        rotationY = tiltY * breathBlend
                        cameraDistance = 16f * density.density
                    }
                    .let { mod ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && logoBlurDp > 0.2f) {
                            mod.blur(logoBlurDp.dp)
                        } else {
                            mod
                        }
                    }
                    .clip(RoundedCornerShape(logoCornerDp))

                Box(modifier = baseStageModifier) {
                    // Primary 3D Metallic SanFlix-Pro Squircle Vector + Chromatic Ghosts + Orbiting Rim + Liquid Glint
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val s = size.minDimension / 240f

                        // Chromatic Aberration Left & Right Ghosts (#00F0FF / #FF1E2D)
                        if (chromaAlpha > 0.01f) {
                            val chromaDxPx = chromaOffsetX.dp.toPx()
                            val chromaDyPx = chromaOffsetY.dp.toPx()
                            withTransform({
                                translate(
                                    left = -chromaDxPx,
                                    top = chromaDyPx
                                )
                                scale(chromaScale, chromaScale, pivot = center)
                            }) {
                                drawChromaticGhost(
                                    scale = s,
                                    color = Color(0xFF00F0FF).copy(alpha = chromaAlpha)
                                )
                            }

                            // Chromatic Aberration Right Ghost (#FF1E2D)
                            withTransform({
                                translate(
                                    left = chromaDxPx,
                                    top = -chromaDyPx
                                )
                                scale(chromaScale, chromaScale, pivot = center)
                            }) {
                                drawChromaticGhost(
                                    scale = s,
                                    color = Color(0xFFFF1E2D).copy(alpha = chromaAlpha)
                                )
                            }
                        }

                        // Primary Razor-Sharp 3D Metallic SanFlix-Pro Sculpture
                        drawPrimarySanFlixLogo(
                            scale = s,
                            rimPhase = rimOrbitPhase,
                            rimVisible = elapsedMs >= 850L
                        )

                        // 3. Silky Liquid Specular Glint Sweep (-24 deg angled light band)
                        val gt = glintTime.value
                        if (gt > 0.001f && gt < 0.999f) {
                            val glintAlpha = when {
                                gt < 0.2f -> lerp(0f, 0.95f, gt / 0.2f)
                                gt > 0.8f -> lerp(0.95f, 0f, (gt - 0.8f) / 0.2f)
                                else -> 0.95f
                            }
                            val bandW = size.width * 0.65f
                            val travelX = lerp(-size.width * 1.4f, size.width * 1.85f, gt)
                            rotate(degrees = 24f, pivot = center) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0.00f to Color.Transparent,
                                        0.30f to Color.White.copy(alpha = 0.06f * glintAlpha),
                                        0.50f to Color.White.copy(alpha = 0.72f * glintAlpha),
                                        0.68f to Color(0xFFFF4652).copy(alpha = 0.20f * glintAlpha),
                                        1.00f to Color.Transparent,
                                        startX = travelX,
                                        endX = travelX + bandW
                                    ),
                                    topLeft = Offset(travelX, -size.height * 0.5f),
                                    size = Size(bandW, size.height * 2f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4. Kinetic Expanding Brand Typography ("SANFLIX" + Crimson "PRO" Pill)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val wordBlurDp = lerp(7f, 0f, wt)
                val wordModifier = Modifier
                    .graphicsLayer {
                        alpha = wt
                        translationY = lerp(10.dp.toPx(), 0f, wt)
                        val sc = lerp(0.95f, 1.0f, wt)
                        scaleX = sc
                        scaleY = sc
                    }
                    .let { mod ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wordBlurDp > 0.2f) {
                            mod.blur(wordBlurDp.dp)
                        } else mod
                    }

                Text(
                    text = "SANFLIX",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = if (isLargeScreen) 38.sp else 32.sp,
                        letterSpacing = lerp(-2.4f, 5.2f, wt).sp,
                        brush = Brush.verticalGradient(
                            0.00f to Color.White,
                            0.55f to Color(0xFFF4F4F7),
                            1.00f to Color(0xFF9E9EA9)
                        )
                    ),
                    modifier = wordModifier
                )

                val proBlurDp = lerp(4f, 0f, pt)
                val proModifier = Modifier
                    .graphicsLayer {
                        alpha = pt
                        scaleX = proPillScale
                        scaleY = proPillScale
                        translationX = lerp((-10).dp.toPx(), 0f, pt)
                    }
                    .let { mod ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && proBlurDp > 0.2f) {
                            mod.blur(proBlurDp.dp)
                        } else mod
                    }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = proModifier
                ) {
                    // Subtle crimson glow behind PRO pill
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                0.0f to Color(0xFFE50914).copy(alpha = 0.65f),
                                1.0f to Color.Transparent,
                                center = center,
                                radius = size.maxDimension * 0.9f
                            ),
                            cornerRadius = CornerRadius(50f, 50f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.linearGradient(
                                    0.00f to Color(0xFFFF3B47),
                                    0.52f to Color(0xFFE50914),
                                    1.00f to Color(0xFF6E0006)
                                )
                            )
                    ) {
                        Text(
                            text = "PRO",
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isLargeScreen) 12.sp else 11.sp,
                                letterSpacing = 2.6.sp,
                                color = Color.White
                            ),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Minimalist Silver Tagline ("PREMIUM STREAMING")
            Text(
                text = "PREMIUM STREAMING",
                style = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (isLargeScreen) 11.sp else 10.sp,
                    letterSpacing = lerp(5.8f, 3.8f, capT).sp,
                    color = Color(0xFFA3A3A3)
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = capT * 0.65f
                    translationY = lerp(5.dp.toPx(), 0f, capT)
                }
            )
        }

        // SLEEK TAPERED BOTTOM LASER PROGRESS INDICATOR
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val barH = 2.2.dp.toPx()
            val barY = size.height - barH - 2.dp.toPx()

            // Subtle track
            drawRect(
                color = Color.White.copy(alpha = 0.06f),
                topLeft = Offset(0f, barY),
                size = Size(size.width, barH)
            )

            val fillW = (size.width * laserProgress.value).coerceAtLeast(0f)
            if (fillW > 1f) {
                // Crimson under-glow along laser bar
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.00f to Color.Transparent,
                        0.30f to Color(0xFF7A0007).copy(alpha = 0.45f),
                        0.85f to Color(0xFFE50914).copy(alpha = 0.85f),
                        1.00f to Color(0xFFFF4D5A),
                        startX = 0f,
                        endX = fillW
                    ),
                    topLeft = Offset(0f, barY - 3.dp.toPx()),
                    size = Size(fillW, barH + 6.dp.toPx())
                )

                // Crisp tapered laser line
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.00f to Color.Transparent,
                        0.25f to Color(0xFF7A0007),
                        0.75f to Color(0xFFE50914),
                        0.94f to Color(0xFFFF4D5A),
                        1.00f to Color.White,
                        startX = 0f,
                        endX = fillW
                    ),
                    topLeft = Offset(0f, barY),
                    size = Size(fillW, barH)
                )

                // Hot glowing white-crimson laser tip orb
                val tipCenter = Offset(fillW, barY + barH * 0.5f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.White,
                        0.35f to Color(0xFFFF4D5A).copy(alpha = 0.9f),
                        0.70f to Color(0xFFE50914).copy(alpha = 0.45f),
                        1.0f to Color.Transparent,
                        center = tipCenter,
                        radius = 12.dp.toPx()
                    ),
                    radius = 12.dp.toPx(),
                    center = tipCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.2.dp.toPx(),
                    center = tipCenter
                )
            }
        }
    }
}

private fun DrawScope.drawLiquidRippleWave(
    center: Offset,
    elapsedSinceTriggerMs: Long,
    startRadiusPx: Float,
    maxRadiusPx: Float,
    initialAlpha: Float,
    initialStrokePx: Float
) {
    if (elapsedSinceTriggerMs < 0L) return
    val frames = elapsedSinceTriggerMs / 16.6667f
    val decayAlpha = initialAlpha * 0.945f.pow(frames)
    if (decayAlpha <= 0.01f) return

    val progress = (1f - 0.945f.pow(frames)).coerceIn(0f, 1f)
    val radius = lerp(startRadiusPx, maxRadiusPx, progress) + frames * 1.1f
    val strokeW = (initialStrokePx * 0.985f.pow(frames)).coerceAtLeast(0.5f)

    // Soft crimson glow ring
    drawCircle(
        color = Color(0xFFE50914).copy(alpha = decayAlpha * 0.42f),
        radius = radius,
        center = center,
        style = Stroke(width = strokeW * 4.2f)
    )
    // Sharp inner liquid edge
    drawCircle(
        color = Color(0xFFFF3B47).copy(alpha = decayAlpha),
        radius = radius,
        center = center,
        style = Stroke(width = strokeW)
    )
}

private fun DrawScope.drawChromaticGhost(scale: Float, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(8f * scale, 8f * scale),
        size = Size(224f * scale, 224f * scale),
        cornerRadius = CornerRadius(49f * scale, 49f * scale),
        style = Stroke(width = 4f * scale),
        blendMode = BlendMode.Screen
    )
    drawPath(
        path = buildUpperSRibbonPath(scale, yOffset = 0f),
        color = color,
        blendMode = BlendMode.Screen
    )
    drawPath(
        path = buildLowerSRibbonPath(scale, yOffset = 0f),
        color = color,
        blendMode = BlendMode.Screen
    )
    drawPath(
        path = buildPlayTrianglePath(scale),
        color = color,
        blendMode = BlendMode.Screen
    )
}

private fun DrawScope.drawPrimarySanFlixLogo(
    scale: Float,
    rimPhase: Float,
    rimVisible: Boolean
) {
    // 1. Pitch-Black Squircle Base
    drawRoundRect(
        color = Color.Black,
        topLeft = Offset(4f * scale, 4f * scale),
        size = Size(232f * scale, 232f * scale),
        cornerRadius = CornerRadius(52f * scale, 52f * scale)
    )

    // 2. Subtle Liquid Glass Upper Sheath
    val glassPath = Path().apply {
        moveTo(14f * scale, 56f * scale)
        cubicTo(14f * scale, 32f * scale, 32f * scale, 14f * scale, 56f * scale, 14f * scale)
        lineTo(184f * scale, 14f * scale)
        cubicTo(208f * scale, 14f * scale, 226f * scale, 32f * scale, 226f * scale, 56f * scale)
        lineTo(226f * scale, 105f * scale)
        cubicTo(165f * scale, 122f * scale, 75f * scale, 122f * scale, 14f * scale, 105f * scale)
        close()
    }
    drawPath(
        path = glassPath,
        brush = Brush.verticalGradient(
            0.00f to Color.White.copy(alpha = 0.14f),
            0.45f to Color.White.copy(alpha = 0.02f),
            1.00f to Color.Transparent,
            startY = 14f * scale,
            endY = 122f * scale
        )
    )

    // 3. Outer Chrome-Crimson Squircle Frame with Neon Glow
    val frameRect = Rect(8f * scale, 8f * scale, 232f * scale, 232f * scale)
    val framePath = Path().apply {
        addRoundRect(RoundRect(frameRect, CornerRadius(49f * scale, 49f * scale)))
    }

    drawBlurredStroke(
        path = framePath,
        color = Color(0xFFE50914).copy(alpha = 0.65f),
        strokeWidth = 6.5f * scale,
        blurRadius = 6f * scale
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            0.00f to Color.White,
            0.15f to Color(0xFFFF4754),
            0.50f to Color(0xFF7A0007),
            0.80f to Color(0xFFE50914),
            0.94f to Color(0xFFFFB3B8),
            1.00f to Color(0xFF360003),
            start = Offset(8f * scale, 8f * scale),
            end = Offset(232f * scale, 232f * scale)
        ),
        topLeft = Offset(8f * scale, 8f * scale),
        size = Size(224f * scale, 224f * scale),
        cornerRadius = CornerRadius(49f * scale, 49f * scale),
        style = Stroke(width = 4.5f * scale)
    )

    // 4. Continuous Traveling Specular Rim-Light Pulse along Squircle Border
    if (rimVisible) {
        val measure = PathMeasure()
        measure.setPath(framePath, forceClosed = true)
        val totalLen = measure.length
        val segLen = totalLen * 0.20f
        val head = rimPhase * totalLen
        val tail = head - segLen
        val orbitSegment = Path()
        if (tail >= 0f) {
            measure.getSegment(tail, head, orbitSegment, startWithMoveTo = true)
        } else {
            measure.getSegment(totalLen + tail, totalLen, orbitSegment, startWithMoveTo = true)
            measure.getSegment(0f, head, orbitSegment, startWithMoveTo = true)
        }
        val orbitAlpha = when {
            rimPhase < 0.12f -> rimPhase / 0.12f
            rimPhase > 0.88f -> (1f - rimPhase) / 0.12f
            else -> 1f
        }
        drawBlurredStroke(
            path = orbitSegment,
            color = Color.White.copy(alpha = 0.85f * orbitAlpha),
            strokeWidth = 4.5f * scale,
            blurRadius = 5f * scale
        )
        drawPath(
            path = orbitSegment,
            color = Color.White.copy(alpha = 0.95f * orbitAlpha),
            style = Stroke(width = 2.8f * scale, cap = StrokeCap.Round)
        )
    }

    // 5. 3D Metallic "S" Ribbon Sculpture + Central Play Triangle
    val upperDepthPath = buildUpperSRibbonPath(scale, yOffset = 5f)
    val upperFacePath = buildUpperSRibbonPath(scale, yOffset = 0f)
    val lowerDepthPath = buildLowerSRibbonPath(scale, yOffset = 5f)
    val lowerFacePath = buildLowerSRibbonPath(scale, yOffset = 0f)
    val playPath = buildPlayTrianglePath(scale)

    // Sculpture ambient drop shadow + crimson back-glow
    drawBlurredFill(upperDepthPath, Color(0xFFE50914).copy(alpha = 0.40f), 7f * scale)
    drawBlurredFill(lowerDepthPath, Color(0xFFE50914).copy(alpha = 0.40f), 7f * scale)

    val depthBrush = Brush.linearGradient(
        0.00f to Color(0xFF1F0002),
        0.55f to Color(0xFF610005),
        1.00f to Color(0xFF140001),
        start = Offset(40f * scale, 40f * scale),
        end = Offset(200f * scale, 205f * scale)
    )

    // Upper Ribbon Extrusion & Metallic Face
    drawPath(path = upperDepthPath, brush = depthBrush)
    drawPath(
        path = upperFacePath,
        brush = Brush.linearGradient(
            0.00f to Color(0xFF380003),
            0.22f to Color(0xFF8A0008),
            0.46f to Color(0xFFE50914),
            0.58f to Color(0xFFFF969D),
            0.72f to Color(0xFFE50914),
            1.00f to Color(0xFF420004),
            start = Offset(29f * scale, 19f * scale),
            end = Offset(211f * scale, 149f * scale)
        )
    )
    // Upper Ribbon Razor White Edge
    val upperEdgePath = Path().apply {
        moveTo(186f * scale, 44f * scale)
        cubicTo(149f * scale, 41f * scale, 91f * scale, 40f * scale, 65f * scale, 56f * scale)
        cubicTo(44f * scale, 69f * scale, 44f * scale, 99f * scale, 71f * scale, 115f * scale)
    }
    drawPath(
        path = upperEdgePath,
        color = Color.White.copy(alpha = 0.85f),
        style = Stroke(width = 1.5f * scale, cap = StrokeCap.Round)
    )

    // Lower Ribbon Extrusion & Metallic Face
    drawPath(path = lowerDepthPath, brush = depthBrush)
    drawPath(
        path = lowerFacePath,
        brush = Brush.linearGradient(
            0.00f to Color(0xFF3D0003),
            0.28f to Color(0xFFD40610),
            0.48f to Color(0xFFFFA3AA),
            0.65f to Color(0xFFE50914),
            0.88f to Color(0xFF850007),
            1.00f to Color(0xFF330003),
            start = Offset(34f * scale, 91f * scale),
            end = Offset(211f * scale, 226f * scale)
        )
    )
    // Lower Ribbon Razor White Edge
    val lowerEdgePath = Path().apply {
        moveTo(54f * scale, 195f * scale)
        cubicTo(91f * scale, 197f * scale, 149f * scale, 199f * scale, 175f * scale, 182f * scale)
        cubicTo(195f * scale, 168f * scale, 195f * scale, 138f * scale, 169f * scale, 120f * scale)
    }
    drawPath(
        path = lowerEdgePath,
        color = Color.White.copy(alpha = 0.78f),
        style = Stroke(width = 1.5f * scale, cap = StrokeCap.Round)
    )

    // Central 3D Play Triangle with Crimson Glow + Metallic Fill + Crisp White Edge
    drawBlurredFill(playPath, Color(0xFFE50914).copy(alpha = 0.72f), 6.5f * scale)
    drawPath(
        path = playPath,
        brush = Brush.linearGradient(
            0.00f to Color(0xFFFF8C94),
            0.35f to Color(0xFFE50914),
            0.78f to Color(0xFF850007),
            1.00f to Color(0xFF330003),
            start = Offset(102f * scale, 84f * scale),
            end = Offset(157f * scale, 152f * scale)
        )
    )
    drawPath(
        path = playPath,
        color = Color.White.copy(alpha = 0.90f),
        style = Stroke(width = 1.6f * scale)
    )
}

private fun DrawScope.drawBlurredFill(path: Path, color: Color, blurRadius: Float) {
    drawIntoCanvas { canvas ->
        val frameworkPaint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            style = android.graphics.Paint.Style.FILL
            this.color = color.toArgb()
            maskFilter = BlurMaskFilter(blurRadius.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.nativeCanvas.drawPath(path.asAndroidPath(), frameworkPaint)
    }
}

private fun DrawScope.drawBlurredStroke(
    path: Path,
    color: Color,
    strokeWidth: Float,
    blurRadius: Float
) {
    drawIntoCanvas { canvas ->
        val frameworkPaint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            style = android.graphics.Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            this.strokeCap = android.graphics.Paint.Cap.ROUND
            this.color = color.toArgb()
            maskFilter = BlurMaskFilter(blurRadius.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.nativeCanvas.drawPath(path.asAndroidPath(), frameworkPaint)
    }
}

private fun buildUpperSRibbonPath(s: Float, yOffset: Float): Path = Path().apply {
    val y = yOffset
    moveTo(188f * s, (43f + y) * s)
    cubicTo(150f * s, (40f + y) * s, 90f * s, (39f + y) * s, 64f * s, (55f + y) * s)
    cubicTo(40f * s, (70f + y) * s, 42f * s, (105f + y) * s, 74f * s, (118f + y) * s)
    cubicTo(86f * s, (123f + y) * s, 97f * s, (126f + y) * s, 104f * s, (128f + y) * s)
    cubicTo(80f * s, (113f + y) * s, 76f * s, (86f + y) * s, 100f * s, (76f + y) * s)
    cubicTo(124f * s, (66f + y) * s, 160f * s, (70f + y) * s, 176f * s, (66f + y) * s)
    cubicTo(184f * s, (63f + y) * s, 190f * s, (53f + y) * s, 188f * s, (43f + y) * s)
    close()
}

private fun buildLowerSRibbonPath(s: Float, yOffset: Float): Path = Path().apply {
    val y = yOffset
    moveTo(52f * s, (196f + y) * s)
    cubicTo(90f * s, (198f + y) * s, 150f * s, (200f + y) * s, 176f * s, (183f + y) * s)
    cubicTo(200f * s, (167f + y) * s, 199f * s, (131f + y) * s, 166f * s, (117f + y) * s)
    cubicTo(152f * s, (111f + y) * s, 140f * s, (108f + y) * s, 132f * s, (106f + y) * s)
    cubicTo(158f * s, (121f + y) * s, 163f * s, (150f + y) * s, 138f * s, (161f + y) * s)
    cubicTo(114f * s, (172f + y) * s, 78f * s, (167f + y) * s, 62f * s, (172f + y) * s)
    cubicTo(54f * s, (175f + y) * s, 49f * s, (186f + y) * s, 52f * s, (196f + y) * s)
    close()
}

private fun buildPlayTrianglePath(s: Float): Path = Path().apply {
    moveTo(102f * s, 89f * s)
    cubicTo(102f * s, 85.2f * s, 106.5f * s, 83f * s, 109.8f * s, 85f * s)
    lineTo(154f * s, 113.2f * s)
    cubicTo(157.2f * s, 115.2f * s, 157.2f * s, 119.8f * s, 154f * s, 121.8f * s)
    lineTo(109.8f * s, 150f * s)
    cubicTo(106.5f * s, 152f * s, 102f * s, 149.8f * s, 102f * s, 146f * s)
    close()
}

private fun lerp(start: Float, end: Float, fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    return start + (end - start) * f
}

/**
 * Synthesizes the exact deep sub-bass cinema thud (135Hz -> 32Hz) +
 * anamorphic glass shimmer (880Hz->1760Hz sine & 1318.5Hz->2637Hz triangle)
 * directly to a native Android AudioTrack without needing any external audio files.
 */
private fun buildAndPlayCinemaIntroAudio(): AudioTrack? {
    val sampleRate = 44_100
    val durationSec = 1.85
    val numSamples = (sampleRate * durationSec).toInt()
    val pcm = ShortArray(numSamples)

    var subPhase = 0.0
    var shim1Phase = 0.0
    var shim2Phase = 0.0
    val twoPi = 2.0 * PI

    for (i in 0 until numSamples) {
        val t = i.toDouble() / sampleRate
        var sample = 0.0

        // 1. Deep Sub-Bass Cinema Thud (t = 0.22s..1.80s, freq 135Hz -> 32Hz)
        if (t in 0.22..1.80) {
            val u = ((t - 0.22) / 1.13).coerceIn(0.0, 1.0)
            val freq = 135.0 * (32.0 / 135.0).pow(u)
            subPhase += twoPi * freq / sampleRate
            val env = if (t < 0.28) {
                ((t - 0.22) / 0.06) * 0.35
            } else {
                0.35 * exp(-3.8 * (t - 0.28))
            }
            sample += sin(subPhase) * env
        }

        // 2. Anamorphic High-Tech Glass Shimmer (t = 0.12s..1.70s)
        if (t in 0.12..1.70) {
            val u = ((t - 0.12) / 1.03).coerceIn(0.0, 1.0)
            val f1 = 880.0 * 2.0.pow(u)
            val f2 = 1318.5 * 2.0.pow(u)
            shim1Phase += twoPi * f1 / sampleRate
            shim2Phase += twoPi * f2 / sampleRate
            val env = if (t < 0.35) {
                ((t - 0.12) / 0.23) * 0.045
            } else {
                0.045 * exp(-3.4 * (t - 0.35))
            }
            val sineWave = sin(shim1Phase)
            val triWave = (2.0 / PI) * asin(sin(shim2Phase))
            sample += (sineWave + triWave) * env
        }

        val clamped = (sample * 32767.0).coerceIn(-32767.0, 32767.0)
        pcm[i] = clamped.toInt().toShort()
    }

    val bufferBytes = pcm.size * 2
    val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
        )
        .setBufferSizeInBytes(bufferBytes)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

    if (track.state != AudioTrack.STATE_INITIALIZED) {
        track.release()
        return null
    }
    track.write(pcm, 0, pcm.size)
    track.play()
    return track
}
