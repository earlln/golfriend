package com.earlln.golfriend.viewmodel

import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.data.HoleEntity

data class PinDistances(
    val frontMeters: Double?,
    val centerMeters: Double?,
    val backMeters: Double?
)

data class RoundUiState(
    val hasLocationPermission: Boolean = false,
    val isLocationReady: Boolean = false,
    val accuracyMeters: Float? = null,
    val courses: List<CourseWithHoles> = emptyList(),
    val selectedCourse: CourseWithHoles? = null,
    val selectedHole: HoleEntity? = null,
    val distances: PinDistances? = null
) {
    val hasAnyCourses: Boolean get() = courses.isNotEmpty()
}
