@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.*
import org.sparcs.soap.app.features.campusMap.components.*
import org.sparcs.soap.app.shared.views.contentViews.SegmentedSection
import java.time.LocalDateTime

@Composable
internal fun CampusPlaceDetail(place: CampusPlace, model: CampusMapViewModel, now: LocalDateTime,
    onSelect: (String) -> Unit, onClose: () -> Unit, expanded: Boolean, onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val actions = remember(context) { CampusPlaceActions(context) }
    val menu = model.data.menus.firstOrNull { it.placeId == place.id }
    val facilities = model.facilities(place)
    val building = model.building(place)
    var hoursExpanded by rememberSaveable(place.id) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().testTag("campus-place-detail")) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(place.name, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("campus-detail-name"))
                CampusPlaceSubtitle(place)
            }
            IconButton(onClick = onToggleExpanded, shapes = IconButtonDefaults.shapes()) {
                Icon(if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    stringResource(if (expanded) R.string.campus_detail_collapse else R.string.campus_detail_expand))
            }
            IconButton(onClick = { actions.share(place) }, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Share, stringResource(R.string.campus_share))
            }
            IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Close, stringResource(R.string.campus_detail_close))
            }
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.weight(1f).testTag("campus-details-list")) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { actions.directions(place) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.DirectionsWalk, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.campus_directions))
                    }
                    FilledTonalButton(onClick = { model.togglePin(place.id) }, shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.testTag("campus-pin")) {
                        Icon(if (place.id in model.pinnedIds) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(if (place.id in model.pinnedIds) R.string.campus_unpin else R.string.campus_pin))
                    }
                    if (place.phone != null) FilledTonalIconButton(onClick = { actions.call(place) }) {
                        Icon(Icons.Rounded.Call, stringResource(R.string.campus_call))
                    }
                }
                Text(stringResource(R.string.campus_distance, distanceText(model.distance(place))),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
                if (model.data.isPreview) Text(stringResource(R.string.campus_sample_notice),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp))
            }
            if (place.category == CampusCategory.OlevStop) {
                item { CampusOlevArrivals(place, model.data.timetable, now, model.data.isPreview) }
                item { CampusOlevStops(place.id, model, now, onSelect) }
            }
            if (menu != null) item { CampusMenuSection(menu) }
            if (place.description != null) item {
                SegmentedSection(stringResource(R.string.campus_about), 1, icon = Icons.Rounded.Info) {
                    Text(place.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("campus-place-description"))
                }
            }
            if (facilities.isNotEmpty()) item {
                SegmentedSection(stringResource(R.string.campus_inside), facilities.size, icon = Icons.Rounded.Storefront,
                    contentPadding = PaddingValues(0.dp)) { index -> CampusPlaceRow(facilities[index], model, now, onSelect) }
            }
            if (place.hours.isNotEmpty() || place.hoursNote != null) item {
                SegmentedSection(stringResource(R.string.campus_hours), 1, icon = Icons.Rounded.Schedule) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (place.hours.isNotEmpty()) {
                            TextButton(onClick = { hoursExpanded = !hoursExpanded }, modifier = Modifier.fillMaxWidth().testTag("campus-hours-toggle")) {
                                Text(stringResource(place.openingState(now).titleRes), Modifier.weight(1f))
                                Icon(if (hoursExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                            }
                            if (hoursExpanded) {
                                val days = stringArrayResource(R.array.campus_weekdays)
                                place.hours.sortedBy { it.day }.forEach { day ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(days[day.day - 1], style = MaterialTheme.typography.bodySmall)
                                        Text(if (day.intervals.isEmpty()) stringResource(R.string.campus_closed) else
                                            day.intervals.joinToString(", ") { "${minuteText(it.opens)}–${minuteText(it.closes)}" },
                                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        place.hoursNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            if (building != null) item {
                SegmentedSection(stringResource(R.string.campus_located_in), 1, contentPadding = PaddingValues(0.dp)) {
                    CampusPlaceRow(building, model, now, onSelect)
                }
            }
            item { CampusReviews(place, model) }
            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { actions.open(place) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Map, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.campus_open_map))
                    }
                    OutlinedButton(onClick = { actions.copy(place) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.ContentCopy, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.campus_copy))
                    }
                    TextButton(onClick = { actions.report(place) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.campus_report))
                    }
                }
            }
        }
    }
}
