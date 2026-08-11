package com.earlln.golfriend.viewmodel

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earlln.golfriend.data.CourseRepository
import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.data.HoleEntity
import com.earlln.golfriend.data.PinType
import com.earlln.golfriend.location.LocationTracker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CourseEditUiState(
    val courses: List<CourseWithHoles> = emptyList(),
    val lastLocation: Location? = null
)

class CourseEditViewModel(
    private val repository: CourseRepository,
    private val locationTracker: LocationTracker
) : ViewModel() {

    private val lastLocation = MutableStateFlow<Location?>(null)
    private var locationJob: Job? = null

    val uiState: StateFlow<CourseEditUiState> = combine(
        repository.observeCourses(),
        lastLocation
    ) { courses, location -> CourseEditUiState(courses = courses, lastLocation = location) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CourseEditUiState())

    fun startTrackingLocation() {
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            locationTracker.observeLocation().collect { lastLocation.value = it }
        }
    }

    fun addCourse(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.addCourse(name.trim()) }
    }

    fun deleteCourse(course: CourseWithHoles) {
        viewModelScope.launch { repository.deleteCourse(course.course) }
    }

    fun addHole(courseId: Long) {
        viewModelScope.launch {
            val nextNumber = repository.nextHoleNumber(courseId)
            repository.addHole(courseId, nextNumber)
        }
    }

    fun deleteHole(hole: HoleEntity) {
        viewModelScope.launch { repository.deleteHole(hole) }
    }

    fun recordPin(holeId: Long, pinType: PinType) {
        val location = lastLocation.value ?: return
        viewModelScope.launch {
            repository.recordPin(holeId, pinType, location.latitude, location.longitude)
        }
    }
}
