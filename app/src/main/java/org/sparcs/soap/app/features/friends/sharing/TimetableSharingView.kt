package org.sparcs.soap.app.features.friends.sharing

import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import org.sparcs.soap.app.features.settings.components.SettingsSegmentRow
import org.sparcs.soap.app.features.settings.components.settingsSegmentedColors
import org.sparcs.soap.app.features.timetable.components.TimetableGrid
import org.sparcs.soap.app.shared.extensions.PullToRefreshHapticHandler
import org.sparcs.soap.app.shared.extensions.analyticsScreen
import org.sparcs.soap.app.shared.views.contentViews.ExpressiveMenu
import org.sparcs.soap.app.shared.views.contentViews.GlobalAlertDialog
import org.sparcs.soap.app.shared.views.contentViews.MenuGroup
import org.sparcs.soap.app.shared.views.contentViews.selectableMenuItemColors
import org.sparcs.soap.app.theme.ui.LocalTimetableTheme

/** Opens one semester's page of [TimetableSharingListView]. */
fun NavController.navigateToTimetableSharing(semester: Semester) {
    navigate("${Channel.TimetableSharingSemester.name}/${semester.year}/${semester.semesterType.intValue}")
}

/**
 * Each semester with the timetable friends see for it, as one segmented group; a semester opens
 * its page, with a preview and the choices.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TimetableSharingListView(
    viewModel: TimetableSharingViewModelProtocol,
    navController: NavController,
) {
    val listState by viewModel.listState.collectAsState()
    val semesters by viewModel.semesters.collectAsState()
    val sharings by viewModel.sharings.collectAsState()
    val alertState by viewModel.alertState.collectAsState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val pullState = rememberPullToRefreshState()
    // A pull's reload: until every semester has answered again.
    var isPullRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isPullRefreshing, sharings, listState) {
        if (isPullRefreshing && listState !is ListState.Loading &&
            semesters.none { sharings[it.id] == SharingState.Loading }
        ) isPullRefreshing = false
    }
    PullToRefreshHapticHandler(pullState, isPullRefreshing)

    Scaffold(
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(stringResource(R.string.timetable_sharing_title)) },
                navigationIcon = { BackButton(navController) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .analyticsScreen("TimetableSharing")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.exceptBottom())
        ) {
            when (val current = listState) {
                ListState.Loading -> LoadingIndicator(Modifier.align(Alignment.Center))

                is ListState.Error -> FriendsMessage(
                    icon = Icons.Rounded.Warning,
                    title = stringResource(R.string.friend_timetable_error_title),
                    message = current.error.localizedMessage ?: stringResource(R.string.error_unknown_try_again),
                    action = {
                        Button(onClick = viewModel::load, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.friends_try_again))
                        }
                    }
                )

                ListState.Loaded -> PullToRefreshBox(
                    isRefreshing = isPullRefreshing,
                    onRefresh = {
                        isPullRefreshing = true
                        viewModel.load()
                        semesters.forEach(viewModel::loadSharing)
                    },
                    state = pullState,
                    indicator = {
                        PullToRefreshDefaults.LoadingIndicator(
                            state = pullState,
                            isRefreshing = isPullRefreshing,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = innerPadding.calculateBottomPadding() + 16.dp),
                    ) {
                        itemsIndexed(semesters, key = { _, semester -> semester.id }) { index, semester ->
                            LaunchedEffect(semester.id) { viewModel.loadSharing(semester) }
                            SettingsSegmentRow(index = index, count = semesters.size, modifier = Modifier.animateItem()) {
                                SemesterRow(
                                    semester = semester,
                                    index = index,
                                    count = semesters.size,
                                    state = sharings[semester.id],
                                    onClick = { navController.navigateToTimetableSharing(semester) },
                                )
                            }
                        }
                        item(key = "notice") {
                            // 32dp lines the notice up with the content inside the group above.
                            SharingNotice(Modifier.padding(horizontal = 32.dp, vertical = 16.dp))
                        }
                    }
                }
            }
        }
    }

    GlobalAlertDialog(isPresented = alertState != null, state = alertState, onDismiss = viewModel::dismissAlert)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SemesterRow(semester: Semester, index: Int, count: Int, state: SharingState?, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = settingsSegmentedColors(),
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                when (state) {
                    is SharingState.Loaded -> Text(
                        sharedName(state.sharing),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    is SharingState.Error -> Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    else -> LoadingIndicator(Modifier.size(24.dp))
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            }
        },
    ) {
        Text(semester.description)
    }
}

/**
 * One semester: a picker of the semester's timetables, as the timetable tab's, choosing what
 * friends see, over a preview of it.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
                // The choice sits in the top bar, as in iOS's toolbar, over the preview it shows.
                actions = {
                    (sharings[semester.id] as? SharingState.Loaded)?.let { state ->
                        SharingPicker(
                            sharing = state.sharing,
                            isSaving = semester.id in savingSemesters,
                            onSelect = { viewModel.share(it, semester) },
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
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
                        Button(onClick = { viewModel.loadSharing(semester) }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.friends_try_again))
                        }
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
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (table == null) LoadingIndicator()
                                    else TimetableGrid(timetable = table)
                                }
                            }
                        }

                        SharingNotice(Modifier.padding(horizontal = 16.dp))
                    }
                }

                else -> LoadingIndicator(Modifier.align(Alignment.Center))
            }
        }
    }

    GlobalAlertDialog(isPresented = alertState != null, state = alertState, onDismiss = viewModel::dismissAlert)
}

/**
 * The semester's enrolled lectures, then its timetables, in an expressive menu with the one
 * friends see highlighted. A choice waits for the one being saved.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SharingPicker(
    sharing: TimetableSharing,
    isSaving: Boolean,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        FilledTonalButton(onClick = { expanded = true }, enabled = !isSaving, shapes = ButtonDefaults.shapes()) {
            Text(sharedName(sharing), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (isSaving) {
                LoadingIndicator(Modifier.padding(start = 4.dp).size(24.dp))
            } else {
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = stringResource(R.string.timetable_sharing_choose))
            }
        }
        ExpressiveMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val select: (Int?) -> Unit = {
                expanded = false
                onSelect(it)
            }
            val groupCount = if (sharing.timetables.isEmpty()) 1 else 2
            MenuGroup(index = 0, count = groupCount) {
                SharingChoice(stringResource(R.string.my_table), sharing.sharedTimetableID == null, 0, 1) { select(null) }
            }
            if (sharing.timetables.isNotEmpty()) {
                MenuGroup(index = 1, count = groupCount, maxHeight = 360.dp) {
                    sharing.timetables.forEachIndexed { index, timetable ->
                        SharingChoice(
                            title = timetable.title.ifBlank { stringResource(R.string.untitled) },
                            selected = timetable.id == sharing.sharedTimetableID,
                            index = index,
                            count = sharing.timetables.size,
                        ) { select(timetable.id) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SharingChoice(title: String, selected: Boolean, index: Int, count: Int, onClick: () -> Unit) {
    SelectableDropdownMenuItem(
        selected = selected,
        onClick = onClick,
        text = { Text(title) },
        shapes = MenuDefaults.itemShape(index, count),
        colors = selectableMenuItemColors(),
        selectedLeadingIcon = {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize))
        },
    )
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BackButton(navController: NavController) {
    IconButton(onClick = { navController.popBackStack() }, shapes = IconButtonDefaults.shapes()) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
    }
}
