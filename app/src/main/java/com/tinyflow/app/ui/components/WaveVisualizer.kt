package com.tinyflow.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.tinyflow.app.service.DictationPhase
import com.tinyflow.app.ui.theme.AccentAmber
import com.tinyflow.app.ui.theme.BrandCyan
import com.tinyflow.app.ui.theme.BrandIndigo
import com.tinyflow.app.ui.theme.BrandIndigoLight

@Composable
fun MicOrb(
    phase: DictationPhase,
    amplitude: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val smoothedAmp by animateFloatAsState(
        targetValue = if (phase == DictationPhase.LISTENING) amplitude else 0f,
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.65f),
        label = "micAmplitude"
    )

    val isListening = phase == DictationPhase.LISTENING
    val isBusy = phase == DictationPhase.PREPARING || phase == DictationPhase.PROCESSING

    val orbBrush = when (phase) {
        DictationPhase.LISTENING -> Brush.linearGradient(listOf(BrandIndigo, BrandCyan))
        DictationPhase.PROCESSING -> Brush.linearGradient(listOf(AccentAmber, Color(0xFFD97706)))
        else -> Brush.linearGradient(listOf(BrandIndigo, BrandIndigoLight))
    }

    Box(
        modifier = modifier.size(164.dp),
        contentAlignment = Alignment.Center
    ) {
        // Animated outer pulse rings
        Canvas(modifier = Modifier.size(164.dp)) {
            val baseRadius = 46.dp.toPx()
            if (isListening || smoothedAmp > 0.01f) {
                val r1 = baseRadius + 14.dp.toPx() + (smoothedAmp * 20.dp.toPx())
                val r2 = baseRadius + 24.dp.toPx() + (smoothedAmp * 34.dp.toPx())
                drawCircle(
                    color = BrandCyan.copy(alpha = 0.30f + smoothedAmp * 0.25f),
                    radius = r1,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = BrandIndigoLight.copy(alpha = 0.14f + smoothedAmp * 0.18f),
                    radius = r2
                )
            } else {
                drawCircle(
                    color = BrandIndigoLight.copy(alpha = 0.12f),
                    radius = baseRadius + 12.dp.toPx(),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        // Core interactive mic orb
        Box(
            modifier = Modifier
                .size((86f + smoothedAmp * 8f).dp)
                .shadow(
                    elevation = if (isListening) 20.dp else 12.dp,
                    shape = CircleShape,
                    ambientColor = if (isListening) BrandCyan else BrandIndigo,
                    spotColor = if (isListening) BrandCyan else BrandIndigo
                )
                .clip(CircleShape)
                .background(orbBrush)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !isBusy,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(34.dp),
                    color = Color.White,
                    strokeWidth = 3.dp
                )
            } else {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isListening) "Stop dictation" else "Start dictation",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}
