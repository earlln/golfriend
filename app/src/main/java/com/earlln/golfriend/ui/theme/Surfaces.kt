package com.earlln.golfriend.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * The shared look: a fairway gradient behind everything, and panels that sit on
 * it as tinted glass.
 *
 * Both are built to survive direct sunlight — the gradient stays dark enough
 * across its whole range that white text keeps its contrast, and the glass is a
 * light tint at low alpha rather than a lighter fill, so a panel reads as raised
 * without washing out the numbers on it.
 */

/** Deep fairway gradient with a diagonal sheen across it. */
fun Modifier.appBackground(): Modifier = this
    .background(
        Brush.verticalGradient(
            listOf(FairwayNight, FairwayDark, FairwayLit)
        )
    )
    .background(
        Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.05f), Color.Transparent),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    )

/** A raised panel: tinted glass with a hairline edge to catch the gradient behind it. */
fun Modifier.glassSurface(
    shape: Shape,
    tintAlpha: Float = 0.12f,
    borderAlpha: Float = 0.16f
): Modifier = this
    .background(GlassTint.copy(alpha = tintAlpha), shape)
    .border(1.dp, Color.White.copy(alpha = borderAlpha), shape)

/** The same panel, filled enough to carry the big distance numbers. */
fun Modifier.readoutSurface(shape: Shape): Modifier =
    glassSurface(shape, tintAlpha = 0.16f, borderAlpha = 0.20f)

/** A panel over the camera, where the ground behind it is whatever the lens sees. */
fun Modifier.overlaySurface(shape: Shape): Modifier = this
    .background(FairwayNight.copy(alpha = 0.86f), shape)
    .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
