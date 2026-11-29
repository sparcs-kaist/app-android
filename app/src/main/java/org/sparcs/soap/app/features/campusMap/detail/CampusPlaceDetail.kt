@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.*
import org.sparcs.soap.app.features.campusMap.components.*
import java.time.LocalDateTime

@Composable
internal fun CampusPlaceDetail(place: CampusPlace, model: CampusMapViewModel, now: LocalDateTime,
    onSelect: (String) -> Unit, onClose: () -> Unit, expanded: Boolean, onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val actions = remember(context) { CampusPlaceActions(context) }
    var choosingStart by rememberSaveable(place.id) { mutableStateOf(false) }
    val walk = model.activeWalk?.takeIf { it.first.end == place.id }
    if (choosingStart) CampusWalkDialog(place, model, actions) { choosingStart = false }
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
            verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.weight(1f).testTag("campus-details-list")) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { choosingStart = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f)) {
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
                val distanceLabel = if (walk == null) stringResource(R.string.campus_distance, distanceText(model.distance(place)))
                    else stringResource(R.string.campus_walk_summary, model.place(walk.first.start)?.name.orEmpty(),
                        (walk.second.seconds + 59) / 60, distanceText(walk.second.meters.toDouble()))
                Text(distanceLabel,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
                if (walk?.second?.offline == true) {
                    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                    TextButton(onClick = { uriHandler.openUri("https://www.openstreetmap.org/copyright") }) {
                        Text(stringResource(R.string.campus_walk_attribution), style = MaterialTheme.typography.labelSmall)
                    }
                }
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
                CampusDetailSection(stringResource(R.string.campus_about)) {
                    Text(place.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("campus-place-description"))
                }
            }
            if (facilities.isNotEmpty()) item {
                CampusDetailSection(stringResource(R.string.campus_inside)) {
                    facilities.forEach { CampusPlaceRow(it, model, now, onSelect) }
                }
            }
            if (place.hours.isNotEmpty() || place.hoursNote != null) item {
                CampusDetailSection(stringResource(R.string.campus_hours)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (place.hours.isNotEmpty()) {
                            val hoursState = stringResource(if (hoursExpanded) R.string.campus_expanded else R.string.campus_collapsed)
                            TextButton(
                                onClick = { hoursExpanded = !hoursExpanded },
                                modifier = Modifier.fillMaxWidth().semantics { stateDescription = hoursState }.testTag("campus-hours-toggle")
                            ) {
                                Text(stringResource(place.openingState(now).titleRes), Modifier.weight(1f))
                                Icon(if (hoursExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                            }
                            if (hoursExpanded) {
                                HorizontalDivider()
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
                CampusDetailSection(stringResource(R.string.campus_located_in)) {
                    CampusPlaceRow(building, model, now, onSelect)
                }
            }
            place.phone?.let { phone ->
                item {
                    CampusDetailSection(stringResource(R.string.campus_phone)) {
                        TextButton(onClick = { actions.call(place) }) { Text(phone) }
                    }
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

@Composable
internal fun CampusDetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CampusDetailHeading(title)
        content()
    }
}

@Composable
internal fun CampusDetailHeading(title: String) {
    Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLargeEmphasized)
}
