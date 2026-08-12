package com.earlln.golfriend.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.earlln.golfriend.data.HoleEntity
import com.earlln.golfriend.data.PinType
import com.earlln.golfriend.viewmodel.CourseEditViewModel
import com.earlln.golfriend.viewmodel.ImportState

@Composable
fun CourseEditScreen(
    viewModel: CourseEditViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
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
    ) { granted -> hasPermission = granted }

    LaunchedEffect(hasPermission) {
        if (hasPermission) viewModel.startTrackingLocation()
    }

    var expandedCourseId by remember { mutableStateOf<Long?>(null) }
    var newCourseName by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = stringResource(R.string.back_to_round),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = stringResource(R.string.manage_courses),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        if (!hasPermission) {
            Text(
                text = stringResource(R.string.location_permission_rationale),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
            Button(onClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) {
                Text(stringResource(R.string.grant_permission))
            }
        } else {
            uiState.lastLocation?.let { loc ->
                if (loc.hasAccuracy()) {
                    Text(
                        text = stringResource(R.string.gps_accuracy_format, loc.accuracy),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }

            ImportSection(
                importState = importState,
                onImportClick = viewModel::importNearbyFromOpenStreetMap
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newCourseName,
                onValueChange = { newCourseName = it },
                label = { Text(stringResource(R.string.course_name_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    viewModel.addCourse(newCourseName) { newCourseId ->
                        expandedCourseId = newCourseId
                    }
                    newCourseName = ""
                },
                modifier = Modifier.padding(start = 12.dp)
            ) {
                Text(stringResource(R.string.add_course))
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(uiState.courses, key = { it.course.id }) { courseWithHoles ->
                CourseEditCard(
                    courseWithHoles = courseWithHoles,
                    expanded = expandedCourseId == courseWithHoles.course.id,
                    hasLocation = uiState.lastLocation != null,
                    onToggleExpand = {
                        expandedCourseId =
                            if (expandedCourseId == courseWithHoles.course.id) null
                            else courseWithHoles.course.id
                    },
                    onAddHole = { viewModel.addHole(courseWithHoles.course.id) },
                    onDeleteCourse = { viewModel.deleteCourse(courseWithHoles) },
                    onDeleteHole = { hole -> viewModel.deleteHole(hole) },
                    onRecordPin = { holeId, pinType -> viewModel.recordPin(holeId, pinType) }
                )
            }
        }
    }
}

@Composable
private fun CourseEditCard(
    courseWithHoles: CourseWithHoles,
    expanded: Boolean,
    hasLocation: Boolean,
    onToggleExpand: () -> Unit,
    onAddHole: () -> Unit,
    onDeleteCourse: () -> Unit,
    onDeleteHole: (HoleEntity) -> Unit,
    onRecordPin: (Long, PinType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = courseWithHoles.course.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDeleteCourse) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(8.dp))
            courseWithHoles.sortedHoles.forEach { hole ->
                HoleEditRow(
                    hole = hole,
                    hasLocation = hasLocation,
                    onDelete = { onDeleteHole(hole) },
                    onRecordPin = { pinType -> onRecordPin(hole.id, pinType) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            OutlinedButton(onClick = onAddHole, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_hole))
            }
        }
    }
}

@Composable
private fun HoleEditRow(
    hole: HoleEntity,
    hasLocation: Boolean,
    onDelete: () -> Unit,
    onRecordPin: (PinType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.hole_label_format, hole.holeNumber),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PinRecordButton(
                label = stringResource(R.string.record_back_pin),
                recorded = hole.backLat != null,
                enabled = hasLocation,
                onClick = { onRecordPin(PinType.BACK) },
                modifier = Modifier.weight(1f)
            )
            PinRecordButton(
                label = stringResource(R.string.record_center_pin),
                recorded = hole.centerLat != null,
                enabled = hasLocation,
                onClick = { onRecordPin(PinType.CENTER) },
                modifier = Modifier.weight(1f)
            )
            PinRecordButton(
                label = stringResource(R.string.record_front_pin),
                recorded = hole.frontLat != null,
                enabled = hasLocation,
                onClick = { onRecordPin(PinType.FRONT) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ImportSection(
    importState: ImportState,
    onImportClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.import_section_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.osm_attribution),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onImportClick, enabled = !importState.isLoading) {
                Text(stringResource(R.string.import_nearby_button))
            }
            if (importState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .size(28.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        importState.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = if (importState.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

@Composable
private fun PinRecordButton(
    label: String,
    recorded: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (recorded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (recorded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (recorded) stringResource(R.string.pin_recorded) else stringResource(R.string.pin_not_recorded),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
