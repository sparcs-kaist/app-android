@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class)

package org.sparcs.soap.app.features.campusMap.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.*
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.compose.ui.platform.LocalConfiguration

/** The fill of grouped rows and tiles sitting on the sheet or the search surface. */
internal val campusGroupColor: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh

/** What floats over the map — search bar, chips, place cards: white in light theme, so it reads against the tiles. */
internal val campusFloatingColor: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerLowest

/** Open is green, closing soon and closed take the theme's own warning and error roles. */
internal val CampusOpeningState.color: Color
    @Composable get() = when (this) {
        CampusOpeningState.Open, CampusOpeningState.AllDay ->
            if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF81C995) else Color(0xFF1E8E3E)
        CampusOpeningState.ClosingSoon -> MaterialTheme.colorScheme.tertiary
        CampusOpeningState.Closed -> MaterialTheme.colorScheme.error
        CampusOpeningState.Unknown -> MaterialTheme.colorScheme.onSurfaceVariant
    }

@Composable
internal fun CampusFilters(selected: CampusFilter?, onSelect: (CampusFilter?) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("campus-filters")) {
        items(CampusFilter.entries, key = { it.name }) { filter ->
            val checked = selected == filter
            val content = filter.tintCategory.poiContentColor
            ElevatedFilterChip(
                selected = checked,
                onClick = { onSelect(if (checked) null else filter) },
                label = { Text(stringResource(filter.titleRes), style = MaterialTheme.typography.labelLargeEmphasized) },
                leadingIcon = {
                    // A chip insets its icon 8dp, which is tight against a fully rounded end; 6dp more balances the label's 16dp.
                    Icon(if (checked) Icons.Rounded.Check else filter.icon, null,
                        Modifier.padding(start = 6.dp).size(FilterChipDefaults.IconSize))
                },
                shape = CircleShape,
                colors = FilterChipDefaults.elevatedFilterChipColors(
                    containerColor = campusFloatingColor,
                    selectedContainerColor = filter.tintCategory.poiColor,
                    selectedLabelColor = content,
                    selectedLeadingIconColor = content,
                ),
                modifier = Modifier.height(40.dp).testTag("campus-filter-${filter.name}"),
            )
        }
    }
}

/** The category's own colour in an expressive shape, the same colour its pin has on the map. */
@Composable
internal fun CampusPlaceIcon(place: CampusPlace, modifier: Modifier = Modifier) {
    Surface(modifier.size(40.dp), shape = MaterialShapes.Cookie9Sided.toShape(), color = place.category.poiColor) {
        Box(contentAlignment = Alignment.Center) {
            Icon(place.category.icon, null, Modifier.size(20.dp), tint = place.category.poiContentColor)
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
    val state = place.openingState(now).takeIf { next == null && place.hours.isNotEmpty() }
    val status = when {
        next != null -> "${stringResource(R.string.campus_next)} ${departureText(next, now)}"
        state != null -> stringResource(state.titleRes)
        else -> null
    }
    val statusStyle = SpanStyle(color = state?.color ?: MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
    val code = place.locationCode.takeIf { showLocationCode }
    val distance = distanceText(model.distance(place))
    Text(buildAnnotatedString {
        if (code != null) append("$code · ")
        if (status != null) {
            withStyle(statusStyle) { append(status) }
            append(" · ")
        }
        append(distance)
    }, style = MaterialTheme.typography.bodySmall,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun CampusPlaceCarousel(places: List<CampusPlace>, model: CampusMapViewModel, now: LocalDateTime, onSelect: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("campus-place-carousel")) {
        items(places, key = { it.id }) { place ->
            var menu by remember { mutableStateOf(false) }
            val saved = place.id in model.pinnedIds
            Surface(shape = MaterialTheme.shapes.extraLarge, color = campusFloatingColor,
                shadowElevation = 3.dp, modifier = Modifier.width(232.dp).testTag("campus-place-${place.id}")) {
                // Saving lives behind a long press, so the card stays one tap target.
                Row(Modifier.combinedClickable(onClick = { onSelect(place.id) }, onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menu = true
                }).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CampusPlaceIcon(place)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(place.displayName, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (place.category == CampusCategory.OlevStop) {
                            val next = model.data.timetable.upcoming(place.id, now, 1).firstOrNull()
                            Text(nextBusLabel(next, now), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            CampusPlaceStatus(place, model, now, maxLines = 1)
                        }
                    }
                    // Inset from the card's rounded end so it sits as far in as the icon on the other side.
                    if (saved) Icon(Icons.Rounded.Bookmark, stringResource(R.string.campus_pinned), Modifier.padding(end = 8.dp).size(18.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (saved) R.string.campus_unpin else R.string.campus_pin)) },
                        leadingIcon = { Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null) },
                        onClick = { model.togglePin(place.id); menu = false },
                    )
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
    IconToggleButton(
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
        colors = ListItemDefaults.colors(containerColor = campusGroupColor))
}

/** Places as one segmented group: rounded at its ends, nearly square where rows meet. */
@Composable
internal fun CampusPlaceGroup(places: List<CampusPlace>, model: CampusMapViewModel, now: LocalDateTime, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        places.forEachIndexed { index, place ->
            CampusPlaceRow(place, model, now, onSelect,
                Modifier.clip(ListItemDefaults.segmentedShapes(index, places.size).shape))
        }
    }
}
