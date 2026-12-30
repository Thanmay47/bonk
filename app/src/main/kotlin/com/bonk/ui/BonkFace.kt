package com.bonk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The bonk mascot. Its eyes close when bonk is asleep. */
@Composable
fun BonkFace(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    awake: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    ink: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Box(modifier.size(size).background(color, MaterialShapes.Cookie9Sided.toShape())) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val w = this.size.width
                val line = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
                listOf(0.36f, 0.64f).forEach { x ->
                    if (awake) {
                        drawCircle(ink, radius = w * 0.055f, center = Offset(w * x, w * 0.44f))
                    } else {
                        drawArc(ink, 0f, 180f, false, Offset(w * (x - 0.07f), w * 0.39f), Size(w * 0.14f, w * 0.1f), style = line)
                    }
                }
                drawArc(ink, 20f, 140f, false, Offset(w * 0.41f, w * 0.5f), Size(w * 0.18f, w * 0.13f), style = line)
            },
        )
    }
}
