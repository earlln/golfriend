package com.earlln.golfriend

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.earlln.golfriend.ui.screens.CourseEditScreen
import com.earlln.golfriend.ui.screens.RoundScreen
import com.earlln.golfriend.ui.theme.GolFriendTheme
import com.earlln.golfriend.viewmodel.CourseEditViewModel
import com.earlln.golfriend.viewmodel.GolFriendViewModelFactory
import com.earlln.golfriend.viewmodel.RoundViewModel

private const val ROUTE_ROUND = "round"
private const val ROUTE_MANAGE_COURSES = "manage_courses"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GolFriendTheme {
                GolFriendApp()
            }
        }
    }
}

@Composable
private fun GolFriendApp() {
    val app = LocalContext.current.applicationContext as GolFriendApplication
    val factory = remember { GolFriendViewModelFactory(app.repository, app.locationTracker) }
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = ROUTE_ROUND) {
        composable(ROUTE_ROUND) {
            val viewModel: RoundViewModel = viewModel(factory = factory)
            RoundScreen(
                viewModel = viewModel,
                onManageCourses = { navController.navigate(ROUTE_MANAGE_COURSES) }
            )
        }
        composable(ROUTE_MANAGE_COURSES) {
            val viewModel: CourseEditViewModel = viewModel(factory = factory)
            CourseEditScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
