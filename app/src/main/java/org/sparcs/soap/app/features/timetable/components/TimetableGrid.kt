package org.sparcs.soap.app.features.timetable.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.sparcs.soap.app.domain.enums.otl.DayType
import org.sparcs.soap.app.domain.helpers.TimetableConstructor
import org.sparcs.soap.app.domain.models.otl.Lecture
import org.sparcs.soap.app.domain.models.otl.LectureItem
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableActivity
import org.sparcs.soap.app.domain.models.otl.activityFor
import org.sparcs.soap.app.domain.models.otl.activitySlots
import org.sparcs.soap.app.features.timetable.TimetableViewModelProtocol
import org.sparcs.soap.app.shared.formatters.formatHour
import org.sparcs.soap.app.theme.ui.LocalTimetableTheme
import org.sparcs.soap.app.theme.ui.Theme
import org.sparcs.soap.app.theme.ui.grayBB
import org.sparcs.soap.buddyPreviewSupport.otl.PreviewTimetableViewModel

@Composable
fun TimetableGrid(
    viewModel: TimetableViewModelProtocol,
    onLectureSelected: (Lecture) -> Unit = {},
    showDeleteDialog: (Lecture) -> Unit,
    onEditActivity: (TimetableActivity) -> Unit = {},
) {
    val timetable by viewModel.selectedTimetable.collectAsState()
    val isEditable by viewModel.isEditable.collectAsState()

    val candidateLecture by viewModel.candidateLecture.collectAsState()
    val isOverlapping by viewModel.isCandidateOverlapping.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    var selectedActivity by remember { mutableStateOf<TimetableActivity?>(null) }
    var activityActions by remember { mutableStateOf(false) }
    TimetableGrid(
        timetable = timetable,
        candidateLecture = candidateLecture,
        isEditable = isEditable,
        isOverlapping = isOverlapping,
        isLoading = isLoading,
        onLectureSelected = onLectureSelected,
        showDeleteDialog = showDeleteDialog,
        onActivitySelected = { activity, actions -> selectedActivity = activity; activityActions = actions },
    )
    ActivityDetailsDialog(selectedActivity, activityActions, viewModel, onEditActivity) { selectedActivity = null }
}

enum class TimetablePlacement { View, Render }

@Composable
fun TimetableGrid(
    timetable: Timetable?,
    placement: TimetablePlacement = TimetablePlacement.View,
    candidateLecture: Lecture? = null,
    isEditable: Boolean = false,
    isOverlapping: Boolean = false,
    isLoading: Boolean = false,
    onLectureSelected: (Lecture) -> Unit = {},
    showDeleteDialog: (Lecture) -> Unit = {},
    onActivitySelected: (TimetableActivity, Boolean) -> Unit = { _, _ -> },
    /** Lectures the user takes too, marked on a friend's timetable. */
    sharedLectureIDs: Set<Int> = emptySet(),
    /** Stands in for a timetable still loading: the day and hour labels are greyed. */
    isPlaceholder: Boolean = false,
) {
    val layout = remember(timetable, candidateLecture) { TimetableGridLayout.of(timetable, candidateLecture) }
    val visibleDays = layout.visibleDays
    val minMinutes = layout.minMinutes
    val maxMinutes = layout.maxMinutes
    val haptic = LocalHapticFeedback.current

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
    ) {
        val height = maxHeight

        DaysColumnHeader(visibleDays = visibleDays, isPlaceholder = isPlaceholder)

        TimesRowHeader(
            minMinutes = minMinutes,
            maxMinutes = maxMinutes,
            isPlaceholder = isPlaceholder
        )
        Row(
            modifier = Modifier
                .padding(start = TimetableConstructor.hoursWidth + 8.dp)
                .fillMaxWidth(),
        ) {
            visibleDays.forEach { day ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 2.dp, end = 2.dp)
                ) {
                    GridHorizontalLines(
                        minMinutes = minMinutes,
                        maxMinutes = maxMinutes
                    )

                    layout.activitiesByDay[day].orEmpty().forEach { activity ->
                        val top = TimetableConstructor.daysHeight + 14.dp
                        val usable = (height - top).coerceAtLeast(0.dp)
                        val activityHeight =
                            (usable * ((activity.end - activity.begin).toFloat() / (maxMinutes - minMinutes)) - 4.dp).coerceAtLeast(
                                1.dp
                            )
                        Column(
                            Modifier
                                .offset(y = top + usable * ((activity.begin - minMinutes).toFloat() / (maxMinutes - minMinutes)))
                                .height(activityHeight)
                                .fillMaxWidth()
                                .background(
                                    LocalTimetableTheme.current.colorFor(activity.id),
                                    RoundedCornerShape(4.dp)
                                )
                                .combinedClickable(enabled = placement == TimetablePlacement.View, onClick = {
                                    onActivitySelected(timetable.activityFor(activity), false)
                                }, onLongClick = if (isEditable) { {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onActivitySelected(timetable.activityFor(activity), true)
                                } } else null)
                                .padding(5.dp)
                        ) {
                            Text(
                                activity.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalTimetableTheme.current.textColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activity.location.isNotBlank()) Text(
                                activity.location,
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalTimetableTheme.current.textColor.copy(alpha = .8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    layout.lecturesByDay[day].orEmpty().forEach { item -> key(item.lecture.id, item.index) {
                        val top = TimetableConstructor.daysHeight + 14.dp
                        val usable = (height - top).coerceAtLeast(0.dp)
                        val range = (maxMinutes - minMinutes).toFloat()

                        // Animate where the class sits within the visible hours, not its size in dp,
                        // so cells glide when the hours change but follow the grid at once when it
                        // is resized (for example by dragging the preview's handle).
                        val animatedStart by animateFloatAsState(
                            targetValue = (item.lectureClass.begin - minMinutes) / range,
                            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                            label = "StartAnimation"
                        )
                        val animatedLength by animateFloatAsState(
                            targetValue = item.lectureClass.duration / range,
                            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                            label = "LengthAnimation"
                        )
                        val animatedCellHeight = (usable * animatedLength - 4.dp).coerceAtLeast(1.dp)
                        val animatedCellOffsetY = top + usable * animatedStart

                        val isCandidate =
                            item.lecture.id == candidateLecture?.id
                        val isConflict =
                            isCandidate && isOverlapping
                        val animatedAlpha by animateFloatAsState(
                            targetValue = if (isLoading) 0.5f else 1f,
                            label = "LectureAlpha"
                        )

                        TimetableGridCell(
                            lectureItem = item,
                            isCandidate = isCandidate,
                            isConflict = isConflict,
                            placement = placement,
                            isShared = item.lecture.id in sharedLectureIDs,
                            cellHeight = animatedCellHeight,
                            modifier = Modifier
                                .offset { IntOffset(0, animatedCellOffsetY.roundToPx()) }
                                .height(animatedCellHeight)
                                .fillMaxWidth()
                                .combinedClickable(
                                    enabled = placement == TimetablePlacement.View,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                        onLectureSelected(item.lecture)
                                    },
                                    onLongClick = if (isEditable) { {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showDeleteDialog(item.lecture)
                                    } } else null
                                )
                                .graphicsLayer { alpha = animatedAlpha }
                        )
                    } }
                }
            }
        }
    }

}

private data class TimetableGridLayout(
    val visibleDays: List<DayType>,
    val minMinutes: Int,
    val maxMinutes: Int,
    val lecturesByDay: Map<DayType, List<LectureItem>>,
    val activitiesByDay: Map<DayType, List<TimetableActivity>>,
) {
    companion object {
        fun of(timetable: Timetable?, candidateLecture: Lecture?): TimetableGridLayout {
            val visibleDays = timetable?.visibleDays ?: DayType.weekdays()
            val activities = timetable?.activitySlots.orEmpty()
            val times = timetable?.lectures.orEmpty().flatMap { it.classes } + candidateLecture?.classes.orEmpty()
            val minMinutes = ((times.map { it.begin } + activities.map { it.begin }).minOrNull()
                ?: TimetableDefaults.DEFAULT_MIN_MINUTES) / 60 * 60
            val maxMinutes = ((times.map { it.end } + activities.map { it.end }).maxOrNull()
                ?.let { (it / 60 + 1) * 60 } ?: TimetableDefaults.DEFAULT_MAX_MINUTES).coerceAtLeast(minMinutes + 60)
            return TimetableGridLayout(
                visibleDays = visibleDays,
                minMinutes = minMinutes,
                maxMinutes = maxMinutes,
                lecturesByDay = visibleDays.associateWith { day -> timetable?.getLectures(day, candidateLecture).orEmpty() },
                activitiesByDay = visibleDays.associateWith { day -> activities.filter { it.day == day.value } },
            )
        }
    }
}

@Composable
private fun DaysColumnHeader(visibleDays: List<DayType>, isPlaceholder: Boolean) {
    Row(
        modifier = Modifier
            .padding(start = TimetableConstructor.hoursWidth + 8.dp)
            .height(TimetableConstructor.daysHeight)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        visibleDays.forEach { day ->
            Text(
                text = stringResource(day.stringValue),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
                color = gridLabelColor(isPlaceholder),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TimesRowHeader(minMinutes: Int, maxMinutes: Int, isPlaceholder: Boolean) {
    val minHour = minMinutes / 60
    val maxHour = maxMinutes / 60

    BoxWithConstraints(
        modifier = Modifier
            .padding(top = TimetableConstructor.daysHeight)
            .width(TimetableConstructor.hoursWidth)
            .fillMaxHeight()
    ) {
        val context = LocalContext.current
        val totalHours = maxHour - minHour
        val spacing = (maxHeight - 15.dp) / totalHours

        (minHour until maxHour).forEachIndexed { index, hour ->
            Text(
                text = context.formatHour(hour),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                color = gridLabelColor(isPlaceholder),
                modifier = Modifier
                    .width(TimetableConstructor.hoursWidth)
                    .offset(y = spacing * index)
                    .padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun gridLabelColor(isPlaceholder: Boolean): Color {
    val color = LocalTimetableTheme.current.gridLabelColor ?: MaterialTheme.colorScheme.onSurface
    return if (isPlaceholder) color.copy(alpha = 0.38f) else color
}

@Composable
private fun GridHorizontalLines(minMinutes: Int, maxMinutes: Int) {
    val lineColor = LocalTimetableTheme.current.separatorColor ?: MaterialTheme.colorScheme.grayBB
    val animatedMinMinutes by animateIntAsState(
        targetValue = minMinutes,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "MinMinutesAnim"
    )
    val animatedMaxMinutes by animateIntAsState(
        targetValue = maxMinutes,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "MaxMinutesAnim"
    )
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = TimetableConstructor.daysHeight + 14.dp)
    ) {
        val duration = animatedMaxMinutes - animatedMinMinutes
        if (duration <= 0) return@Canvas

        val spacing = size.height / duration.toFloat() * 60f

        val hours = (minMinutes / 60) until (maxMinutes / 60)
        hours.forEachIndexed { i, _ ->
            val y = i * spacing
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
            drawLine(
                color = lineColor,
                start = Offset(0f, y + spacing / 2),
                end = Offset(size.width, y + spacing / 2),
                strokeWidth = 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
            )
        }
    }
}


object TimetableDefaults {
    const val DEFAULT_MIN_MINUTES = 540   // 8:00 AM
    const val DEFAULT_MAX_MINUTES = 1080  // 6:00 PM
}


@Preview
@Composable
private fun Preview() {
    Theme {
        TimetableGrid(
            viewModel = PreviewTimetableViewModel(),
            onLectureSelected = {},
            showDeleteDialog = {})
    }
}
