package com.earlln.golfriend.data

import androidx.room.Embedded
import androidx.room.Relation

data class CourseWithHoles(
    @Embedded
    val course: CourseEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "courseId"
    )
    val holes: List<HoleEntity>
) {
    val sortedHoles: List<HoleEntity>
        get() = holes.sortedBy { it.holeNumber }
}
