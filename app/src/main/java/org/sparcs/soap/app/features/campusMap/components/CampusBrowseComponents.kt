@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.*
import java.time.LocalDateTime

@Composable
internal fun CampusFilters(selected: CampusFilter?, onSelect: (CampusFilter?) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("campus-filters")) {
        items(CampusFilter.entries, key = { it.name }) { filter ->
            FilterChip(selected = selected == filter, onClick = { onSelect(if (selected == filter) null else filter) },
                label = { Text(stringResource(filter.titleRes)) },
                shape = androidx.compose.foundation.shape.CircleShape,
                leadingIcon = if (selected == filter) ({ Icon(filter.icon, null, Modifier.size(16.dp)) }) else null,
                modifier = Modifier.testTag("campus-filter-${filter.name}"),
                colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface,
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer))
        }
    }
}

@Composable
internal fun CampusPlaceIcon(place: CampusPlace, modifier: Modifier = Modifier) {
    Surface(modifier.size(40.dp), shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Box(contentAlignment = Alignment.Center) {
            Icon(place.category.icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun CampusPlaceSubtitle(place: CampusPlace) {
    Text(listOfNotNull(stringResource(place.category.titleRes), place.locationCode, place.displayFloor).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun CampusPlaceStatus(place: CampusPlace, model: CampusMapViewModel, now: LocalDateTime) {
    val next = if (place.category == CampusCategory.OlevStop) model.data.timetable.upcoming(place.id, now, 1).firstOrNull() else null
    val text = when {
        next != null -> "${stringResource(R.string.campus_next)} ${departureText(next, now)}"
        place.hours.isNotEmpty() -> stringResource(place.openingState(now).titleRes)
        else -> stringResource(place.category.titleRes)
    }
    Text("$text · ${distanceText(model.distance(place))}", style = MaterialTheme.typography.bodySmall,
        maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun CampusPlaceCarousel(places: List<CampusPlace>, model: CampusMapViewModel, now: LocalDateTime, onSelect: (String) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("campus-place-carousel")) {
        items(places, key = { it.id }) { place ->
            ElevatedCard(onClick = { onSelect(place.id) }, shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.width(248.dp).testTag("campus-place-${place.id}")) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CampusPlaceIcon(place)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(place.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        CampusPlaceStatus(place, model, now)
                    }
                    if (place.id in model.pinnedIds) Icon(Icons.Rounded.Bookmark, stringResource(R.string.campus_pinned),
                        Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
internal fun CampusPlaceRow(place: CampusPlace, model: CampusMapViewModel, now: LocalDateTime, onSelect: (String) -> Unit,
    modifier: Modifier = Modifier) {
    ListItem(headlineContent = { Text(place.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Column { CampusPlaceSubtitle(place); CampusPlaceStatus(place, model, now) } },
        leadingContent = { CampusPlaceIcon(place) },
        modifier = modifier.clickable { onSelect(place.id) }.testTag("campus-place-${place.id}"),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow))
}
