package org.sparcs.soap.app.features.campusMap.detail

import androidx.compose.foundation.layout.*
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
internal fun CampusOlevArrivals(place: CampusPlace, timetable: CampusOlevTimetable, now: LocalDateTime, preview: Boolean) {
    val arrivals = timetable.upcoming(place.id, now, 26)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("campus-olev-arrivals")) {
        CampusDetailHeading(stringResource(R.string.campus_departures))
        if (preview) Text(stringResource(R.string.campus_schedule_preview), style = MaterialTheme.typography.bodySmall)
        if (arrivals.isEmpty()) Text(stringResource(R.string.campus_no_departures))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(arrivals) { index, arrival ->
                Card(colors = CardDefaults.cardColors(containerColor = if (index == 0) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.width(130.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(if (index == 0) R.string.campus_next else R.string.campus_scheduled), style = MaterialTheme.typography.labelMedium)
                        Text(departureText(arrival, now), style = MaterialTheme.typography.titleLarge)
                        val minutes = Duration.between(now, arrival).toMinutes().toInt()
                        if (minutes < 60) Text(if (minutes < 1) stringResource(R.string.campus_departing)
                            else stringResource(R.string.campus_minutes_later, minutes), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CampusOlevStops(selectedId: String, model: CampusMapViewModel, now: LocalDateTime, onSelect: (String) -> Unit) {
    val stops = model.data.timetable.stops.mapNotNull { model.place(it.placeId) }
    CampusDetailSection(stringResource(R.string.campus_stops)) {
        stops.forEachIndexed { index, stop ->
            CampusPlaceRow(stop, model, now, onSelect,
                modifier = Modifier.testTag(if (stop.id == selectedId) "campus-current-stop" else "campus-route-stop-$index"))
        }
    }
}
