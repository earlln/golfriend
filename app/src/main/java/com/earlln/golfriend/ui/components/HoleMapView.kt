package com.earlln.golfriend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.earlln.golfriend.util.GeoMath
import com.earlln.golfriend.util.LatLng
import com.earlln.golfriend.viewmodel.HolePins
import kotlin.math.max

/**
 * Top-down, north-up view of the selected hole drawn to real scale: the
 * recorded pins, where I am, and where the ball is. Tapping anywhere places
 * the ball at that coordinate, which is the fallback for when the camera aim
 * is too flat to trust (or when there is no ball in front of you at all).
 */
@Composable
fun HoleMapView(
    pins: HolePins,
    myPosition: LatLng?,
    ballPosition: LatLng?,
    frontColor: Color,
    centerColor: Color,
    backColor: Color,
    playerColor: Color,
    ballColor: Color,
    onPickBall: (LatLng) -> Unit,
    modifier: Modifier = Modifier
) {
    val points = buildList {
        addAll(pins.recorded)
        myPosition?.let { add(it) }
        ballPosition?.let { add(it) }
    }
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier.pointerInput(points) {
            detectTapGestures { tap ->
                val transform = computeTransform(points, size.width.toFloat(), size.height.toFloat())
                if (transform != null) onPickBall(transform.toLatLng(tap))
            }
        }
    ) {
        val transform = computeTransform(points, size.width, size.height) ?: return@Canvas

        val reference = ballPosition ?: myPosition
        val target = pins.center ?: pins.front ?: pins.back
        if (reference != null && target != null) {
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = transform.toOffset(reference),
                end = transform.toOffset(target),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f))
            )
        }

        // Green outline: an oval through the recorded pins, drawn only when the
        // front-to-back extent is actually known.
        val front = pins.front
        val back = pins.back
        if (front != null && back != null) {
            val a = transform.toOffset(front)
            val b = transform.toOffset(back)
            val radius = max(20f, (a - b).getDistance() * 0.55f)
            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = radius,
                center = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
            )
        }

        pins.back?.let { drawMarker(transform.toOffset(it), backColor, 11f) }
        pins.center?.let { drawMarker(transform.toOffset(it), centerColor, 11f) }
        pins.front?.let { drawMarker(transform.toOffset(it), frontColor, 11f) }

        myPosition?.let {
            val offset = transform.toOffset(it)
            drawMarker(offset, playerColor, 10f)
            drawLabel(textMeasurer, "나", offset, playerColor)
        }
        ballPosition?.let {
            val offset = transform.toOffset(it)
            drawCircle(color = ballColor, radius = 13f, center = offset)
            drawCircle(
                color = Color.White,
                radius = 13f,
                center = offset,
                style = Stroke(width = 3f)
            )
            drawLabel(textMeasurer, "공", offset, ballColor)
        }

        drawScaleBar(textMeasurer, transform)
    }
}

private fun DrawScope.drawMarker(center: Offset, color: Color, radius: Float) {
    drawCircle(color = color, radius = radius, center = center)
}

private fun DrawScope.drawLabel(
    textMeasurer: TextMeasurer,
    text: String,
    anchor: Offset,
    color: Color
) {
    val style = TextStyle(color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    val measured = textMeasurer.measure(text, style)
    drawText(
        textMeasurer = textMeasurer,
        text = text,
        topLeft = Offset(anchor.x - measured.size.width / 2f, anchor.y + 14f),
        style = style
    )
}

/** A "this much is that many metres" bar, so the drawing can be read as distance. */
private fun DrawScope.drawScaleBar(textMeasurer: TextMeasurer, transform: MapTransform) {
    val candidates = listOf(10, 20, 25, 50, 100, 200)
    val meters = candidates.lastOrNull { it * transform.pixelsPerMeter <= size.width * 0.3f }
        ?: candidates.first()
    val barWidth = meters * transform.pixelsPerMeter
    val y = size.height - 16f
    val startX = 16f

    drawLine(
        color = Color.White.copy(alpha = 0.6f),
        start = Offset(startX, y),
        end = Offset(startX + barWidth, y),
        strokeWidth = 3f
    )
    drawText(
        textMeasurer = textMeasurer,
        text = "${meters}m",
        topLeft = Offset(startX, y - 20f),
        style = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
    )
    drawText(
        textMeasurer = textMeasurer,
        text = "N↑",
        topLeft = Offset(size.width - 32f, 12f),
        style = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
    )
}

/** Maps hole coordinates onto the canvas, north up, everything visible with a margin. */
private data class MapTransform(
    private val origin: LatLng,
    private val centerEast: Double,
    private val centerNorth: Double,
    val pixelsPerMeter: Float,
    private val widthPx: Float,
    private val heightPx: Float
) {
    fun toOffset(point: LatLng): Offset {
        val local = GeoMath.toLocalMeters(origin, point)
        return Offset(
            x = widthPx / 2f + ((local.east - centerEast) * pixelsPerMeter).toFloat(),
            y = heightPx / 2f - ((local.north - centerNorth) * pixelsPerMeter).toFloat()
        )
    }

    fun toLatLng(offset: Offset): LatLng {
        val east = centerEast + (offset.x - widthPx / 2f) / pixelsPerMeter
        val north = centerNorth - (offset.y - heightPx / 2f) / pixelsPerMeter
        return GeoMath.fromLocalMeters(origin, east, north)
    }
}

private const val MAP_PADDING_PX = 44f
private const val MIN_SPAN_METERS = 40.0

private fun computeTransform(points: List<LatLng>, widthPx: Float, heightPx: Float): MapTransform? {
    if (points.isEmpty() || widthPx <= 0f || heightPx <= 0f) return null

    val origin = points.first()
    val locals = points.map { GeoMath.toLocalMeters(origin, it) }
    val minEast = locals.minOf { it.east }
    val maxEast = locals.maxOf { it.east }
    val minNorth = locals.minOf { it.north }
    val maxNorth = locals.maxOf { it.north }

    val spanEast = max(maxEast - minEast, MIN_SPAN_METERS)
    val spanNorth = max(maxNorth - minNorth, MIN_SPAN_METERS)
    val usableWidth = max(widthPx - 2 * MAP_PADDING_PX, 1f)
    val usableHeight = max(heightPx - 2 * MAP_PADDING_PX, 1f)

    val scale = minOf(usableWidth / spanEast, usableHeight / spanNorth).toFloat()
    return MapTransform(
        origin = origin,
        centerEast = (minEast + maxEast) / 2.0,
        centerNorth = (minNorth + maxNorth) / 2.0,
        pixelsPerMeter = scale,
        widthPx = widthPx,
        heightPx = heightPx
    )
}
