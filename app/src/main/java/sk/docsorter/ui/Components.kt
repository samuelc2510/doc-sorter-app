package sk.docsorter.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Oranžová hlavička s jemne „plávajúcimi“ kruhmi v pozadí. */
@Composable
fun BrandHeaderBox(content: @Composable BoxScope.() -> Unit) {
    val t = rememberInfiniteTransition(label = "header")
    val drift = t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(BrandGradient)
            .drawBehind {
                val d = drift.value
                drawCircle(
                    Color.White.copy(alpha = 0.10f), radius = size.height * 0.9f,
                    center = Offset(size.width * (0.95f - 0.06f * d), size.height * (0.05f + 0.10f * d)),
                )
                drawCircle(
                    Color.White.copy(alpha = 0.06f), radius = size.height * 0.6f,
                    center = Offset(size.width * (0.02f + 0.08f * d), size.height * (1.0f - 0.10f * d)),
                )
                drawCircle(
                    Color.White.copy(alpha = 0.05f), radius = size.height * 0.25f,
                    center = Offset(size.width * (0.55f + 0.10f * d), size.height * 0.2f),
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        content = content,
    )
}

/** Ozubené koliesko vpravo hore; žltá bodka signalizuje dostupnú aktualizáciu. */
@Composable
fun SettingsButton(badge: Boolean, onClick: () -> Unit) {
    Box {
        IconButton(onClick = onClick) {
            Icon(Icons.Filled.Settings, contentDescription = "Nastavenia", tint = Color.White)
        }
        if (badge) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFEB3B)),
            )
        }
    }
}

/** Jemné vznášanie hore-dole (logo, ilustrácie). */
@Composable
fun Modifier.floating(amplitude: Dp = 6.dp, durationMs: Int = 2200): Modifier {
    val t = rememberInfiniteTransition(label = "float")
    val dy = t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMs, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dy",
    )
    return this.graphicsLayer { translationY = -dy.value * amplitude.toPx() }
}

/** Jemné pulzovanie (pozýva na ťuknutie). */
@Composable
fun Modifier.pulsing(enabled: Boolean, scale: Float = 1.03f): Modifier {
    if (!enabled) return this
    val t = rememberInfiniteTransition(label = "pulse")
    val s = t.animateFloat(
        initialValue = 1f,
        targetValue = scale,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "s",
    )
    return this.graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** Položka sa pri prvom zobrazení plynulo objaví (pri opätovnom scrollovaní sa neanimuje). */
@Composable
fun AppearAnimated(key: Any, seen: MutableSet<Any>, content: @Composable () -> Unit) {
    val animate = remember(key) { seen.add(key) }
    if (!animate) {
        content()
        return
    }
    val state = remember(key) { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 6 },
    ) { content() }
}
