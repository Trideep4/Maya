package com.maya.assistant.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class OrbState { IDLE, LISTENING, THINKING, SPEAKING }

@Composable
fun AiOrb(state: OrbState, modifier: Modifier = Modifier, size: Dp = 200.dp) {
    val speed = when (state) {
        OrbState.IDLE -> 3000
        OrbState.LISTENING -> 900
        OrbState.THINKING -> 500
        OrbState.SPEAKING -> 700
    }
    val t = rememberInfiniteTransition(label = "orb")
    val pulse by t.animateFloat(
        initialValue = 0.85f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(speed, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val core = when (state) {
        OrbState.LISTENING -> MayaBlue
        OrbState.THINKING -> Color(0xFFC084FC)
        OrbState.SPEAKING -> Color(0xFF60A5FA)
        OrbState.IDLE -> MayaPurple
    }
    Canvas(modifier.size(size)) {
        val c = Offset(this.size.width / 2, this.size.height / 2)
        val r = this.size.minDimension / 2
        drawCircle(
            Brush.radialGradient(listOf(core.copy(alpha = 0.35f), Color.Transparent), c, r),
            radius = r * pulse, center = c,
        )
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f), core, MayaBg), c, r * 0.6f),
            radius = r * 0.55f * (0.95f + (pulse - 0.85f) * 0.3f), center = c,
        )
    }
}
