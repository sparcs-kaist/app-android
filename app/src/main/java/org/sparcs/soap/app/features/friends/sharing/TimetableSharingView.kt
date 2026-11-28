package org.sparcs.soap.app.features.friends.sharing

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.TimetableSharing
import org.sparcs.soap.app.features.friends.FriendsMessage
import org.sparcs.soap.app.features.friends.components.exceptBottom
import org.sparcs.soap.app.features.friends.sharing.TimetableSharingViewModel.ListState
import org.sparcs.soap.app.features.friends.sharing.TimetableSharingViewModel.SharingState
import org.sparcs.soap.app.features.navigationBar.Channel
import org.sparcs.soap.app.features.timetable.components.TimetableGrid
import org.sparcs.soap.app.shared.extensions.analyticsScreen
import org.sparcs.soap.app.shared.views.contentViews.GlobalAlertDialog
import org.sparcs.soap.app.theme.ui.LocalTimetableTheme

/** Opens one semester's page of [TimetableSharingListView]. */
fun NavController.navigateToTimetableSharing(semester: Semester) {
    navigate("${Channel.TimetableSharingSemester.name}/${semester.year}/${semester.semesterType.intValue}")
}

/**
 * Each semester with the timetable friends see for it; a semester opens its page, with a
 * preview and the choices.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableSharingListView(
    viewModel: TimetableSharingViewModelProtocol,
    navController: NavController,
) {
    val listState by viewModel.listState.collectAsState()
    val semesters by viewModel.semesters.collectAsState()
    val sharings by viewModel.sharings.collectAsState()
    val alertState by viewModel.alertState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.timetable_sharing_title)) },
                navigationIcon = { BackButton(navController) },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.analyticsScreen("TimetableSharing")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.exceptBottom())
        ) {
            when (val current = listState) {
                ListState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                is ListState.Error -> FriendsMessage(
                    icon = Icons.Rounded.Warning,
                    title = stringResource(R.string.friend_timetable_error_title),
                    message = current.error.localizedMessage ?: stringResource(R.string.error_unknown_try_again),
                    action = { Button(onClick = viewModel::load) { Text(stringResource(R.string.friends_try_again)) } }
                )

                ListState.Loaded -> PullToRefreshBox(
                    isRefreshing = false,
                    onRefresh = {
                        viewModel.load()
                        semesters.forEach(viewModel::loadSharing)
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 16.dp),
                    ) {
                        items(semesters, key = { it.id }) { semester ->
                            LaunchedEffect(semester.id) { viewModel.loadSharing(semester) }
                            SemesterRow(
                                semester = semester,
                                state = sharings[semester.id],
                                onClick = { navController.navigateToTimetableSharing(semester) },
                            )
                        }
                        item { SharingNotice(Modifier.padding(16.dp)) }
                    }
                }
            }
        }
    }

    GlobalAlertDialog(isPresented = alertState != null, state = alertState, onDismiss = viewModel::dismissAlert)
}

@Composable
private fun SemesterRow(semester: Semester, state: SharingState?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(semester.description) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                when (state) {
                    is SharingState.Loaded -> Text(
                        sharedName(state.sharing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    is SharingState.Error -> Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    else -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/**
 * One semester: a picker of the semester's timetables, as the timetable tab's, choosing what
 * friends see, over a preview of it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableSharingSemesterView(
    viewModel: TimetableSharingViewModelProtocol,
    semester: Semester,
    navController: NavController,
) {
    val sharings by viewModel.sharings.collectAsState()
    val previews by viewModel.previews.collectAsState()
    val savingSemesters by viewModel.savingSemesters.collectAsState()
    val alertState by viewModel.alertState.collectAsState()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    LaunchedEffect(semester.id) { viewModel.loadSharing(semester) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(semester.description) },
                navigationIcon = { BackButton(navController) },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.analyticsScreen("TimetableSharingSemester")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.exceptBottom())
        ) {
            when (val state = sharings[semester.id]) {
                is SharingState.Error -> FriendsMessage(
                    icon = Icons.Rounded.Warning,
                    title = stringResource(R.string.friend_timetable_error_title),
                    message = state.error.localizedMessage ?: stringResource(R.string.error_unknown_try_again),
                    action = {
                        Button(onClick = { viewModel.loadSharing(semester) }) { Text(stringResource(R.string.friends_try_again)) }
                    }
                )

                is SharingState.Loaded -> {
                    val sharedID = state.sharing.sharedTimetableID
                    LaunchedEffect(sharedID) { viewModel.loadPreview(sharedID, semester) }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(top = 8.dp, bottom = innerPadding.calculateBottomPadding() + 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(Modifier.fillMaxWidth()) {
                            Spacer(Modifier.weight(1f))
                            SharingPicker(
                                sharing = state.sharing,
                                // A choice waits for the one being saved.
                                enabled = semester.id !in savingSemesters,
                                onSelect = { viewModel.share(it, semester) },
                            )
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                // Keeps the grid usable on short (landscape) screens, as the main timetable does.
                                .height((screenHeight * 0.66f).coerceAtLeast(500.dp)),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = LocalTimetableTheme.current.backgroundColor ?: MaterialTheme.colorScheme.background
                            ),
                        ) {
                            val preview = previews[TimetableSharingViewModel.previewKey(sharedID, semester)]
                            Crossfade(targetState = preview, label = "SharingPreview") { table ->
                                Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                                    if (table == null) CircularProgressIndicator()
                                    else TimetableGrid(timetable = table)
                                }
                            }
                        }

                        SharingNotice()
                    }
                }

                else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }

    GlobalAlertDialog(isPresented = alertState != null, state = alertState, onDismiss = viewModel::dismissAlert)
}

/** The semester's timetables, and its enrolled lectures, with a check on the one friends see. */
@Composable
private fun SharingPicker(sharing: TimetableSharing, enabled: Boolean, onSelect: (Int?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val chooseLabel = stringResource(R.string.timetable_sharing_choose)
    Box {
        FilledTonalButton(onClick = { expanded = true }, enabled = enabled) {
            Text(sharedName(sharing), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (enabled) Icon(Icons.Rounded.ArrowDropDown, contentDescription = chooseLabel)
            else CircularProgressIndicator(Modifier.padding(start = 8.dp).size(16.dp), strokeWidth = 2.dp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val choices = listOf(null to stringResource(R.string.my_table)) +
                sharing.timetables.map { it.id to it.title.ifBlank { stringResource(R.string.untitled) } }
            choices.forEach { (id, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    // Every row keeps the check's room, so the choices line up.
                    leadingIcon = {
                        if (id == sharing.sharedTimetableID) Icon(Icons.Rounded.Check, contentDescription = null)
                        else Spacer(Modifier.size(24.dp))
                    },
                    onClick = {
                        expanded = false
                        onSelect(id)
                    },
                )
            }
        }
    }
}

/** The name of what friends see: a timetable's title, or the enrolled lectures. */
@Composable
private fun sharedName(sharing: TimetableSharing): String {
    val id = sharing.sharedTimetableID ?: return stringResource(R.string.my_table)
    val title = sharing.timetables.firstOrNull { it.id == id }?.title
    return title?.ifBlank { null } ?: stringResource(R.string.untitled)
}

/** Every friend sees the chosen timetable; said wherever the choice is made. */
@Composable
private fun SharingNotice(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(R.string.timetable_sharing_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BackButton(navController: NavController) {
    IconButton(onClick = { navController.popBackStack() }) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
    }
}
