package org.sparcs.soap.app.features.campusMap.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.CampusMapViewModel
import org.sparcs.soap.app.features.campusMap.CampusPlace
import retrofit2.HttpException

@Composable
internal fun CampusWalkDialog(end: CampusPlace, model: CampusMapViewModel, actions: CampusPlaceActions, close: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var startId by rememberSaveable { mutableStateOf(model.activeWalk?.first?.takeIf { it.end == end.id }?.start) }
    val start = startId?.let(model::place)
    var pending by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableIntStateOf(0) }
    val external = error != 0
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = close, title = { Text(stringResource(R.string.campus_walk_from)) },
        text = {
            Column {
                OutlinedTextField(value = start?.name ?: query, onValueChange = {
                    startId = null
                    query = it
                    error = 0
                }, singleLine = true, enabled = !pending, label = { Text(stringResource(R.string.campus_search)) })
                if (start == null) LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(model.search(query).filter { it.coordinate != end.coordinate }, key = { it.id }) { place ->
                        ListItem(headlineContent = { Text(place.name) }, supportingContent = { Text(place.locationCode.orEmpty()) },
                            modifier = Modifier.clickable { startId = place.id })
                    }
                } else TextButton(onClick = { query = ""; startId = null; error = 0 }, enabled = !pending) {
                    Text(stringResource(R.string.campus_walk_change))
                }
                if (pending) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error != 0) Text(stringResource(error))
            }
        },
        confirmButton = {
            TextButton(enabled = start != null && !pending, onClick = {
                if (start == null || pending) return@TextButton
                if (external) {
                    actions.directions(start, end)
                    close()
                } else {
                    pending = true
                    scope.launch {
                        try {
                            model.showWalk(start.id, end.id)
                            close()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = if (e is HttpException && e.code() == 429) R.string.campus_walk_limit
                                else R.string.campus_walk_error
                        } finally {
                            pending = false
                        }
                    }
                }
            }) { Text(stringResource(if (external) R.string.campus_walk_external else R.string.campus_directions)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(android.R.string.cancel)) } })
}
