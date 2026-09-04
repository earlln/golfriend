package com.earlln.golfriend.viewmodel

import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.data.HoleEntity
import com.earlln.golfriend.util.LatLng

data class PinDistances(
    val frontMeters: Double?,
    val centerMeters: Double?,
    val backMeters: Double?
)

/** Which point the pin distances are measured from. */
enum class ReferenceMode { MY_POSITION, BALL }

/** How the ball's coordinate was obtained, so the readout can say how much to trust it. */
enum class BallSource { CAMERA, MAP }

data class RoundUiState(
    val hasLocationPermission: Boolean = false,
    val isGpsReady: Boolean = false,
    val accuracyMeters: Float? = null,
    val courses: List<CourseWithHoles> = emptyList(),
    val selectedCourse: CourseWithHoles? = null,
    val isCourseManuallySelected: Boolean = false,
    val selectedHole: HoleEntity? = null,
    val referenceMode: ReferenceMode = ReferenceMode.MY_POSITION,
    val myPosition: LatLng? = null,
    val ballPosition: LatLng? = null,
    val ballSource: BallSource? = null,
    val ballFromMeMeters: Double? = null,
    val distances: PinDistances? = null,
    val magneticDeclinationDegrees: Double = 0.0,
    val deviceHeightMeters: Double = DEFAULT_DEVICE_HEIGHT_METERS,
    val testModeEnabled: Boolean = false,
    val testDistanceMeters: Double = DEFAULT_TEST_DISTANCE_METERS
) {
    val hasAnyCourses: Boolean get() = courses.isNotEmpty()

    /** True whenever there is a position to measure from — real GPS or the simulated one. */
    val isPositionReady: Boolean get() = myPosition != null

    /** The point distances are actually measured from right now. */
    val referencePosition: LatLng?
        get() = if (referenceMode == ReferenceMode.BALL) ballPosition else myPosition

    val isMeasuringFromBall: Boolean
        get() = referenceMode == ReferenceMode.BALL && ballPosition != null

    val selectedHolePins: HolePins
        get() = HolePins(
            front = selectedHole?.let { latLngOrNull(it.frontLat, it.frontLng) },
            center = selectedHole?.let { latLngOrNull(it.centerLat, it.centerLng) },
            back = selectedHole?.let { latLngOrNull(it.backLat, it.backLng) }
        )

    companion object {
        const val DEFAULT_DEVICE_HEIGHT_METERS = 1.5
        const val DEFAULT_TEST_DISTANCE_METERS = 100.0
    }
}

/** The recorded pins of one hole, as coordinates. */
data class HolePins(
    val front: LatLng?,
    val center: LatLng?,
    val back: LatLng?
) {
    val recorded: List<LatLng> get() = listOfNotNull(front, center, back)
}

internal fun latLngOrNull(lat: Double?, lng: Double?): LatLng? =
    if (lat != null && lng != null) LatLng(lat, lng) else null
