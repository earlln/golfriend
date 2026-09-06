package com.earlln.golfriend.viewmodel

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earlln.golfriend.data.CourseRepository
import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.location.LocationTracker
import com.earlln.golfriend.network.OsmCourseBuilder
import com.earlln.golfriend.network.OsmCourseHit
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
    val isError: Boolean = false,
    /** Courses matched by name, waiting to be picked. */
    val searchResults: List<OsmCourseHit> = emptyList()
)

/**
 * The course library: what has been pulled from OpenStreetMap, and the button to
 * pull more. Hole facts are never typed in — they come from the import and from
 * where you are standing.
 */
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

    fun deleteCourse(course: CourseWithHoles) {
        viewModelScope.launch { repository.deleteCourse(course.course) }
    }

    /**
     * Finds courses by name so one can be loaded without standing on it —
     * trying the app at home, or pulling tomorrow's course tonight.
     */
    fun searchCoursesByName(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            _importState.value = ImportState(isLoading = true)
            try {
                val query = OverpassQueryBuilder.courseByNameQuery(name)
                val json = withContext(Dispatchers.IO) { OverpassClient.query(query) }
                val hits = OsmGolfParser.parseCourseSearch(json)
                _importState.value = if (hits.isEmpty()) {
                    ImportState(message = "\"$name\" 이름의 골프장을 찾지 못했습니다", isError = true)
                } else {
                    ImportState(searchResults = hits)
                }
            } catch (e: Exception) {
                _importState.value = ImportState(message = "검색에 실패했습니다: ${e.message}", isError = true)
            }
        }
    }

    /** Imports the holes of a course found by [searchCoursesByName]. */
    fun importSearchResult(hit: OsmCourseHit) {
        viewModelScope.launch {
            _importState.value = ImportState(isLoading = true)
            importAt(hit.position.lat, hit.position.lng, preferredName = hit.name)
        }
    }

    /** Looks up nearby golf courses on OpenStreetMap and imports the holes found. */
    fun importNearbyFromOpenStreetMap() {
        val location = lastLocation.value
        if (location == null) {
            _importState.value = ImportState(message = "현재 위치를 확인할 수 없습니다", isError = true)
            return
        }
        viewModelScope.launch {
            _importState.value = ImportState(isLoading = true)
            importAt(location.latitude, location.longitude, preferredName = null)
        }
    }

    private suspend fun importAt(lat: Double, lng: Double, preferredName: String?) {
        try {
            val query = OverpassQueryBuilder.nearbyGolfQuery(lat, lng)
            val json = withContext(Dispatchers.IO) { OverpassClient.query(query) }
            val parsed = OsmGolfParser.parse(json)
            val holes = OsmCourseBuilder.buildHoles(parsed)

            if (holes.isEmpty()) {
                _importState.value = ImportState(
                    message = "이 골프장의 홀 데이터가 OpenStreetMap에 없습니다",
                    isError = true
                )
                return
            }

            val courseName = preferredName
                ?: parsed.name?.takeIf { it.isNotBlank() }
                ?: "가져온 골프장"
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
