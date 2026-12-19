package app.salahreminder.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Particle(val angle: Float, val speed: Float, val color: Color, val size: Float)

private fun DrawScope.drawStarShape(c: Offset, r: Float, color: Color, alpha: Float) {
    val p = Path()
    for (i in 0 until 10) {
        val a = Math.PI / 5 * i - Math.PI / 2; val rad = if (i % 2 == 0) r else r * 0.45f
        val x = (c.x + rad * cos(a)).toFloat(); val y = (c.y + rad * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); drawPath(p, color, alpha = alpha)
}

/**
 * Joyful reward when a child confirms a prayer: a burst of colourful stars, a bouncing "Well done!" card and a gentle
 * haptic tap. Increment [trigger] to play it. If the phone has animations turned off, it shows the message only.
 * It is encouragement only: there is no sound, no timer and nothing negative when a prayer is missed.
 */
@Composable
fun CelebrationOverlay(trigger: Int, starsOn: Boolean) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val reduce = remember { runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    val particles = remember {
        val r = Random(7); val cols = listOf(Color(0xFFFFC93C), Color(0xFF3DBE8B), Color(0xFF1E6FE0), Color(0xFFFF6B6B), Color(0xFF7B5CFA))
        List(30) { Particle(r.nextFloat() * 360f, 0.3f + r.nextFloat() * 0.7f, cols[it % cols.size], 10f + r.nextFloat() * 16f) }
    }
    val msgs = listOf(tr("Well done!", "أحسنت!"), tr("Great job, champion!", "ممتاز يا بطل!"), tr("New star!", "نجمة جديدة!"), tr("Wonderful!", "ما شاء الله!"))
    var visible by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val scale by animateFloatAsState(if (visible) 1f else 0.5f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "pop")
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        visible = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        progress.snapTo(0f)
        if (!reduce) progress.animateTo(1f, tween(1600, easing = LinearOutSlowInEasing))
        delay(if (reduce) 1800L else 700L)
        visible = false
    }
    if (visible) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (!reduce) Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.42f); val p = progress.value
            particles.forEach { pt ->
                val d = pt.speed * size.minDimension * 0.62f * p
                val rad = Math.toRadians(pt.angle.toDouble())
                val pos = Offset(c.x + (d * cos(rad)).toFloat(), c.y + (d * sin(rad)).toFloat() + 260f * p * p)
                drawStarShape(pos, pt.size * (1f - 0.4f * p), pt.color, (1f - p * p).coerceIn(0f, 1f))
            }
        }
        Card(Modifier.scale(scale), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(horizontal = 36.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (starsOn) Star(60.dp) else Text("✓", style = MaterialTheme.typography.headlineMedium)
                Text(msgs[trigger % msgs.size], style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            }
        }
    }
}
