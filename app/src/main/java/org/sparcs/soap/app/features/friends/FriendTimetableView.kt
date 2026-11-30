package org.sparcs.soap.app.features.friends

import androidx.compose.animation.Crossfade
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.LocalContentColor
import org.sparcs.soap.app.shared.views.contentViews.GlobalAlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.LaunchedEffect
import org.sparcs.soap.app.shared.extensions.PullToRefreshHapticHandler
import org.sparcs.soap.app.shared.views.contentViews.MenuSelector
import org.sparcs.soap.app.shared.views.contentViews.MenuGroup
import org.sparcs.soap.app.shared.views.contentViews.selectableMenuItemColors
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.clearAndSetSemantics
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.shared.views.contentViews.SegmentedSection
import org.sparcs.soap.app.shared.views.contentViews.SkeletonBlock
import org.sparcs.soap.app.shared.views.contentViews.SkeletonLine
import java.util.Calendar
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
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FriendTimetableView(
    viewModel: FriendTimetableViewModelProtocol,
    navController: NavController,
    /** The friend changed in a way other screens show, such as a favourite. */
    onFriendChanged: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val terms by viewModel.terms.collectAsState()
    val selectedTerm by viewModel.selectedTerm.collectAsState()
    val isLoadingTimetable by viewModel.isLoadingTimetable.collectAsState()
    val sharedLectureIDs by viewModel.sharedLectureIDs.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    val alertState by viewModel.alertState.collectAsState()
    val pullState = rememberPullToRefreshState()
    // A pull's reload, as opposed to a semester switch, which the semester menu shows.
    var isPullRefreshing by remember { mutableStateOf(false) }
    // Done once the table has reloaded, or once the reload has failed before reaching it.
    LaunchedEffect(isLoadingTimetable, state) { if (!isLoadingTimetable) isPullRefreshing = false }
    PullToRefreshHapticHandler(pullState, isPullRefreshing)

    val isLoading = state is FriendTimetableViewModel.ViewState.Loading

    Scaffold(
        topBar = {
            val title = @Composable {
                Text(viewModel.friendName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val navigationIcon = @Composable {
                IconButton(onClick = { navController.popBackStack() }, shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            }
            val actions: @Composable RowScope.() -> Unit = {
                FavoriteButton(isFavorite = isFavorite, onClick = { viewModel.toggleFavorite(onFriendChanged) })
                // There from the start, so the title and star don't move when the semesters
                // arrive; gone only when there turn out to be none.
                if (isLoading || terms.isNotEmpty()) {
                    SemesterMenu(
                        terms = terms,
                        selected = selectedTerm,
                        isLoading = isLoading || isLoadingTimetable,
                        onSelect = viewModel::select,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            when (val inClass = viewModel.isInClass) {
                null -> TopAppBar(title = title, navigationIcon = navigationIcon, actions = actions)
                // As the friends list shows it, as of when the screen was opened.
                else -> TopAppBar(
                    title = title,
                    subtitle = { InClassStatus(inClass) },
                    navigationIcon = navigationIcon,
                    actions = actions,
                )
            }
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
                FriendTimetableViewModel.ViewState.Loading -> FriendTimetableSkeleton(
                    bottomInset = innerPadding.calculateBottomPadding()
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
                        Button(onClick = viewModel::load, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.friends_try_again))
                        }
                    }
                )

                is FriendTimetableViewModel.ViewState.Loaded -> PullToRefreshBox(
                    isRefreshing = isPullRefreshing,
                    onRefresh = {
                        isPullRefreshing = true
                        viewModel.load()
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

    GlobalAlertDialog(isPresented = alertState != null, state = alertState, onDismiss = viewModel::dismissAlert)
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

/**
 * The loaded layout without a timetable: a grey bar for the header, an empty grid and grey lecture
 * rows. The grid stays empty rather than showing sample lectures, which would read as real classes.
 * Hidden from TalkBack, which hears the loading from the semester selector.
 */
@Composable
private fun FriendTimetableSkeleton(bottomInset: Dp) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState(), enabled = false)
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = bottomInset + 16.dp)
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The source label's row: an 18dp icon beside a line of body text.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonBlock(Modifier.size(18.dp))
            SkeletonLine(MaterialTheme.typography.bodyMedium, Modifier.width(96.dp))
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height((screenHeight * 0.66f).coerceAtLeast(500.dp)),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = LocalTimetableTheme.current.backgroundColor ?: MaterialTheme.colorScheme.background
            ),
        ) {
            Box(modifier = Modifier.padding(8.dp)) {
                TimetableGrid(timetable = null, isPlaceholder = true)
            }
        }

        LectureListSkeleton(rows = 3)
    }
}

/** [LectureList]'s card with [rows] grey rows the height of a lecture's. */
@Composable
private fun LectureListSkeleton(rows: Int) {
    SegmentedSection(title = "", count = rows, contentPadding = PaddingValues()) { index ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .padding(vertical = 8.dp)
        ) {
            SkeletonBlock(Modifier.size(12.dp), CircleShape)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                SkeletonLine(
                    MaterialTheme.typography.titleMedium,
                    Modifier.fillMaxWidth(lectureNameWidths[index % lectureNameWidths.size])
                )
                SkeletonLine(MaterialTheme.typography.bodySmall, Modifier.width(120.dp))
            }
        }
    }
}

private val lectureNameWidths = listOf(0.6f, 0.45f, 0.7f)

/** "In class now" in green or "Not in class" in grey, as under a name in the friends list. */
@Composable
private fun InClassStatus(inClass: Boolean) {
    if (inClass) {
        Text(stringResource(R.string.friends_in_class_now), color = inClassColor())
    } else {
        Text(stringResource(R.string.friends_not_in_class), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Says whether this is a timetable the friend chose to share or their enrolled lectures. */
@Composable
private fun SourceLabel(source: FriendTimetable.Source) {
    val (icon, text) = when (source) {
        is FriendTimetable.Source.Shared ->
            Icons.Rounded.Group to source.name.ifBlank { stringResource(R.string.friend_timetable_shared) }
        FriendTimetable.Source.Enrolment ->
            Icons.Rounded.School to stringResource(R.string.my_table)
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

/** A star that fills in yellow while the friend is a favourite. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FavoriteButton(isFavorite: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Crossfade(targetState = isFavorite, label = "Favorite") { favorite ->
            Icon(
                if (favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = stringResource(if (favorite) R.string.friends_unfavorite else R.string.friends_favorite),
                tint = if (favorite) FavoriteColor else LocalContentColor.current,
            )
        }
    }
}

/** The friend's semesters, read as "Semester, 2026 Fall"; a spinner stands in for the chevron while one loads. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SemesterMenu(
    terms: List<FriendTimetableTerm>,
    selected: FriendTimetableTerm?,
    isLoading: Boolean,
    onSelect: (FriendTimetableTerm) -> Unit,
    modifier: Modifier = Modifier,
) {
    val placeholder = stringResource(R.string.semester)
    // Room for the widest semester of the year, so the selector keeps its width as the name loads
    // or changes, and the title and star beside it stay put.
    val year = selected?.year ?: Calendar.getInstance().get(Calendar.YEAR)
    val reserved = SemesterType.entries.map { termLabel(FriendTimetableTerm(year, it)) } + placeholder
    MenuSelector(
        value = selected?.let { termLabel(it) } ?: placeholder,
        label = placeholder,
        // Until the semesters arrive, greyed and with a spinner for the chevron.
        enabled = terms.isNotEmpty(),
        isLoading = isLoading,
        reservedValues = reserved,
        modifier = modifier,
    ) { dismiss ->
        MenuGroup(index = 0, count = 1, maxHeight = 400.dp) {
            terms.forEachIndexed { index, term ->
                SelectableDropdownMenuItem(
                    selected = term == selected,
                    onClick = {
                        dismiss()
                        onSelect(term)
                    },
                    text = { Text(termLabel(term)) },
                    shapes = MenuDefaults.itemShape(index, terms.size),
                    colors = selectableMenuItemColors(),
                    selectedLeadingIcon = {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize))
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
private fun FriendTimetableLoadingPreview() {
    Theme {
        FriendTimetableView(
            PreviewFriendTimetableViewModel(
                FriendTimetableViewModel.ViewState.Loading,
                terms = emptyList(),
                selectedTerm = FriendTimetableTerm(2026, SemesterType.AUTUMN),
                isInClass = false,
            ),
            rememberNavController(),
        )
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
