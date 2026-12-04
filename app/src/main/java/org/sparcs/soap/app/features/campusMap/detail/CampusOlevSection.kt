@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.detail

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.*
import org.sparcs.soap.app.features.campusMap.components.*
import java.time.Duration
import java.time.LocalDateTime

@Composable
internal fun CampusOlevArrivals(place: CampusPlace, timetable: CampusOlevTimetable, now: LocalDateTime) {
    val arrivals = timetable.daySchedule(place.id, now)
    val next = arrivals.firstOrNull { it > now }
    val position = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(place.id, arrivals.firstOrNull()) {
        if (arrivals.isNotEmpty()) position.scrollToItem(arrivals.indexOfLast { it <= now }.coerceAtLeast(0))
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("campus-olev-arrivals")) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CampusDetailHeading(stringResource(R.string.campus_departures))
            if (timetable.departures.isNotEmpty()) Text(stringResource(R.string.campus_schedule_preview), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall)
            if (arrivals.isEmpty()) Text(stringResource(R.string.campus_no_departures), Modifier.padding(horizontal = 8.dp))
            arrivals.firstOrNull()?.let {
                Text(it.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)),
                    modifier = Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth().testTag("campus-departure-cards"),
            state = position,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(arrivals) { _, arrival ->
                Card(shape = if (arrival == next) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = if (arrival == next) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.width(130.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(when { arrival <= now -> R.string.campus_departed; arrival == next -> R.string.campus_next; else -> R.string.campus_scheduled }), style = MaterialTheme.typography.labelMedium)
                        val time = minuteText(arrival.hour * 60 + arrival.minute)
                        val minutes = Duration.between(now, arrival).toMinutes().toInt()
                        val countdown = if (arrival > now && minutes < 60) {
                            if (minutes == 0) stringResource(R.string.campus_departing)
                            else stringResource(R.string.campus_minutes_later, minutes)
                        } else null
                        val highlightCountdown = arrival == next && countdown != null
                        Text(if (highlightCountdown) countdown.orEmpty() else time,
                            style = if (arrival == next) MaterialTheme.typography.titleLargeEmphasized else MaterialTheme.typography.titleLarge,
                            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.titleLarge.fontSize),
                            maxLines = 1)
                        Text(if (highlightCountdown) time else countdown.orEmpty(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CampusOlevStops(selectedId: String, model: CampusMapViewModel, now: LocalDateTime, onSelect: (String) -> Unit) {
    val timetable = model.data.timetable
    val stops = timetable.stops.mapNotNull { model.place(it.placeId) }
    val inTransit = timetable.occupiedStops(now)
    if (stops.none { it.id == selectedId }) return
    CampusDetailSection(stringResource(R.string.campus_stops), contained = false) {
        Column {
            stops.forEachIndexed { index, stop ->
                val selected = stop.id == selectedId
                val color = MaterialTheme.colorScheme.primary
                val next = timetable.upcoming(stop.id, now, 1).firstOrNull()
                Row(Modifier.fillMaxWidth().clip(ListItemDefaults.segmentedShapes(index, stops.size).shape)
                    .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(end = 8.dp).height(IntrinsicSize.Min)
                    .clickable(enabled = !selected) { onSelect(stop.id) }
                    .testTag(if (selected) "campus-current-stop" else "campus-route-stop-$index"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(32.dp).fillMaxHeight()) {
                        Canvas(Modifier.fillMaxSize()) {
                            val top = if (index == 0) center.y else 0f
                            val bottom = if (index == stops.lastIndex) center.y else size.height
                            drawLine(color.copy(alpha = 0.55f), Offset(center.x, top), Offset(center.x, bottom), 3.dp.toPx())
                            drawCircle(color, if (selected) 8.dp.toPx() else 5.dp.toPx())
                        }
                        if (!selected) Surface(Modifier.size(7.dp).align(Alignment.Center), shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow) {}
                        if (stop.id in inTransit) Surface(Modifier.align(Alignment.BottomCenter).size(20.dp),
                            shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Icon(Icons.Rounded.DirectionsBus, stringResource(R.string.campus_bus_on_leg), Modifier.padding(3.dp))
                        }
                    }
                    Column(Modifier.weight(1f).heightIn(min = 56.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center) {
                        Text(stop.displayName, style = if (selected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                        if (selected) Text(stringResource(R.string.campus_selected_stop), style = MaterialTheme.typography.labelSmall, color = color)
                    }
                    if (next != null) Text(departureText(next, now), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
