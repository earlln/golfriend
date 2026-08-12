package com.earlln.golfriend.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earlln.golfriend.R
import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.ui.components.GreenProfileGraphic
import com.earlln.golfriend.ui.components.HoleSelector
import com.earlln.golfriend.ui.components.HoleSelectorRow
import com.earlln.golfriend.ui.components.PinDistanceCard
import com.earlln.golfriend.ui.components.PinDistanceRow
import com.earlln.golfriend.viewmodel.PinDistances
import com.earlln.golfriend.viewmodel.RoundViewModel

@Composable
fun RoundScreen(
    viewModel: RoundViewModel,
    onManageCourses: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        viewModel.setLocationPermissionGranted(granted)
    }

    LaunchedEffect(hasPermission) {
        viewModel.setLocationPermissionGranted(hasPermission)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            !hasPermission -> PermissionRequestContent(
                onRequestClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
            )
            !uiState.hasAnyCourses -> EmptyCoursesContent(onManageCourses = onManageCourses)
            else -> RoundContent(
                selectedCourse = uiState.selectedCourse,
                selectedHoleId = uiState.selectedHole?.id,
                distances = uiState.distances,
                isLocationReady = uiState.isLocationReady,
                onHoleSelected = viewModel::selectHole,
                onManageCourses = onManageCourses
            )
        }
    }
}

@Composable
private fun RoundContent(
    selectedCourse: CourseWithHoles?,
    selectedHoleId: Long?,
    distances: PinDistances?,
    isLocationReady: Boolean,
    onHoleSelected: (Long) -> Unit,
    onManageCourses: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            LandscapeRoundContent(
                selectedCourse = selectedCourse,
                selectedHoleId = selectedHoleId,
                distances = distances,
                isLocationReady = isLocationReady,
                onHoleSelected = onHoleSelected,
                onManageCourses = onManageCourses
            )
        } else {
            PortraitRoundContent(
                selectedCourse = selectedCourse,
                selectedHoleId = selectedHoleId,
                distances = distances,
                isLocationReady = isLocationReady,
                onHoleSelected = onHoleSelected,
                onManageCourses = onManageCourses
            )
        }
    }
}

@Composable
private fun LandscapeRoundContent(
    selectedCourse: CourseWithHoles?,
    selectedHoleId: Long?,
    distances: PinDistances?,
    isLocationReady: Boolean,
    onHoleSelected: (Long) -> Unit,
    onManageCourses: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .weight(0.28f)
        ) {
            Text(
                text = stringResource(R.string.nearest_course_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = selectedCourse?.course?.name ?: stringResource(R.string.no_course_found),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            HoleSelector(
                holes = selectedCourse?.sortedHoles.orEmpty(),
                selectedHoleId = selectedHoleId,
                onHoleSelected = onHoleSelected,
                modifier = Modifier.weight(1f)
            )

            OutlinedButton(
                onClick = onManageCourses,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) {
                Text(stringResource(R.string.manage_courses))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .weight(0.72f),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            GreenProfileGraphic(
                hasFront = distances?.frontMeters != null,
                hasCenter = distances?.centerMeters != null,
                hasBack = distances?.backMeters != null,
                backColor = MaterialTheme.colorScheme.error,
                centerColor = MaterialTheme.colorScheme.primary,
                frontColor = MaterialTheme.colorScheme.secondary,
                playerColor = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
            )

            if (!isLocationReady) {
                Text(
                    text = stringResource(R.string.searching_location),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.58f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PinDistanceCard(
                    label = stringResource(R.string.pin_back),
                    meters = distances?.backMeters,
                    accentColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                PinDistanceCard(
                    label = stringResource(R.string.pin_center),
                    meters = distances?.centerMeters,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                PinDistanceCard(
                    label = stringResource(R.string.pin_front),
                    meters = distances?.frontMeters,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PortraitRoundContent(
    selectedCourse: CourseWithHoles?,
    selectedHoleId: Long?,
    distances: PinDistances?,
    isLocationReady: Boolean,
    onHoleSelected: (Long) -> Unit,
    onManageCourses: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.nearest_course_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = selectedCourse?.course?.name ?: stringResource(R.string.no_course_found),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        HoleSelectorRow(
            holes = selectedCourse?.sortedHoles.orEmpty(),
            selectedHoleId = selectedHoleId,
            onHoleSelected = onHoleSelected,
            modifier = Modifier.fillMaxWidth()
        )

        GreenProfileGraphic(
            hasFront = distances?.frontMeters != null,
            hasCenter = distances?.centerMeters != null,
            hasBack = distances?.backMeters != null,
            backColor = MaterialTheme.colorScheme.error,
            centerColor = MaterialTheme.colorScheme.primary,
            frontColor = MaterialTheme.colorScheme.secondary,
            playerColor = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(top = 16.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
        )

        if (!isLocationReady) {
            Text(
                text = stringResource(R.string.searching_location),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PinDistanceRow(
                label = stringResource(R.string.pin_back),
                meters = distances?.backMeters,
                accentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            PinDistanceRow(
                label = stringResource(R.string.pin_center),
                meters = distances?.centerMeters,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            PinDistanceRow(
                label = stringResource(R.string.pin_front),
                meters = distances?.frontMeters,
                accentColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedButton(
            onClick = onManageCourses,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Text(stringResource(R.string.manage_courses))
        }
    }
}

@Composable
private fun PermissionRequestContent(onRequestClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.location_permission_rationale),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Button(
            onClick = onRequestClick,
            modifier = Modifier.padding(top = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.grant_permission),
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}

@Composable
private fun EmptyCoursesContent(onManageCourses: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.courses_empty_hint),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Button(
            onClick = onManageCourses,
            modifier = Modifier.padding(top = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.add_course),
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}
