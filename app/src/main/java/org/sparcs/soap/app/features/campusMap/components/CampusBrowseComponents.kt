@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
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
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.compose.ui.platform.LocalConfiguration

@Composable
internal fun CampusFilters(selected: CampusFilter?, onSelect: (CampusFilter?) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("campus-filters")) {
        items(CampusFilter.entries, key = { it.name }) { filter ->
            ToggleButton(
                checked = selected == filter,
                onCheckedChange = { onSelect(if (it) filter else null) },
                modifier = Modifier.testTag("campus-filter-${filter.name}"),
                colors = ToggleButtonDefaults.colors(
                    containerColor = CardDefaults.cardColors().containerColor,
                    checkedContainerColor = filter.tintCategory.poiColor,
                    checkedContentColor = filter.tintCategory.poiContentColor,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(if (selected == filter) Icons.Rounded.Check else filter.icon, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(filter.titleRes))
            }
        }
    }
}

@Composable
internal fun CampusPlaceIcon(place: CampusPlace, modifier: Modifier = Modifier) {
    Surface(modifier.size(40.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
        Box(contentAlignment = Alignment.Center) {
            Icon(place.category.icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
internal fun CampusPlaceSubtitle(place: CampusPlace) {
    Text(listOfNotNull(stringResource(place.category.titleRes), place.locationCode, place.displayFloor).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun CampusPlaceStatus(place: CampusPlace, model: CampusMapViewModel, now: LocalDateTime, showLocationCode: Boolean = false, maxLines: Int = 2) {
    val next = if (place.category == CampusCategory.OlevStop) model.data.timetable.upcoming(place.id, now, 1).firstOrNull() else null
    val text = when {
        next != null -> "${stringResource(R.string.campus_next)} ${departureText(next, now)}"
        place.hours.isNotEmpty() -> stringResource(place.openingState(now).titleRes)
        else -> null
    }
    val details = listOfNotNull(place.locationCode.takeIf { showLocationCode }, text, distanceText(model.distance(place)))
    Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun CampusPlaceCarousel(places: List<CampusPlace>, model: CampusMapViewModel, now: LocalDateTime, onSelect: (String) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("campus-place-carousel")) {
        items(places, key = { it.id }) { place ->
            ElevatedCard(onClick = { onSelect(place.id) }, shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = CardDefaults.cardColors().containerColor),
                modifier = Modifier.width(248.dp).testTag("campus-place-${place.id}")) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampusPlaceIcon(place)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(place.displayName, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (place.category == CampusCategory.OlevStop) {
                            val next = model.data.timetable.upcoming(place.id, now, 1).firstOrNull()
                            Text(nextBusLabel(next, now), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            CampusPlaceStatus(place, model, now, showLocationCode = true, maxLines = 1)
                        }
                    }
                    CampusSaveButton(place, model)
                }
            }
        }
    }
}

@Composable
internal fun nextBusLabel(next: LocalDateTime?, now: LocalDateTime): String {
    if (next == null) return stringResource(R.string.campus_no_departures)
    val minutes = Duration.between(now, next).toMinutes()
    if (minutes < 1) return stringResource(R.string.campus_bus_due)
    if (minutes < 60) return stringResource(R.string.campus_bus_in_minutes, minutes)
    val sameDay = next.toLocalDate() == now.toLocalDate()
    val locale = LocalConfiguration.current.locales[0]
    val time = android.text.format.DateFormat.getBestDateTimePattern(locale, if (sameDay) "Hm" else "EEEHm")
    return stringResource(R.string.campus_bus_at, next.format(DateTimeFormatter.ofPattern(time, locale)))
}

@Composable
internal fun CampusSaveButton(place: CampusPlace, model: CampusMapViewModel) {
    val saved = place.id in model.pinnedIds
    FilledTonalIconToggleButton(
        checked = saved,
        onCheckedChange = { model.togglePin(place.id) },
        shapes = IconButtonDefaults.toggleableShapes(),
    ) {
        Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
            stringResource(if (saved) R.string.campus_unpin else R.string.campus_pin) + " · " + place.displayName)
    }
}

@Composable
internal fun CampusPlaceRow(place: CampusPlace, model: CampusMapViewModel, now: LocalDateTime, onSelect: (String) -> Unit,
    modifier: Modifier = Modifier, trailingContent: (@Composable () -> Unit)? = null) {
    ListItem(headlineContent = { Text(place.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Column { CampusPlaceSubtitle(place); CampusPlaceStatus(place, model, now) } },
        leadingContent = { CampusPlaceIcon(place) }, trailingContent = trailingContent,
        modifier = modifier.clickable { onSelect(place.id) }.testTag("campus-place-${place.id}"),
        colors = ListItemDefaults.colors(containerColor = CardDefaults.cardColors().containerColor))
}
