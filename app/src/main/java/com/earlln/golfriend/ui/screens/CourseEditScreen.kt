package com.earlln.golfriend.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.earlln.golfriend.ui.theme.glassSurface
import com.earlln.golfriend.viewmodel.CourseEditViewModel
import com.earlln.golfriend.viewmodel.ImportState
import com.earlln.golfriend.viewmodel.NearbyCourse
import kotlin.math.roundToInt

/**
 * The course library. Everything here comes from OpenStreetMap — there is no
 * hole data to type in, so this screen only fetches, lists and deletes.
 */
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_to_round),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = stringResource(R.string.manage_courses),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        CourseSearchSection(
            importState = importState,
            onSearch = viewModel::searchCoursesByName,
            onImportHit = viewModel::importSearchResult,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        )

        ImportSection(
            importState = importState,
            hasPermission = hasPermission,
            onRequestPermission = {
                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            },
            onImport = viewModel::importNearbyFromOpenStreetMap,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(uiState.courses, key = { it.course.id }) { course ->
                CourseCard(course = course, onDelete = { viewModel.deleteCourse(course) })
            }
        }

        Text(
            text = stringResource(R.string.osm_attribution),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

/** Pull a course you are not standing on, by name. */
@Composable
private fun CourseSearchSection(
    importState: ImportState,
    onSearch: (String) -> Unit,
    onImportHit: (NearbyCourse) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }

    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.course_search_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.course_search_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { onSearch(query) },
                enabled = !importState.isLoading
            ) {
                Text(stringResource(R.string.course_search_button))
            }
        }
        Text(
            text = stringResource(R.string.course_search_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        importState.searchResults.forEach { course ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .glassSurface(RoundedCornerShape(12.dp))
                    .clickable { onImportHit(course) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = course.hit.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatDistance(course.distanceMeters),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp)
                )
                Text(
                    text = stringResource(R.string.import_nearby_button),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ImportSection(
    importState: ImportState,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.import_section_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = if (hasPermission) onImport else onRequestPermission,
                enabled = !importState.isLoading
            ) {
                Text(
                    text = if (hasPermission) {
                        stringResource(R.string.import_nearby_button)
                    } else {
                        stringResource(R.string.grant_permission)
                    }
                )
            }
            if (importState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
        importState.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = if (importState.isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun CourseCard(course: CourseWithHoles, onDelete: () -> Unit) {
    val holesWithPins = course.holes.count { it.hasAnyPin }
    val totalPar = course.holes.mapNotNull { it.par }.takeIf { it.isNotEmpty() }?.sum()
    val totalLength = course.holes.mapNotNull { it.lengthMeters }.takeIf { it.isNotEmpty() }?.sum()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = course.course.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = listOfNotNull(
                    stringResource(R.string.course_hole_count_format, holesWithPins),
                    totalPar?.let { stringResource(R.string.par_format, it) },
                    totalLength?.let { stringResource(R.string.hole_length_format, it.roundToInt()) }
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.delete),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

/** Metres up close, kilometres once a course is a drive away. */
@Composable
private fun formatDistance(meters: Double): String = if (meters >= 1_000) {
    stringResource(R.string.distance_km_format, meters / 1_000.0)
} else {
    stringResource(R.string.distance_m_format, meters.roundToInt())
}
