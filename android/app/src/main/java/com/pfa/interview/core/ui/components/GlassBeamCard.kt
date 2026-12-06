package com.pfa.interview.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.pfa.interview.ui.theme.DeepNavy
import com.pfa.interview.ui.theme.ElectricBlue

/**
 * Frosted card with a slowly rotating gradient border — the Compose equivalent
 * of the web mockup's 4 staggered animated "beam" edges (see auth.css's
 * .beam-t/r/b/l + @keyframes iaBeamT/R/B/L). Used on Login/Register.
 */
@Composable
fun GlassBeamCard(
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "glass_beam")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing)
        ),
        label = "beam_angle"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(DeepNavy.copy(alpha = 0.5f))
            .drawWithContent {
                drawContent()
                rotate(angle) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            listOf(Color.Transparent, ElectricBlue, Color.Transparent)
                        ),
                        style = Stroke(width = 2.dp.toPx()),
                        cornerRadius = CornerRadius(cornerRadius.toPx())
                    )
                }
            },
        content = content
    )
}
