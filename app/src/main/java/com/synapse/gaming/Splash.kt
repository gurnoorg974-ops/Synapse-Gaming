package com.synapse.gaming

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val Neon: Color get() = ThemeState.pack.accent
private val NeonYellow: Color get() = ThemeState.pack.primary
private val NeonPink: Color get() = ThemeState.pack.accent2

// Root: app with a soft background glow, splash on top
@Composable
fun SynapseApp() {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    Box(Modifier.fillMaxSize().background(SynBg)) {
        AuroraBackground()
        SynapseMain()
        AnimatedVisibility(visible = showSplash, exit = fadeOut(tween(600))) {
            SplashScreen { showSplash = false }
        }
    }
}

// Two faint color glows in the corners (follows the chosen theme)
@Composable
fun AuroraBackground() {
    val a1 = ThemeState.pack.accent.copy(alpha = 0.16f)
    val a2 = ThemeState.pack.accent2.copy(alpha = 0.15f)
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val a = Offset(w * 0.95f, h * 0.05f)
        val b = Offset(w * 0.05f, h * 0.95f)
        drawCircle(
            brush = Brush.radialGradient(colors = listOf(a1, Color.Transparent), center = a, radius = w * 0.9f),
            radius = w * 0.9f, center = a
        )
        drawCircle(
            brush = Brush.radialGradient(colors = listOf(a2, Color.Transparent), center = b, radius = w * 0.9f),
            radius = w * 0.9f, center = b
        )
    }
}

// The S mark (same shape as the app icon) with a chromatic split
private val SPoints = listOf(
    33f to 29f, 68f to 29f, 75f to 36f, 75f to 39f, 43f to 39f, 43f to 49f, 75f to 49f,
    75f to 79f, 40f to 79f, 33f to 72f, 33f to 69f, 65f to 69f, 65f to 59f, 33f to 59f
)

@Composable
fun GalaxyLogo(logoSize: Dp, glitch: Float = 0f, modifier: Modifier = Modifier) {
    val pink = NeonPink
    val cyan = Neon
    val yellow = NeonYellow
    Canvas(modifier.size(logoSize)) {
        val s = size.minDimension
        val u = s / 64f
        val c = center
        val path = Path().apply {
            SPoints.forEachIndexed { i, (x, y) ->
                val px = c.x + (x - 54f) * u
                val py = c.y + (y - 54f) * u
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawCircle(
            brush = Brush.radialGradient(colors = listOf(cyan.copy(alpha = 0.2f), Color.Transparent), center = c, radius = s * 0.6f),
            radius = s * 0.6f, center = c
        )
        val d = s * (0.03f + 0.10f * glitch)
        translate(d, -d * 0.4f) { drawPath(path, pink.copy(alpha = 0.95f)) }
        translate(-d, d * 0.4f) { drawPath(path, cyan.copy(alpha = 0.95f)) }
        drawPath(path, Color.White)
        if (glitch > 0.05f) {
            val top1 = s * 0.30f
            clipRect(0f, top1, size.width, top1 + s * 0.12f) {
                translate(glitch * s * 0.25f, 0f) { drawPath(path, yellow) }
            }
        }
    }
}

private class Neuron(val ang: Float, val dist: Float, val delay: Float)

// Smooth 0..1 ramp between two points of the timeline
private fun seg(p: Float, a: Float, b: Float): Float {
    val x = ((p - a) / (b - a)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

// Splash: a network of neurons wakes up, signals race to the center, the S lights up,
// the name types in, and a soft ripple spreads out.
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val neurons = remember {
        val r = java.util.Random(5)
        List(12) { i ->
            Neuron(
                ang = (i / 12f) * 6.2831855f + r.nextFloat() * 0.35f,
                dist = 0.7f + r.nextFloat() * 0.5f,
                delay = r.nextFloat()
            )
        }
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(2600, easing = LinearEasing))
        delay(450)
        onDone()
    }

    val p = progress.value
    val logoIn = seg(p, 0.62f, 0.78f)
    val accent = Neon
    val accent2 = NeonPink
    val primary = NeonYellow

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF05050A), SynBg)))
    ) {
        AuroraBackground()
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f - 60.dp.toPx())
            val rad = min(size.width, size.height) * 0.36f
            val pts = neurons.map { n ->
                Offset(c.x + cos(n.ang) * n.dist * rad, c.y + sin(n.ang) * n.dist * rad)
            }
            val line = 1.5.dp.toPx()

            // connections between neighbours
            for (i in pts.indices) {
                val grow = seg(p, 0.05f + neurons[i].delay * 0.2f, 0.35f + neurons[i].delay * 0.2f)
                drawLine(accent.copy(alpha = 0.22f * grow), pts[i], pts[(i + 1) % pts.size], strokeWidth = line)
            }
            // spokes, signal pulses and the neurons themselves
            for (i in pts.indices) {
                val n = neurons[i]
                val grow = seg(p, 0.05f + n.delay * 0.2f, 0.35f + n.delay * 0.2f)
                drawLine(accent.copy(alpha = 0.3f * grow), pts[i], lerp(pts[i], c, grow), strokeWidth = line)
                drawCircle(accent.copy(alpha = 0.18f * grow), 9.dp.toPx() * grow, pts[i])
                drawCircle(accent.copy(alpha = grow), 3.5.dp.toPx() * grow, pts[i])

                val tp = seg(p, 0.30f + n.delay * 0.22f, 0.66f)
                if (tp > 0f && tp < 1f) {
                    for (k in 0..3) {
                        val t = (tp - k * 0.05f).coerceAtLeast(0f)
                        val a = (1f - k * 0.28f) * (1f - tp * 0.3f)
                        drawCircle(
                            (if (k == 0) Color.White else accent2).copy(alpha = a.coerceIn(0f, 1f)),
                            (4f - k * 0.7f).dp.toPx(), lerp(pts[i], c, t)
                        )
                    }
                }
            }

            // soft flash when the signals arrive
            val rise = seg(p, 0.62f, 0.7f)
            val flash = 0.22f * rise * (1f - seg(p, 0.7f, 0.92f))
            if (flash > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = flash), Color.Transparent), center = c, radius = rad
                    ),
                    radius = rad, center = c
                )
            }
            // ripple
            val rp = seg(p, 0.66f, 1f)
            if (rp > 0f && rp < 1f) {
                drawCircle(
                    accent2.copy(alpha = 0.5f * (1f - rp)), radius = rp * rad * 1.9f, center = c,
                    style = Stroke(width = 2.5.dp.toPx())
                )
                drawCircle(
                    accent.copy(alpha = 0.35f * (1f - rp)), radius = rp * rad * 1.4f, center = c,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            GalaxyLogo(
                170.dp, 0f,
                Modifier.graphicsLayer {
                    alpha = logoIn
                    scaleX = 0.6f + 0.4f * logoIn
                    scaleY = 0.6f + 0.4f * logoIn
                }
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                "SYNAPSE".forEachIndexed { i, ch ->
                    val a = seg(p, 0.74f + i * 0.025f, 0.82f + i * 0.025f)
                    Text(
                        ch.toString(), color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.graphicsLayer {
                            alpha = a
                            translationY = (1f - a) * 18f
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "GAMING", color = primary, fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 16.sp,
                modifier = Modifier.graphicsLayer { alpha = seg(p, 0.9f, 1f) }
            )
            Spacer(Modifier.height(14.dp))
            Text(
                MOTTO.uppercase(), color = SynMuted, fontSize = 11.sp, letterSpacing = 4.sp,
                modifier = Modifier.graphicsLayer { alpha = seg(p, 0.93f, 1f) }
            )
        }
    }
}
