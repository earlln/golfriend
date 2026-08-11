package com.earlln.golfriend.viewmodel

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earlln.golfriend.data.CourseRepository
import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.location.LocationTracker
import com.earlln.golfriend.util.CourseFinder
import com.earlln.golfriend.util.DistanceUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

class RoundViewModel(
    repository: CourseRepository,
    locationTracker: LocationTracker
) : ViewModel() {

    private val hasPermission = MutableStateFlow(false)
    private val manualHoleId = MutableStateFlow<Long?>(null)

    private val locationFlow = hasPermission.flatMapLatest { granted ->
        if (granted) locationTracker.observeLocation() else flowOf(null)
    }

    val uiState: StateFlow<RoundUiState> = combine(
        repository.observeCourses(),
        locationFlow,
        manualHoleId,
        hasPermission
    ) { courses, location, holeId, granted ->
        buildState(courses, location, holeId, granted)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RoundUiState()
    )

    fun setLocationPermissionGranted(granted: Boolean) {
        hasPermission.value = granted
    }

    fun selectHole(holeId: Long) {
        manualHoleId.value = holeId
    }

    private fun buildState(
        courses: List<CourseWithHoles>,
        location: Location?,
        manualHoleId: Long?,
        granted: Boolean
    ): RoundUiState {
        val selectedCourse = location?.let { CourseFinder.findNearest(courses, it.latitude, it.longitude) }

        val holes = selectedCourse?.sortedHoles.orEmpty()
        val selectedHole = manualHoleId?.let { id -> holes.firstOrNull { it.id == id } }
            ?: holes.firstOrNull()

        val distances = if (location != null && selectedHole != null) {
            PinDistances(
                frontMeters = distanceTo(location, selectedHole.frontLat, selectedHole.frontLng),
                centerMeters = distanceTo(location, selectedHole.centerLat, selectedHole.centerLng),
                backMeters = distanceTo(location, selectedHole.backLat, selectedHole.backLng)
            )
        } else null

        return RoundUiState(
            hasLocationPermission = granted,
            isLocationReady = location != null,
            accuracyMeters = location?.takeIf { it.hasAccuracy() }?.accuracy,
            courses = courses,
            selectedCourse = selectedCourse,
            selectedHole = selectedHole,
            distances = distances
        )
    }

    private fun distanceTo(location: Location, lat: Double?, lng: Double?): Double? {
        if (lat == null || lng == null) return null
        return DistanceUtil.distanceMeters(location.latitude, location.longitude, lat, lng)
    }
}
