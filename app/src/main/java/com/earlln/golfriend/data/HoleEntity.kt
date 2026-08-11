package com.earlln.golfriend.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "holes",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId")]
)
data class HoleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val courseId: Long,
    val holeNumber: Int,
    val frontLat: Double? = null,
    val frontLng: Double? = null,
    val centerLat: Double? = null,
    val centerLng: Double? = null,
    val backLat: Double? = null,
    val backLng: Double? = null
) {
    val hasAnyPin: Boolean
        get() = frontLat != null || centerLat != null || backLat != null
}
