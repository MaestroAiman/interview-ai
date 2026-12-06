package com.pfa.interview.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pfa.interview.ui.theme.Amber
import com.pfa.interview.ui.theme.Emerald
import com.pfa.interview.ui.theme.NavyBorder
import com.pfa.interview.ui.theme.Rose
import com.pfa.interview.ui.theme.TextPrimary
import com.pfa.interview.ui.theme.TextSecondary

/** A labeled progress bar row for a 0-10 criterion score. Shared by the session
 *  eval sheet and the results screen. */
@Composable
fun CriteriaBarRow(label: String, score: Float) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.width(90.dp)
        )
        LinearProgressIndicator(
            progress = { score / 10f },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = when {
                score >= 7f -> Emerald
                score >= 5f -> Amber
                else -> Rose
            },
            trackColor = NavyBorder
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            String.format("%.1f", score),
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(32.dp)
        )
    }
}

/** An animated donut score ring with the numeric score centered inside. */
@Composable
fun ScoreRing(score: Float, color: Color, size: Dp = 120.dp) {
    var animStarted by remember { mutableStateOf(false) }
    val animatedSweep by animateFloatAsState(
        targetValue = if (animStarted) (score / 10f) * 360f else 0f,
        animationSpec = tween(1000),
        label = "score_ring"
    )
    LaunchedEffect(Unit) { animStarted = true }

    val strokeWidth = size / 10
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(modifier = Modifier.size(size)) {
            drawArc(NavyBorder, -90f, 360f, false, style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round))
            drawArc(color, -90f, animatedSweep, false, style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                String.format("%.1f", score),
                style = MaterialTheme.typography.headlineMedium,
                color = color,
                fontWeight = FontWeight.Bold
            )
            Text("/ 10", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}
