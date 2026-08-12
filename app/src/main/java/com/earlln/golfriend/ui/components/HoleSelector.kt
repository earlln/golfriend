package com.earlln.golfriend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.earlln.golfriend.data.HoleEntity

/** Vertical list — used in the wide (landscape) layout's side panel. */
@Composable
fun HoleSelector(
    holes: List<HoleEntity>,
    selectedHoleId: Long?,
    onHoleSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(holes, key = { it.id }) { hole ->
            HoleChip(
                hole = hole,
                selected = hole.id == selectedHoleId,
                onClick = { onHoleSelected(hole.id) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Horizontal scrolling row — used in the narrow (portrait) layout, above the readout. */
@Composable
fun HoleSelectorRow(
    holes: List<HoleEntity>,
    selectedHoleId: Long?,
    onHoleSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(holes, key = { it.id }) { hole ->
            HoleChip(
                hole = hole,
                selected = hole.id == selectedHoleId,
                onClick = { onHoleSelected(hole.id) },
                modifier = Modifier
                    .width(64.dp)
                    .aspectRatio(1f)
            )
        }
    }
}

@Composable
private fun HoleChip(
    hole: HoleEntity,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${hole.holeNumber}",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}
