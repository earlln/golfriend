package com.earlln.golfriend.aim

import kotlin.math.tan

/**
 * Turns a downward aiming angle into a ground distance.
 *
 * The device is held at [heightMeters] above the turf and aimed at a ball
 * sitting on it, so the ball is `height / tan(depression)` away on flat ground.
 * That is the only ranging a phone/tablet can actually do at this scale —
 * autofocus reports "infinity" past a few metres, and a 42.7 mm ball is
 * roughly one pixel wide at 100 m — so the numbers here are an estimate with a
 * band, not a laser reading: near the horizon a fraction of a degree of tilt
 * moves the answer by tens of metres, which is why [MAX_RANGE_METERS] cuts it
 * off rather than printing a confident 300.
 */
object BallRangeEstimator {

    /** Tilt/hand-shake slack used to widen the estimate into a range. */
    const val ANGLE_UNCERTAINTY_DEGREES = 0.7

    /** Past this the tilt angle is too flat to mean anything. */
    const val MAX_RANGE_METERS = 200.0

    /** Below this the ball would be under your feet; treat as no aim yet. */
    private const val MIN_RANGE_METERS = 1.0

    fun estimate(
        elevationDegrees: Double,
        heightMeters: Double,
        uncertaintyDegrees: Double = ANGLE_UNCERTAINTY_DEGREES
    ): BallRange? {
        val distance = groundDistance(elevationDegrees, heightMeters) ?: return null
        if (distance > MAX_RANGE_METERS) return null

        // A steeper aim than measured is nearer; a flatter one is farther.
        val nearest = groundDistance(elevationDegrees - uncertaintyDegrees, heightMeters)
        val farthest = groundDistance(elevationDegrees + uncertaintyDegrees, heightMeters)
        return BallRange(
            meters = distance,
            minMeters = nearest?.coerceAtMost(distance) ?: distance,
            maxMeters = farthest?.takeIf { it <= MAX_RANGE_METERS }
        )
    }

    /** Flat-ground distance for a camera axis [elevationDegrees] above the horizon (so: negative when aimed down). */
    fun groundDistance(elevationDegrees: Double, heightMeters: Double): Double? {
        val depression = -elevationDegrees
        if (depression <= 0.0 || depression >= 90.0) return null
        val distance = heightMeters / tan(Math.toRadians(depression))
        return distance.takeIf { it.isFinite() && it >= MIN_RANGE_METERS }
    }
}

/**
 * An estimated ball distance. [maxMeters] is null when the upper end of the
 * angle band runs past [BallRangeEstimator.MAX_RANGE_METERS] — i.e. "at least
 * [minMeters], but the tilt is too flat to say how much more".
 */
data class BallRange(
    val meters: Double,
    val minMeters: Double,
    val maxMeters: Double?
)
