package com.earlln.golfriend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap

/**
 * Schematic top-down view of the green: fairway line leading up from the
 * player to a green complex, with back/center/front pin markers along it.
 * Positions are fixed proportions (a stylized rangefinder icon), not drawn
 * to real-world scale.
 */
@Composable
fun GreenProfileGraphic(
    hasFront: Boolean,
    hasCenter: Boolean,
    hasBack: Boolean,
    backColor: Color,
    centerColor: Color,
    frontColor: Color,
    playerColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val centerX = w / 2f

        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(centerX, h * 0.92f),
            end = Offset(centerX, h * 0.12f),
            strokeWidth = h * 0.02f,
            cap = StrokeCap.Round
        )

        drawOval(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(w * 0.18f, h * 0.02f),
            size = Size(w * 0.64f, h * 0.56f)
        )

        val markerRadius = h * 0.075f
        if (hasBack) {
            drawCircle(color = backColor, radius = markerRadius, center = Offset(centerX, h * 0.14f))
        }
        if (hasCenter) {
            drawCircle(color = centerColor, radius = markerRadius, center = Offset(centerX, h * 0.34f))
        }
        if (hasFront) {
            drawCircle(color = frontColor, radius = markerRadius, center = Offset(centerX, h * 0.54f))
        }

        drawCircle(color = playerColor, radius = h * 0.09f, center = Offset(centerX, h * 0.90f))
    }
}
