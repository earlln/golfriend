package com.earlln.golfriend.viewmodel

import android.hardware.GeomagneticField
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earlln.golfriend.data.CourseRepository
import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.data.HoleEntity
import com.earlln.golfriend.location.LocationTracker
import com.earlln.golfriend.util.CourseFinder
import com.earlln.golfriend.util.DistanceUtil
import com.earlln.golfriend.util.GeoMath
import com.earlln.golfriend.util.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Everything the user has set by hand, kept in one flow so the state build stays a single combine. */
private data class RoundInputs(
    val hasPermission: Boolean = false,
    val manualCourseId: Long? = null,
    val manualHoleId: Long? = null,
    val referenceMode: ReferenceMode = ReferenceMode.MY_POSITION,
    val ball: LatLng? = null,
    val ballSource: BallSource? = null,
    val deviceHeightMeters: Double = RoundUiState.DEFAULT_DEVICE_HEIGHT_METERS,
    val testModeEnabled: Boolean = false,
    val testDistanceMeters: Double = RoundUiState.DEFAULT_TEST_DISTANCE_METERS
)

class RoundViewModel(
    repository: CourseRepository,
    locationTracker: LocationTracker
) : ViewModel() {

    private val inputs = MutableStateFlow(RoundInputs())

    private val locationFlow = inputs
        .map { it.hasPermission }
        .distinctUntilChanged()
        .flatMapLatest { granted ->
            if (granted) locationTracker.observeLocation() else flowOf(null)
        }

    val uiState: StateFlow<RoundUiState> = combine(
        repository.observeCourses(),
        locationFlow,
        inputs
    ) { courses, location, current ->
        buildState(courses, location, current)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RoundUiState()
    )

    fun setLocationPermissionGranted(granted: Boolean) {
        inputs.update { if (it.hasPermission == granted) it else it.copy(hasPermission = granted) }
    }

    /** Pick a course by hand; null goes back to "nearest to my position". */
    fun selectCourse(courseId: Long?) {
        inputs.update { it.copy(manualCourseId = courseId, manualHoleId = null).withoutBall() }
    }

    fun selectHole(holeId: Long) {
        inputs.update { if (it.manualHoleId == holeId) it else it.copy(manualHoleId = holeId).withoutBall() }
    }

    fun setReferenceMode(mode: ReferenceMode) {
        inputs.update { it.copy(referenceMode = mode) }
    }

    /**
     * Place the ball from a camera aim: [trueBearingDegrees] clockwise from true
     * north and [distanceMeters] along the ground, both measured from where I stand.
     */
    fun setBallFromAim(trueBearingDegrees: Double, distanceMeters: Double) {
        val origin = uiState.value.myPosition ?: return
        setBall(GeoMath.destination(origin, trueBearingDegrees, distanceMeters), BallSource.CAMERA)
    }

    /** Place the ball at a point picked off the hole diagram. */
    fun setBallFromMap(position: LatLng) {
        setBall(position, BallSource.MAP)
    }

    fun clearBall() {
        inputs.update { it.withoutBall() }
    }

    fun setDeviceHeight(meters: Double) {
        inputs.update { it.copy(deviceHeightMeters = meters.coerceIn(0.3, 2.5)) }
    }

    /** Simulate standing on the selected hole, for trying the app away from the course. */
    fun setTestModeEnabled(enabled: Boolean) {
        inputs.update { it.copy(testModeEnabled = enabled).withoutBall() }
    }

    fun setTestDistance(meters: Double) {
        inputs.update { it.copy(testDistanceMeters = meters.coerceIn(10.0, 400.0)).withoutBall() }
    }

    private fun setBall(position: LatLng, source: BallSource) {
        inputs.update {
            it.copy(ball = position, ballSource = source, referenceMode = ReferenceMode.BALL)
        }
    }

    private fun RoundInputs.withoutBall() = copy(
        ball = null,
        ballSource = null,
        referenceMode = ReferenceMode.MY_POSITION
    )

    private fun buildState(
        courses: List<CourseWithHoles>,
        location: Location?,
        current: RoundInputs
    ): RoundUiState {
        val gpsPosition = location?.let { LatLng(it.latitude, it.longitude) }

        val manualCourse = current.manualCourseId?.let { id -> courses.firstOrNull { it.course.id == id } }
        // Off-course with no manual pick yet: show something so test mode has a hole to work with.
        val testFallbackCourse = if (current.testModeEnabled) {
            courses.firstOrNull { course -> course.holes.any(HoleEntity::hasAnyPin) } ?: courses.firstOrNull()
        } else null
        val selectedCourse = manualCourse
            ?: gpsPosition?.let { CourseFinder.findNearest(courses, it.lat, it.lng) }
            ?: testFallbackCourse

        val holes = selectedCourse?.sortedHoles.orEmpty()
        val selectedHole = current.manualHoleId?.let { id -> holes.firstOrNull { it.id == id } }
            ?: holes.firstOrNull()

        val simulatedPosition = if (current.testModeEnabled) {
            simulatedPosition(selectedHole, current.testDistanceMeters)
        } else null
        val myPosition = simulatedPosition ?: gpsPosition

        val referencePosition = if (current.referenceMode == ReferenceMode.BALL) current.ball else myPosition

        return RoundUiState(
            hasLocationPermission = current.hasPermission,
            isGpsReady = gpsPosition != null,
            accuracyMeters = location?.takeIf { it.hasAccuracy() && simulatedPosition == null }?.accuracy,
            courses = courses,
            selectedCourse = selectedCourse,
            isCourseManuallySelected = manualCourse != null,
            selectedHole = selectedHole,
            referenceMode = current.referenceMode,
            myPosition = myPosition,
            ballPosition = current.ball,
            ballSource = current.ballSource,
            ballFromMeMeters = distanceBetween(myPosition, current.ball),
            distances = pinDistances(referencePosition, selectedHole),
            magneticDeclinationDegrees = declinationAt(myPosition),
            deviceHeightMeters = current.deviceHeightMeters,
            testModeEnabled = current.testModeEnabled,
            testDistanceMeters = current.testDistanceMeters
        )
    }

    private fun pinDistances(from: LatLng?, hole: HoleEntity?): PinDistances? {
        if (from == null || hole == null) return null
        return PinDistances(
            frontMeters = distanceBetween(from, latLngOrNull(hole.frontLat, hole.frontLng)),
            centerMeters = distanceBetween(from, latLngOrNull(hole.centerLat, hole.centerLng)),
            backMeters = distanceBetween(from, latLngOrNull(hole.backLat, hole.backLng))
        )
    }

    private fun distanceBetween(from: LatLng?, to: LatLng?): Double? {
        if (from == null || to == null) return null
        return DistanceUtil.distanceMeters(from.lat, from.lng, to.lat, to.lng)
    }

    private fun declinationAt(position: LatLng?): Double {
        if (position == null) return 0.0
        return GeomagneticField(
            position.lat.toFloat(),
            position.lng.toFloat(),
            0f,
            System.currentTimeMillis()
        ).declination.toDouble()
    }

    /**
     * A stand-in for "where I am" while testing off the course: [distanceMeters]
     * short of the front pin, on the tee side of the green. The green's own
     * back-to-front axis gives the play direction; with only one pin recorded
     * there is nothing to take a direction from, so it falls back to due south.
     */
    private fun simulatedPosition(hole: HoleEntity?, distanceMeters: Double): LatLng? {
        if (hole == null) return null
        val front = latLngOrNull(hole.frontLat, hole.frontLng)
        val back = latLngOrNull(hole.backLat, hole.backLng)
        val center = latLngOrNull(hole.centerLat, hole.centerLng)

        val anchor = front ?: center ?: back ?: return null
        val axisFrom = back ?: center
        val towardTee = if (axisFrom != null && axisFrom != anchor &&
            DistanceUtil.distanceMeters(axisFrom.lat, axisFrom.lng, anchor.lat, anchor.lng) > 3.0
        ) {
            GeoMath.bearingDegrees(axisFrom, anchor)
        } else {
            180.0
        }
        return GeoMath.destination(anchor, towardTee, distanceMeters)
    }
}
