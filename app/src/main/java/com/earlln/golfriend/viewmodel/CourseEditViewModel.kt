package com.earlln.golfriend.viewmodel

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earlln.golfriend.data.CourseRepository
import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.location.LocationTracker
import com.earlln.golfriend.util.DistanceUtil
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
    /** Courses found in the area, waiting to be picked. */
    val searchResults: List<NearbyCourse> = emptyList()
)

/** A course found in the surrounding area and how far away it is. */
data class NearbyCourse(val hit: OsmCourseHit, val distanceMeters: Double)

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
     * Lists the courses around you, filtered by [name] when one is typed, so a
     * course can be loaded without standing on it — trying the app at home, or
     * pulling tomorrow's course tonight.
     *
     * The whole area comes back in one request and the name is matched here:
     * asking Overpass to regex names over a region that wide times out, and a
     * course is often mapped under a name you would not have typed anyway. A
     * name that matches nothing falls back to the full list rather than a dead end.
     */
    fun searchCoursesByName(name: String) {
        val location = lastLocation.value
        if (location == null) {
            _importState.value = ImportState(message = "현재 위치를 확인할 수 없습니다", isError = true)
            return
        }
        viewModelScope.launch {
            _importState.value = ImportState(isLoading = true)
            try {
                val query = OverpassQueryBuilder.coursesInAreaQuery(location.latitude, location.longitude)
                val json = withContext(Dispatchers.IO) { OverpassClient.query(query) }
                val found = OsmGolfParser.parseCourseSearch(json)
                    .map { hit ->
                        NearbyCourse(
                            hit = hit,
                            distanceMeters = DistanceUtil.distanceMeters(
                                location.latitude,
                                location.longitude,
                                hit.position.lat,
                                hit.position.lng
                            )
                        )
                    }
                    .sortedBy { it.distanceMeters }

                if (found.isEmpty()) {
                    _importState.value = ImportState(
                        message = "이 지역에 등록된 골프장을 찾지 못했습니다",
                        isError = true
                    )
                    return@launch
                }

                val matches = found.filter { it.hit.matches(name) }
                _importState.value = if (matches.isEmpty()) {
                    ImportState(
                        message = "\"${name.trim()}\"과(와) 맞는 이름이 없어 가까운 골프장을 모두 보여줍니다",
                        searchResults = found.take(MAX_RESULTS)
                    )
                } else {
                    ImportState(searchResults = matches.take(MAX_RESULTS))
                }
            } catch (e: Exception) {
                _importState.value = ImportState(message = "검색에 실패했습니다: ${e.message}", isError = true)
            }
        }
    }

    /** Imports the holes of a course found by [searchCoursesByName]. */
    fun importSearchResult(course: NearbyCourse) {
        viewModelScope.launch {
            _importState.value = ImportState(isLoading = true)
            importAt(
                lat = course.hit.position.lat,
                lng = course.hit.position.lng,
                preferredName = course.hit.name
            )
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

            val courseName = preferredName
                ?: parsed.name?.takeIf { it.isNotBlank() }
                ?: "가져온 골프장"
            if (holes.isEmpty()) {
                // The outline is mapped but the inside of the course is not.
                // Still create it, with empty holes ready for pins recorded on
                // the day — that is the only data source left for a course
                // OpenStreetMap knows nothing else about.
                repository.createCourseWithEmptyHoles(courseName)
                _importState.value = ImportState(
                    message = "\"$courseName\" 코스 경계만 있고 그린·홀이 OSM에 없습니다" +
                        " (그린 ${parsed.greens.size}개, 홀 라인 ${parsed.holeLines.size}개)." +
                        " 빈 18홀을 만들었으니 라운드 화면의 핀 기록으로 채우세요"
                )
                return
            }

            repository.importCourse(courseName, holes)
            val withPar = holes.count { it.par != null }
            _importState.value = ImportState(
                message = "\"$courseName\" ${holes.size}개 홀을 가져왔습니다 (파 정보 ${withPar}개)"
            )
        } catch (e: Exception) {
            _importState.value = ImportState(
                message = "가져오기에 실패했습니다: ${e.message}",
                isError = true
            )
        }
    }

    /** Spacing and case vary between mappers, so neither decides a match. */
    private fun OsmCourseHit.matches(query: String): Boolean {
        val needle = query.normalizedForSearch()
        if (needle.isEmpty()) return true
        return searchableNames.any { it.normalizedForSearch().contains(needle) }
    }

    private fun String.normalizedForSearch(): String =
        lowercase().filterNot { it.isWhitespace() || it in "·-_()" }

    private companion object {
        const val MAX_RESULTS = 20
    }
}
