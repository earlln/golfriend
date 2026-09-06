package com.earlln.golfriend.viewmodel

import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.data.HoleEntity
import com.earlln.golfriend.util.LatLng
import com.earlln.golfriend.util.NearbyHole

data class PinDistances(
    val frontMeters: Double?,
    val centerMeters: Double?,
    val backMeters: Double?
)

/** Which point the pin distances are measured from. */
enum class ReferenceMode { MY_POSITION, BALL }

/** How the ball's coordinate was obtained, so the readout can say how much to trust it. */
enum class BallSource { CAMERA, MAP }

/** Progress of pulling course data from OpenStreetMap for where you are standing. */
data class CourseImportState(
    val isLoading: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

data class RoundUiState(
    val hasLocationPermission: Boolean = false,
    val isGpsReady: Boolean = false,
    val accuracyMeters: Float? = null,
    val courses: List<CourseWithHoles> = emptyList(),
    val selectedCourse: CourseWithHoles? = null,
    val isCourseManuallySelected: Boolean = false,
    val selectedHole: HoleEntity? = null,
    /** Every hole within range of where I stand, nearest first — holes run alongside each other. */
    val nearbyHoles: List<NearbyHole> = emptyList(),
    /** False once a hole has been stepped to by hand, until auto-detection is resumed. */
    val isHoleAuto: Boolean = true,
    /** Whether the current position is actually on the selected hole. */
    val isOnCourse: Boolean = false,
    val referenceMode: ReferenceMode = ReferenceMode.MY_POSITION,
    val myPosition: LatLng? = null,
    /** Real GPS, even when [myPosition] is the simulated one — pins are only ever recorded here. */
    val gpsPosition: LatLng? = null,
    val ballPosition: LatLng? = null,
    val ballSource: BallSource? = null,
    val ballFromMeMeters: Double? = null,
    val distances: PinDistances? = null,
    val magneticDeclinationDegrees: Double = 0.0,
    val deviceHeightMeters: Double = DEFAULT_DEVICE_HEIGHT_METERS,
    val testModeEnabled: Boolean = false,
    val testDistanceMeters: Double = DEFAULT_TEST_DISTANCE_METERS,
    /** No imported course covers this position, so the data has to be fetched. */
    val needsCourseImport: Boolean = false,
    val importState: CourseImportState = CourseImportState()
) {
    val hasAnyCourses: Boolean get() = courses.isNotEmpty()

    /** True whenever there is a position to measure from — real GPS or the simulated one. */
    val isPositionReady: Boolean get() = myPosition != null

    val holePar: Int? get() = selectedHole?.par
    val holeLengthMeters: Double? get() = selectedHole?.lengthMeters

    /** Par and length of the whole course, when enough holes carry them. */
    val courseTotalPar: Int?
        get() = selectedCourse?.holes?.mapNotNull { it.par }?.takeIf { it.isNotEmpty() }?.sum()

    val courseTotalLengthMeters: Double?
        get() = selectedCourse?.holes?.mapNotNull { it.lengthMeters }
            ?.takeIf { it.isNotEmpty() }?.sum()

    /** The point distances are actually measured from right now. */
    val referencePosition: LatLng?
        get() = if (referenceMode == ReferenceMode.BALL) ballPosition else myPosition

    val isMeasuringFromBall: Boolean
        get() = referenceMode == ReferenceMode.BALL && ballPosition != null

    /** A pin can only be saved where you actually are, on a hole that exists. */
    val canRecordPin: Boolean
        get() = gpsPosition != null && selectedHole != null && !testModeEnabled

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
