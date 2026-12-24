package com.earlln.golfriend.viewmodel

import android.hardware.GeomagneticField
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earlln.golfriend.data.CourseRepository
import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.data.HoleEntity
import com.earlln.golfriend.data.PinType
import com.earlln.golfriend.location.LocationTracker
import com.earlln.golfriend.network.OsmCourseBuilder
import com.earlln.golfriend.network.OsmGolfParser
import com.earlln.golfriend.network.OverpassClient
import com.earlln.golfriend.network.OverpassQueryBuilder
import com.earlln.golfriend.util.CourseFinder
import com.earlln.golfriend.util.DistanceUtil
import com.earlln.golfriend.util.GeoMath
import com.earlln.golfriend.util.HoleFinder
import com.earlln.golfriend.util.LatLng
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the user has set by hand, kept in one flow so the state build stays a single combine. */
private data class RoundInputs(
    val hasPermission: Boolean = false,
    val manualCourseId: Long? = null,
    val manualHoleId: Long? = null,
    val referenceMode: ReferenceMode = ReferenceMode.MY_POSITION,
    val ball: LatLng? = null,
    val ballSource: BallSource? = null,
    /** The hole the ball was placed on: it stops meaning anything once you move on. */
    val ballHoleId: Long? = null,
    val deviceHeightMeters: Double = RoundUiState.DEFAULT_DEVICE_HEIGHT_METERS,
    val testModeEnabled: Boolean = false,
    val testDistanceMeters: Double = RoundUiState.DEFAULT_TEST_DISTANCE_METERS
)

class RoundViewModel(
    private val repository: CourseRepository,
    locationTracker: LocationTracker
) : ViewModel() {

    private val inputs = MutableStateFlow(RoundInputs())
    private val importState = MutableStateFlow(CourseImportState())

    /** Where the last import was attempted, so a course OSM does not know is not re-fetched forever. */
    private var lastImportAttempt: LatLng? = null

    private val locationFlow = inputs
        .map { it.hasPermission }
        .distinctUntilChanged()
        .flatMapLatest { granted ->
            if (granted) locationTracker.observeLocation() else flowOf(null)
        }

    val uiState: StateFlow<RoundUiState> = combine(
        repository.observeCourses(),
        locationFlow,
        inputs,
        importState
    ) { courses, location, current, import ->
        buildState(courses, location, current, import)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RoundUiState()
    )

    fun setLocationPermissionGranted(granted: Boolean) {
        inputs.update { if (it.hasPermission == granted) it else it.copy(hasPermission = granted) }
    }

    /** Pick a course by hand; null goes back to "nearest to my position". Test mode only. */
    fun selectCourse(courseId: Long?) {
        inputs.update { it.copy(manualCourseId = courseId, manualHoleId = null).withoutBall() }
    }

    fun selectHole(holeId: Long) {
        inputs.update { if (it.manualHoleId == holeId) it else it.copy(manualHoleId = holeId) }
    }

    /** Go back to picking the hole from where I am standing. */
    fun resumeAutoHole() {
        inputs.update { it.copy(manualHoleId = null) }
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

    /** Simulate standing on a chosen hole, for trying the app away from a course. */
    fun setTestModeEnabled(enabled: Boolean) {
        inputs.update {
            it.copy(
                testModeEnabled = enabled,
                // Picking a course by hand is a test-mode affordance only.
                manualCourseId = if (enabled) it.manualCourseId else null,
                manualHoleId = if (enabled) it.manualHoleId else null
            ).withoutBall()
        }
    }

    fun setTestDistance(meters: Double) {
        inputs.update { it.copy(testDistanceMeters = meters.coerceIn(10.0, 400.0)).withoutBall() }
    }

    /**
     * Saves one pin of the current hole at the coordinate I am standing on —
     * the fallback for a course OpenStreetMap maps only as an outline. Only
     * ever the real GPS fix: a simulated position would record fiction.
     */
    fun recordPin(pinType: PinType) {
        val state = uiState.value
        val hole = state.selectedHole ?: return
        val position = state.gpsPosition?.takeUnless { state.testModeEnabled } ?: return
        viewModelScope.launch {
            repository.recordPin(hole.id, pinType, position.lat, position.lng)
        }
    }

    /**
     * Pull course data for where I am standing from OpenStreetMap. Called by the
     * screen when no imported course covers this position; repeat attempts at the
     * same spot are dropped so a course OSM has no data for is not re-fetched forever.
     */
    fun importCourseForCurrentPosition(force: Boolean = false) {
        val position = uiState.value.myPosition ?: return
        if (importState.value.isLoading) return
        if (!force && lastImportAttempt?.let { nearby(it, position) } == true) return

        lastImportAttempt = position
        viewModelScope.launch { runImport(position) }
    }

    private suspend fun runImport(position: LatLng) {
        importState.value = CourseImportState(isLoading = true)
        try {
            val query = OverpassQueryBuilder.nearbyGolfQuery(position.lat, position.lng)
            val json = withContext(Dispatchers.IO) { OverpassClient.query(query) }
            val parsed = OsmGolfParser.parse(json)
            val holes = OsmCourseBuilder.buildHoles(parsed)

            if (holes.isEmpty()) {
                importState.value = CourseImportState(
                    message = "주변에서 골프장을 찾지 못했습니다. 골프장 관리에서 이름으로 가져올 수 있습니다",
                    isError = true
                )
                return
            }

            val courseName = parsed.name?.takeIf { it.isNotBlank() } ?: "가져온 골프장"
            repository.importCourse(courseName, holes)
            importState.value = CourseImportState(message = "\"$courseName\" ${holes.size}개 홀을 불러왔습니다")
        } catch (e: Exception) {
            importState.value = CourseImportState(
                message = "골프장 데이터를 불러오지 못했습니다: ${e.message}",
                isError = true
            )
        }
    }

    private fun setBall(position: LatLng, source: BallSource) {
        inputs.update {
            it.copy(
                ball = position,
                ballSource = source,
                ballHoleId = uiState.value.selectedHole?.id,
                referenceMode = ReferenceMode.BALL
            )
        }
    }

    private fun RoundInputs.withoutBall() = copy(
        ball = null,
        ballSource = null,
        ballHoleId = null,
        referenceMode = ReferenceMode.MY_POSITION
    )

    private fun buildState(
        courses: List<CourseWithHoles>,
        location: Location?,
        current: RoundInputs,
        import: CourseImportState
    ): RoundUiState {
        val gpsPosition = location?.let { LatLng(it.latitude, it.longitude) }

        val manualCourse = current.manualCourseId
            ?.takeIf { current.testModeEnabled }
            ?.let { id -> courses.firstOrNull { it.course.id == id } }
        val nearestCourse = gpsPosition?.let { CourseFinder.findNearest(courses, it.lat, it.lng) }
        // Off-course with no manual pick yet: show something so test mode has a hole to work with.
        val testFallbackCourse = if (current.testModeEnabled) {
            courses.firstOrNull { course -> course.holes.any(HoleEntity::hasAnyPin) } ?: courses.firstOrNull()
        } else null
        val selectedCourse = manualCourse ?: nearestCourse ?: testFallbackCourse

        val holes = selectedCourse?.sortedHoles.orEmpty()
        val manualHole = current.manualHoleId?.let { id -> holes.firstOrNull { it.id == id } }

        // Auto-detection runs against real GPS: in test mode the simulated position
        // is derived from the hole, so using it to pick the hole would be circular.
        val holesInRange = gpsPosition?.let { HoleFinder.findNearby(holes, it) }.orEmpty()
        // Off the course entirely: still offer the closest hole rather than nothing.
        val nearbyHoles = holesInRange.ifEmpty {
            listOfNotNull(gpsPosition?.let { HoleFinder.nearest(holes, it) })
        }
        val selectedHole = manualHole
            ?: nearbyHoles.firstOrNull()?.hole
            ?: holes.firstOrNull()

        val simulatedPosition = if (current.testModeEnabled) {
            simulatedPosition(selectedHole, current.testDistanceMeters)
        } else null
        val myPosition = simulatedPosition ?: gpsPosition

        // A ball belongs to the hole it was placed on.
        val ball = current.ball?.takeIf { current.ballHoleId == selectedHole?.id }
        val referencePosition =
            if (current.referenceMode == ReferenceMode.BALL) ball else myPosition

        return RoundUiState(
            hasLocationPermission = current.hasPermission,
            isGpsReady = gpsPosition != null,
            accuracyMeters = location?.takeIf { it.hasAccuracy() && simulatedPosition == null }?.accuracy,
            courses = courses,
            selectedCourse = selectedCourse,
            isCourseManuallySelected = manualCourse != null,
            selectedHole = selectedHole,
            nearbyHoles = nearbyHoles,
            isHoleAuto = manualHole == null,
            isOnCourse = holesInRange.isNotEmpty() || simulatedPosition != null,
            referenceMode = current.referenceMode,
            myPosition = myPosition,
            gpsPosition = gpsPosition,
            ballPosition = ball,
            ballSource = current.ballSource,
            ballFromMeMeters = distanceBetween(myPosition, ball),
            distances = pinDistances(referencePosition, selectedHole),
            magneticDeclinationDegrees = declinationAt(myPosition),
            deviceHeightMeters = current.deviceHeightMeters,
            testModeEnabled = current.testModeEnabled,
            testDistanceMeters = current.testDistanceMeters,
            needsCourseImport = needsImport(gpsPosition, nearestCourse, current),
            importState = import
        )
    }

    /** Nothing imported covers where I am standing, so there is data to go and fetch. */
    private fun needsImport(
        position: LatLng?,
        nearestCourse: CourseWithHoles?,
        current: RoundInputs
    ): Boolean {
        if (position == null || current.testModeEnabled) return false
        val distance = nearestCourse?.let { CourseFinder.distanceMetersTo(it, position.lat, position.lng) }
        return distance == null || distance > NEAR_COURSE_METERS
    }

    private fun nearby(a: LatLng, b: LatLng): Boolean =
        DistanceUtil.distanceMeters(a.lat, a.lng, b.lat, b.lng) < IMPORT_RETRY_METERS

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
     * short of the front pin, on the tee side of the green. The hole's own tee is
     * used for the direction when the import carried one, otherwise the green's
     * back-to-front axis; with a single pin and no tee there is no direction to
     * take, so it falls back to due south.
     */
    private fun simulatedPosition(hole: HoleEntity?, distanceMeters: Double): LatLng? {
        if (hole == null) return null
        val front = latLngOrNull(hole.frontLat, hole.frontLng)
        val back = latLngOrNull(hole.backLat, hole.backLng)
        val center = latLngOrNull(hole.centerLat, hole.centerLng)
        val tee = latLngOrNull(hole.teeLat, hole.teeLng)

        val anchor = front ?: center ?: back ?: return null
        val towardTee = when {
            tee != null && isApart(anchor, tee) -> GeoMath.bearingDegrees(anchor, tee)
            // Play runs back-pin-wards, so back to front is the way back to the tee.
            back != null && isApart(anchor, back) -> GeoMath.bearingDegrees(back, anchor)
            center != null && isApart(anchor, center) -> GeoMath.bearingDegrees(center, anchor)
            else -> 180.0
        }
        return GeoMath.destination(anchor, towardTee, distanceMeters)
    }

    /** Far enough apart to take a direction from. */
    private fun isApart(a: LatLng, b: LatLng): Boolean =
        DistanceUtil.distanceMeters(a.lat, a.lng, b.lat, b.lng) > 3.0

    private companion object {
        /** Within this of a course, its imported data is the data for here. */
        const val NEAR_COURSE_METERS = 3_000.0

        /** Move at least this far before trying an import that already came back empty. */
        const val IMPORT_RETRY_METERS = 800.0
    }
}
