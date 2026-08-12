package com.earlln.golfriend.viewmodel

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CourseEditUiState(
    val courses: List<CourseWithHoles> = emptyList(),
    val lastLocation: Location? = null
)

data class ImportState(
    val isLoading: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

class CourseEditViewModel(
    private val repository: CourseRepository,
    private val locationTracker: LocationTracker
) : ViewModel() {

    private val lastLocation = MutableStateFlow<Location?>(null)
    private var locationJob: Job? = null

    private val _importState = MutableStateFlow(ImportState())
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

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

    fun addCourse(name: String, onCreated: (Long) -> Unit = {}) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val courseId = repository.addCourse(name.trim())
            onCreated(courseId)
        }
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

    /** Looks up nearby golf courses on OpenStreetMap and imports any green/hole data found. */
    fun importNearbyFromOpenStreetMap() {
        val location = lastLocation.value
        if (location == null) {
            _importState.value = ImportState(message = "현재 위치를 확인할 수 없습니다", isError = true)
            return
        }
        viewModelScope.launch {
            _importState.value = ImportState(isLoading = true)
            try {
                val query = OverpassQueryBuilder.nearbyGolfQuery(location.latitude, location.longitude)
                val json = withContext(Dispatchers.IO) { OverpassClient.query(query) }
                val parsed = OsmGolfParser.parse(json)
                val holes = OsmCourseBuilder.buildHoles(parsed)

                if (holes.isEmpty()) {
                    _importState.value = ImportState(
                        message = "주변에서 OpenStreetMap 골프장 데이터를 찾지 못했습니다. 직접 기록해 주세요.",
                        isError = true
                    )
                    return@launch
                }

                val courseName = parsed.name?.takeIf { it.isNotBlank() } ?: "가져온 골프장"
                repository.importCourse(courseName, holes)
                _importState.value = ImportState(message = "\"$courseName\" ${holes.size}개 홀을 가져왔습니다")
            } catch (e: Exception) {
                _importState.value = ImportState(
                    message = "가져오기에 실패했습니다: ${e.message}",
                    isError = true
                )
            }
        }
    }
}
