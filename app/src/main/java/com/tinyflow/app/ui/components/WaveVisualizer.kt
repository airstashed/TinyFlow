package com.tinyflow.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tinyflow.app.service.DictationPhase
import com.tinyflow.app.ui.theme.BurntTerracotta
import com.tinyflow.app.ui.theme.OffWhite
import com.tinyflow.app.ui.theme.TinyFlowColors

/**
 * Custom 3-primitive TinyFlow geometric mark:
 * Two short rounded vertical pill bars flanking an elevated circular dot.
 */
@Composable
fun TinyFlowLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    barColor: Color = TinyFlowColors.current.textPrimary,
    dotColor: Color = BurntTerracotta
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        val barWidth = s * (5f / 24f)
        val barHeight = s * (10.5f / 24f)
        val barTop = s * (9.5f / 24f)
        val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

        // Left pill bar
        drawRoundRect(
            color = barColor,
            topLeft = Offset(s * (3f / 24f), barTop),
            size = Size(barWidth, barHeight),
            cornerRadius = barRadius
        )
        // Right pill bar
        drawRoundRect(
            color = barColor,
            topLeft = Offset(s * (16f / 24f), barTop),
            size = Size(barWidth, barHeight),
            cornerRadius = barRadius
        )
        // Elevated center circular accent dot
        drawCircle(
            color = dotColor,
            radius = s * (3.5f / 24f),
            center = Offset(s * 0.5f, s * (7.5f / 24f))
        )
    }
}

/**
 * Tactile flat squircle dictation trigger — zero neon glow or heavy shadow.
 */
@Composable
fun TactileMicButton(
    phase: DictationPhase,
    amplitude: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = TinyFlowColors.current
    val isListening = phase == DictationPhase.LISTENING
    val isBusy = phase == DictationPhase.PREPARING || phase == DictationPhase.PROCESSING

    val bgColor by animateColorAsState(
        targetValue = if (isListening) palette.accent else palette.overlayBg,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.8f),
        label = "micBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isListening) palette.accent else palette.overlayBorder,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.8f),
        label = "micBorder"
    )

    val amp by animateFloatAsState(
        targetValue = if (isListening) amplitude.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = 380f, dampingRatio = 0.7f),
        label = "micAmp"
    )

    Box(
        modifier = modifier
            .size(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !isBusy,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            isBusy -> CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = OffWhite,
                strokeWidth = 2.dp
            )
            isListening -> {
                // Minimal 4-bar waveform inside active button
                Canvas(modifier = Modifier.size(width = 24.dp, height = 18.dp)) {
                    val barW = 3.dp.toPx()
                    val gap = (size.width - barW * 4f) / 3f
                    val weights = floatArrayOf(0.55f, 1.0f, 0.8f, 0.45f)
                    val maxH = size.height
                    for (i in 0..3) {
                        val h = (4.dp.toPx() + (maxH - 4.dp.toPx()) * (0.18f + amp * 0.82f) * weights[i])
                            .coerceAtMost(maxH)
                        val x = i * (barW + gap)
                        val y = (maxH - h) / 2f
                        drawRoundRect(
                            color = OffWhite,
                            topLeft = Offset(x, y),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }
            }
            else -> Icon(
                imageVector = if (phase == DictationPhase.DONE) Icons.Rounded.Check else Icons.Rounded.Mic,
                contentDescription = "Start dictation",
                tint = OffWhite,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
