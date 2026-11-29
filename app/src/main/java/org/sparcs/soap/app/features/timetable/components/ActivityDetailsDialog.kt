package org.sparcs.soap.app.features.timetable.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.models.otl.ActivityRefreshRequiredException
import org.sparcs.soap.app.domain.models.otl.TimetableActivity
import org.sparcs.soap.app.features.timetable.TimetableViewModelProtocol
import org.sparcs.soap.app.features.timetable.activity.activityTimeRange
import org.sparcs.soap.app.theme.ui.Theme
import org.sparcs.soap.buddyPreviewSupport.otl.PreviewTimetableViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ActivityDetailsDialog(
    activity: TimetableActivity?,
    showActions: Boolean,
    viewModel: TimetableViewModelProtocol,
    onEdit: (TimetableActivity) -> Unit,
    onDismiss: () -> Unit,
) {
    val loadState by viewModel.loadState.collectAsState()
    val timetable by viewModel.selectedTimetable.collectAsState()
    var deleting by remember { mutableStateOf(false) }
    var refreshing by rememberSaveable { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (activity == null) return
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = { Text(activity.title) },
        text = {
            Column {
                if (activity.location.isNotBlank()) Text(activity.location)
                activity.ranges.forEach { Text(activityTimeRange(it)) }
                if (failed) Text(
                    stringResource(if (refreshing) R.string.activity_saved_refresh else R.string.activity_delete_error),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            if (deleting) LoadingIndicator()
            else if ((showActions && !loadState.isReadOnly) || refreshing) TextButton(onClick = {
                val tableID = timetable?.id?.toIntOrNull() ?: return@TextButton
                scope.launch {
                    deleting = true
                    try {
                        if (refreshing) viewModel.refreshActivityTable(tableID)
                        else viewModel.deleteActivity(tableID, activity.id)
                        refreshing = false
                        failed = false
                        onDismiss()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        refreshing = e is ActivityRefreshRequiredException || refreshing
                        failed = true
                    } finally {
                        deleting = false
                    }
                }
            }, shapes = ButtonDefaults.shapes()) { Text(stringResource(if (refreshing) R.string.activity_refresh else R.string.activity_delete)) }
            else TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.activity_close)) }
        },
        dismissButton = {
            if (showActions && !refreshing && !loadState.isReadOnly) TextButton(
                enabled = !deleting,
                shapes = ButtonDefaults.shapes(),
                onClick = { onDismiss(); onEdit(activity) }) {
                Text(stringResource(R.string.activity_edit))
            }
        }
    )
}

/** An activity's place and every time it takes, with nothing to change, such as a friend's. */
@Composable
fun ActivityInfoDialog(activity: TimetableActivity?, onDismiss: () -> Unit) {
    if (activity == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(activity.title) },
        text = {
            Column {
                if (activity.location.isNotBlank()) Text(activity.location)
                activity.ranges.forEach { Text(activityTimeRange(it)) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.activity_close)) }
        },
    )
}

@Composable
@Preview
private fun ActivityDetailsDialogPreview() {
    Theme {
        var showDialog by remember { mutableStateOf(true) }
        
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Button(onClick = { showDialog = true }, shapes = ButtonDefaults.shapes()) {
                Text("Show Dialog")
            }
            
            if (showDialog) {
                ActivityDetailsDialog(
                    activity = TimetableActivity(
                        id = 1,
                        title = "샘플 커스텀 일정",
                        location = "창의학습관 101호",
                        day = 1,
                        begin = 600,
                        end = 690
                    ),
                    showActions = true,
                    viewModel = PreviewTimetableViewModel(),
                    onEdit = {},
                    onDismiss = { showDialog = false }
                )
            }
        }
    }
}

