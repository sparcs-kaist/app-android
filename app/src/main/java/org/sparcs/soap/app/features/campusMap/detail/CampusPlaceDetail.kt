@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.detail

import androidx.compose.foundation.basicMarquee
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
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
    onSelect: (String) -> Unit, onClose: () -> Unit, expanded: Boolean, onToggleExpanded: (() -> Unit)?,
    modifier: Modifier = Modifier) {
    val korean = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ko"
    val description = if (korean) place.descriptionKo ?: place.description else place.description
    val hoursNote = if (korean) place.hoursNoteKo ?: place.hoursNote else place.hoursNote
    val context = LocalContext.current
    val actions = remember(context) { CampusPlaceActions(context) }
    var choosingStart by rememberSaveable(place.id) { mutableStateOf(false) }
    val walk = model.activeWalk?.takeIf { it.first.end == place.id }
    if (choosingStart) CampusWalkDialog(place, model, actions) { choosingStart = false }
    val menu = model.data.menus.firstOrNull { it.placeId == place.id }
    val facilities = model.facilities(place)
    val building = model.building(place)
    var hoursExpanded by rememberSaveable(place.id) { mutableStateOf(false) }
    val saved = place.id in model.pinnedIds
    Column(modifier.fillMaxWidth().testTag("campus-place-detail")) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(place.displayName, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, softWrap = false,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE).testTag("campus-detail-name"))
                CampusPlaceSubtitle(place)
            }
            if (onToggleExpanded != null) IconButton(onClick = onToggleExpanded, shapes = IconButtonDefaults.shapes()) {
                Icon(if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    stringResource(if (expanded) R.string.campus_detail_collapse else R.string.campus_detail_expand))
            }
            IconButton(onClick = { actions.share(place) }, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Share, stringResource(R.string.campus_share))
            }
            FilledTonalIconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Close, stringResource(R.string.campus_detail_close))
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.weight(1f).testTag("campus-details-list")) {
            insetItem {
                // One prominent action with what it costs to get there, and two quiet ones beside it.
                val height = ButtonDefaults.MediumContainerHeight
                val meters = walk?.second?.meters?.toDouble() ?: model.distance(place)
                val minutes = walk?.second?.let { (it.seconds + 59) / 60 } ?: (meters / 75).roundToInt().coerceAtLeast(1)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { choosingStart = true }, shapes = ButtonDefaults.shapesFor(height),
                        contentPadding = ButtonDefaults.contentPaddingFor(height),
                        modifier = Modifier.weight(1f).heightIn(min = height)) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
                        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.campus_directions), style = MaterialTheme.typography.titleMediumEmphasized,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(R.string.campus_walk_estimate, distanceText(meters), minutes),
                                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (place.phone != null) FilledTonalIconButton(onClick = { actions.call(place) }, shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(IconButtonDefaults.mediumContainerSize())) {
                        Icon(Icons.Rounded.Call, stringResource(R.string.campus_call), Modifier.size(IconButtonDefaults.mediumIconSize))
                    }
                    FilledTonalIconToggleButton(checked = saved, onCheckedChange = { model.togglePin(place.id) },
                        shapes = IconButtonDefaults.toggleableShapes(),
                        modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()).testTag("campus-pin")) {
                        Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            stringResource(if (saved) R.string.campus_unpin else R.string.campus_pin), Modifier.size(IconButtonDefaults.mediumIconSize))
                    }
                }
                if (walk != null) Text(stringResource(R.string.campus_walk_summary, model.place(walk.first.start)?.displayName.orEmpty(),
                        minutes, distanceText(meters)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp))
                if (walk?.second?.offline == true) {
                    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                    TextButton(onClick = { uriHandler.openUri("https://www.openstreetmap.org/copyright") }) {
                        Text(stringResource(R.string.campus_walk_attribution), style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (model.data.isPreview) Text(stringResource(R.string.campus_sample_notice),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp))
            }
            if (place.category != CampusCategory.OlevStop) summaryItem(place, model.reviewsFor(place.id), menu, now)
            if (place.hasSampleDetails) insetItem {
                Text(stringResource(R.string.campus_bundled_details), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
            }
            if (place.category == CampusCategory.OlevStop) {
                item { CampusOlevArrivals(place, model.data.timetable, now) }
                insetItem { CampusOlevStops(place.id, model, now, onSelect) }
            }
            if (menu != null) insetItem { CampusMenuSection(menu) }
            if (description != null) insetItem {
                CampusDetailSection(stringResource(R.string.campus_about)) {
                    Text(description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("campus-place-description"))
                }
            }
            if (facilities.isNotEmpty()) insetItem {
                CampusDetailSection(stringResource(R.string.campus_inside), contained = false) {
                    CampusPlaceGroup(facilities, model, now, onSelect)
                }
            }
            if (place.hours.isNotEmpty() || hoursNote != null) insetItem {
                CampusDetailSection(stringResource(R.string.campus_hours), contained = false) {
                    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = campusGroupColor) {
                        Column(Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
                            if (place.hours.isNotEmpty()) {
                                val state = place.openingState(now)
                                val hoursState = stringResource(if (hoursExpanded) R.string.campus_expanded else R.string.campus_collapsed)
                                val turn by animateFloatAsState(if (hoursExpanded) 180f else 0f,
                                    MaterialTheme.motionScheme.defaultSpatialSpec(), label = "campus-hours-chevron")
                                Row(Modifier.fillMaxWidth()
                                    .clickable(role = Role.Button) { hoursExpanded = !hoursExpanded }
                                    .semantics { stateDescription = hoursState }.testTag("campus-hours-toggle")
                                    .heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(state.titleRes), Modifier.weight(1f), color = state.color,
                                        style = MaterialTheme.typography.titleMediumEmphasized)
                                    Icon(Icons.Rounded.ExpandMore, null, Modifier.rotate(turn), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (hoursExpanded) {
                                    val days = stringArrayResource(R.array.campus_weekdays)
                                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        place.hours.sortedBy { it.day }.forEach { day ->
                                            val today = day.day == now.dayOfWeek.value
                                            val style = if (today) MaterialTheme.typography.bodyMediumEmphasized else MaterialTheme.typography.bodyMedium
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Text(days[day.day - 1], Modifier.weight(1f), style = style,
                                                    color = if (today) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(if (day.intervals.isEmpty()) stringResource(R.string.campus_closed) else
                                                    day.intervals.joinToString(", ") { "${minuteText(it.opens)}–${minuteText(it.closes)}" },
                                                    style = style, color = if (today) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                            hoursNote?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp,
                                        top = if (place.hours.isEmpty()) 16.dp else 0.dp))
                            }
                        }
                    }
                }
            }
            if (building != null || place.phone != null) insetItem {
                CampusDetailSection(stringResource(R.string.campus_details), contained = false) {
                    val count = listOfNotNull(building, place.phone).size
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (building != null) CampusPlaceRow(building, model, now, onSelect,
                            Modifier.clip(ListItemDefaults.segmentedShapes(0, count).shape))
                        place.phone?.let { phone ->
                            CampusActionRow(Icons.Rounded.Call, phone, count - 1, count, overline = stringResource(R.string.campus_phone)) {
                                actions.call(place)
                            }
                        }
                    }
                }
            }
            insetItem { CampusReviews(place, model) }
            insetItem {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CampusActionRow(Icons.Rounded.Map, stringResource(R.string.campus_open_map), 0, 3) { actions.open(place) }
                    CampusActionRow(Icons.Rounded.ContentCopy, stringResource(R.string.campus_copy), 1, 3) { actions.copy(place) }
                    CampusActionRow(Icons.Rounded.Flag, stringResource(R.string.campus_report), 2, 3) { actions.report(place) }
                }
            }
        }
    }
}

private class CampusSummaryItem(val title: String, val value: String, val color: Color? = null)

/** What matters at a glance, as a row of connected tiles. */
private fun LazyListScope.summaryItem(place: CampusPlace, reviews: List<CampusReview>, menu: CampusMenu?, now: LocalDateTime) = item {
    val items = buildList {
        if (place.hours.isNotEmpty()) {
            val state = place.openingState(now)
            add(CampusSummaryItem(stringResource(R.string.campus_summary_hours), stringResource(state.titleRes), state.color))
        }
        if (reviews.isNotEmpty()) {
            val count = androidx.compose.ui.res.pluralStringResource(R.plurals.campus_summary_ratings, reviews.size, reviews.size)
            add(CampusSummaryItem(count, stringResource(R.string.campus_summary_stars, reviews.map { it.rating }.average())))
        } else if (place.category !in setOf(CampusCategory.Gate, CampusCategory.Parking)) {
            add(CampusSummaryItem(stringResource(R.string.campus_summary_rating), stringResource(R.string.campus_summary_unrated)))
        }
        val price = menu?.sections?.flatMap { it.items }?.minOfOrNull { it.price }
        if (price != null) {
            add(CampusSummaryItem(stringResource(R.string.campus_summary_price), stringResource(R.string.campus_summary_won, price)))
        } else if (place.code != null) {
            add(CampusSummaryItem(stringResource(R.string.campus_summary_code), place.code))
        }
    }
    if (items.isEmpty()) return@item
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEachIndexed { index, item ->
            val outer = 20.dp
            val inner = 4.dp
            val start = if (index == 0) outer else inner
            val end = if (index == items.lastIndex) outer else inner
            Surface(Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(start, end, end, start), color = campusGroupColor) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(item.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.value, style = MaterialTheme.typography.titleMediumEmphasized, color = item.color ?: Color.Unspecified,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun LazyListScope.insetItem(content: @Composable ColumnScope.() -> Unit) {
    item { Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), content = content) }
}

/** One row of a segmented group that does something: opens, copies, calls. */
@Composable
private fun CampusActionRow(icon: ImageVector, title: String, index: Int, count: Int, overline: String? = null, onClick: () -> Unit) {
    ListItem(headlineContent = { Text(title) },
        overlineContent = overline?.let { { Text(it) } },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        modifier = Modifier.clip(ListItemDefaults.segmentedShapes(index, count).shape).clickable(role = Role.Button, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = campusGroupColor))
}

/**
 * A titled part of the sheet. Text and other loose content sits in a tonal container; content that
 * is already a segmented group of rows brings its own and passes `contained = false`.
 */
@Composable
internal fun CampusDetailSection(title: String, contained: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CampusDetailHeading(title)
        if (contained) Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = campusGroupColor) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        } else Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun CampusDetailHeading(title: String) {
    Text(title, modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLargeEmphasized)
}
