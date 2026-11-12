package com.zouhu.speedlimit.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zouhu.speedlimit.domain.engine.TrafficLightResolver
import com.zouhu.speedlimit.domain.model.TrafficLightInfo
import com.zouhu.speedlimit.domain.model.TrafficLightState
import com.zouhu.speedlimit.ui.theme.LocalSlmColors
import kotlinx.coroutines.delay

private val SlmEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun TrafficLightCapsule(
    info: TrafficLightInfo?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = LocalSlmColors.current
    var nowMs by remember(info) { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(info) {
        while (info != null) {
            nowMs = System.currentTimeMillis()
            delay(250)
        }
    }

    val reading = TrafficLightResolver.resolve(info, nowMs)
    val state = reading?.state
    val seconds = reading?.seconds
    val visible = reading != null &&
        info != null && info.distanceM <= 300.0 &&
        state != TrafficLightState.OFF && state != TrafficLightState.UNKNOWN

    val alpha = if (state == TrafficLightState.FLASHING_YELLOW) flashingAlpha() else 1f

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(400)) +
            slideInVertically(tween(550, easing = SlmEase)) { it } +
            expandVertically(tween(550, easing = SlmEase)),
        exit = fadeOut(tween(300)) +
            slideOutVertically(tween(450, easing = SlmEase)) { it } +
            shrinkVertically(tween(450, easing = SlmEase)),
    ) {
        Row(
            modifier = Modifier
                .padding(top = if (compact) 8.dp else 12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.surface)
                .border(1.dp, colors.text.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                .padding(
                    horizontal = if (compact) 13.dp else 16.dp,
                    vertical = if (compact) 8.dp else 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
        ) {
            LightDot(lit = state == TrafficLightState.RED, color = colors.red, alpha = alpha)
            LightDot(
                lit = state == TrafficLightState.YELLOW || state == TrafficLightState.FLASHING_YELLOW,
                color = colors.amber,
                alpha = alpha,
            )
            LightDot(lit = state == TrafficLightState.GREEN, color = colors.green, alpha = alpha)
            if (state != TrafficLightState.FLASHING_YELLOW && seconds != null && seconds > 0) {
                Spacer(Modifier.width(if (compact) 3.dp else 4.dp))
                Text(
                    seconds.toString(),
                    color = colors.text,
                    fontSize = if (compact) 12.5.sp else 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun flashingAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "trafficLightFlash")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "trafficLightFlashAlpha",
    )
    return alpha
}

@Composable
private fun LightDot(
    lit: Boolean,
    color: Color,
    alpha: Float,
) {
    val colors = LocalSlmColors.current
    Box(
        Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (lit) color.copy(alpha = alpha) else colors.text.copy(alpha = 0.12f)),
    )
}
