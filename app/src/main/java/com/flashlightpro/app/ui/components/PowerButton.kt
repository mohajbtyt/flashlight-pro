package com.flashlightpro.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.flashlightpro.app.ui.theme.LocalBrandColors

/**
 * The main ON/OFF control. It animates only while changing state, so a lit torch
 * costs no frames.
 */
@Composable
fun PowerButton(
    isOn: Boolean,
    enabled: Boolean,
    description: String,
    diameter: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandColors.current
    val glow by animateFloatAsState(if (isOn) 1f else 0f, tween(350), label = "glow")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(100), label = "press")
    val symbol by animateColorAsState(
        when {
            isOn -> Color.White
            enabled -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline
        },
        tween(250),
        label = "symbol",
    )

    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2
            if (glow > 0f) {
                drawCircle(
                    Brush.radialGradient(
                        0.55f to brand.accentStart.copy(alpha = 0.55f * glow),
                        0.75f to brand.accentEnd.copy(alpha = 0.25f * glow),
                        1f to brand.accentEnd.copy(alpha = 0f),
                        center = center,
                        radius = radius,
                    ),
                )
            }
        }
        Box(
            Modifier
                .size(diameter * 0.74f)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { contentDescription = description },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2
                drawCircle(Brush.verticalGradient(listOf(brand.buttonTop, brand.buttonBottom)))
                if (glow > 0f) {
                    drawCircle(
                        Brush.linearGradient(listOf(brand.accentStart, brand.accentEnd)),
                        alpha = glow,
                    )
                }
                val ringWidth = radius * 0.035f
                drawCircle(
                    color = if (isOn) Color.White.copy(alpha = 0.55f) else brand.ring,
                    radius = radius - ringWidth,
                    style = Stroke(ringWidth),
                )

                // Power symbol: an open ring with a stem through the gap.
                val arcRadius = radius * 0.3f
                val width = radius * 0.085f
                drawArc(
                    color = symbol,
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                    size = Size(arcRadius * 2, arcRadius * 2),
                    style = Stroke(width, cap = StrokeCap.Round),
                )
                drawLine(
                    color = symbol,
                    start = Offset(center.x, center.y - arcRadius * 1.3f),
                    end = Offset(center.x, center.y - arcRadius * 0.2f),
                    strokeWidth = width,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
