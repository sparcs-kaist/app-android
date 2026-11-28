package org.sparcs.soap.app.features.friends

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.google.gson.Gson
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.Lecture
import org.sparcs.soap.app.domain.models.otl.TimetableActivity
import org.sparcs.soap.app.features.friends.components.exceptBottom
import org.sparcs.soap.app.features.navigationBar.Channel
import org.sparcs.soap.app.features.timetable.components.ActivityInfoDialog
import org.sparcs.soap.app.features.timetable.components.LectureList
import org.sparcs.soap.app.features.timetable.components.ReadOnlyActivityList
import org.sparcs.soap.app.features.timetable.components.TimetableGrid
import org.sparcs.soap.app.shared.extensions.analyticsScreen
import org.sparcs.soap.app.shared.extensions.escapeHash
import org.sparcs.soap.app.theme.ui.LocalTimetableTheme
import org.sparcs.soap.app.theme.ui.Theme
import org.sparcs.soap.buddyPreviewSupport.friends.PreviewFriendTimetableViewModel

/**
 * A friend's timetable for one semester at a time: the one they share, or their enrolled
 * lectures when they share none. Nothing here changes; tapping a lecture shows its details.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendTimetableView(
    viewModel: FriendTimetableViewModelProtocol,
    navController: NavController,
) {
    val state by viewModel.state.collectAsState()
    val terms by viewModel.terms.collectAsState()
    val selectedTerm by viewModel.selectedTerm.collectAsState()
    val isLoadingTimetable by viewModel.isLoadingTimetable.collectAsState()
    val sharedLectureIDs by viewModel.sharedLectureIDs.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.friendName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (terms.isNotEmpty()) {
                        SemesterMenu(
                            terms = terms,
                            selected = selectedTerm,
                            isLoading = isLoadingTimetable && state is FriendTimetableViewModel.ViewState.Loaded,
                            onSelect = viewModel::select,
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.analyticsScreen("FriendTimetable")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.exceptBottom())
        ) {
            when (val current = state) {
                FriendTimetableViewModel.ViewState.Loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )

                FriendTimetableViewModel.ViewState.Empty -> FriendsMessage(
                    icon = Icons.Rounded.EventBusy,
                    title = stringResource(R.string.friend_timetable_empty_title),
                    message = stringResource(R.string.friend_timetable_empty_message, viewModel.friendName),
                )

                is FriendTimetableViewModel.ViewState.Error -> FriendsMessage(
                    icon = Icons.Rounded.Warning,
                    title = stringResource(R.string.friend_timetable_error_title),
                    message = current.error.localizedMessage ?: stringResource(R.string.error_unknown_try_again),
                    action = {
                        Button(onClick = viewModel::load) { Text(stringResource(R.string.friends_try_again)) }
                    }
                )

                is FriendTimetableViewModel.ViewState.Loaded -> PullToRefreshBox(
                    // The semester menu shows a switch in progress; this shows only a pull.
                    isRefreshing = false,
                    onRefresh = viewModel::load,
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Crossfade from one semester's table to the next.
                    AnimatedContent(
                        targetState = current.timetable,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        contentKey = { it.term },
                        label = "FriendTimetable",
                    ) { timetable ->
                        FriendTimetableContent(
                            timetable = timetable,
                            sharedLectureIDs = sharedLectureIDs,
                            bottomInset = innerPadding.calculateBottomPadding(),
                            onLectureSelected = { lecture ->
                                viewModel.lectureOpened()
                                val json = Gson().toJson(lecture).escapeHash()
                                navController.navigate(Channel.LectureDetail.name + "?lecture_json=$json")
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendTimetableContent(
    timetable: FriendTimetable,
    sharedLectureIDs: Set<Int>,
    bottomInset: Dp,
    onLectureSelected: (Lecture) -> Unit,
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    var selectedActivity by remember { mutableStateOf<TimetableActivity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = bottomInset + 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SourceLabel(timetable.source)
            Spacer(Modifier.weight(1f))
            if (sharedLectureIDs.isNotEmpty()) SharedCount(sharedLectureIDs.size)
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
            Box(modifier = Modifier.padding(8.dp)) {
                TimetableGrid(
                    timetable = timetable.timetable,
                    onLectureSelected = onLectureSelected,
                    onActivitySelected = { activity, _ -> selectedActivity = activity },
                    sharedLectureIDs = sharedLectureIDs,
                )
            }
        }

        LectureList(
            lectures = timetable.timetable.lectures,
            onLectureSelected = onLectureSelected,
            sharedLectureIDs = sharedLectureIDs,
        )
        ReadOnlyActivityList(activities = timetable.timetable.activities)
    }

    ActivityInfoDialog(selectedActivity) { selectedActivity = null }
}

/** Says whether this is a timetable the friend chose to share or their enrolled lectures. */
@Composable
private fun SourceLabel(source: FriendTimetable.Source) {
    val (icon, text) = when (source) {
        is FriendTimetable.Source.Shared ->
            Icons.Rounded.Group to source.name.ifBlank { stringResource(R.string.friend_timetable_shared) }
        FriendTimetable.Source.Enrolment ->
            Icons.Rounded.School to stringResource(R.string.friend_timetable_enrolled)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** How many of the friend's lectures the user takes too. */
@Composable
private fun SharedCount(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            pluralStringResource(R.plurals.friend_timetable_shared_count, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SemesterMenu(
    terms: List<FriendTimetableTerm>,
    selected: FriendTimetableTerm?,
    isLoading: Boolean,
    onSelect: (FriendTimetableTerm) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text(selected?.let { termLabel(it) } ?: stringResource(R.string.semester))
            }
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = stringResource(R.string.friend_timetable_choose_semester))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            terms.forEach { term ->
                DropdownMenuItem(
                    text = { Text(termLabel(term)) },
                    // Every row keeps the check's room, so the semesters line up.
                    leadingIcon = {
                        if (term == selected) Icon(Icons.Rounded.Check, contentDescription = null)
                        else Spacer(Modifier.size(24.dp))
                    },
                    onClick = {
                        expanded = false
                        onSelect(term)
                    },
                )
            }
        }
    }
}

@Composable
private fun termLabel(term: FriendTimetableTerm): String = "${term.year} ${stringResource(term.semester.rawValue)}"

@Preview
@Composable
private fun FriendTimetablePreview() {
    Theme {
        FriendTimetableView(PreviewFriendTimetableViewModel(), rememberNavController())
    }
}

@Preview
@Composable
private fun FriendTimetableEmptyPreview() {
    Theme {
        FriendTimetableView(
            PreviewFriendTimetableViewModel(FriendTimetableViewModel.ViewState.Empty, terms = emptyList()),
            rememberNavController(),
        )
    }
}
