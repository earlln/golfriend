package com.earlln.golfriend

import android.app.Application
import com.earlln.golfriend.data.AppDatabase
import com.earlln.golfriend.data.CourseRepository
import com.earlln.golfriend.location.LocationTracker

class GolFriendApplication : Application() {

    val repository: CourseRepository by lazy {
        CourseRepository(AppDatabase.getInstance(this).courseDao())
    }

    val locationTracker: LocationTracker by lazy {
        LocationTracker(this)
    }
}
