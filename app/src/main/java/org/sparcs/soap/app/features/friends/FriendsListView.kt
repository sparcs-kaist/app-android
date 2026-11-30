package org.sparcs.soap.app.features.friends

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.Search
import org.sparcs.soap.app.shared.views.contentViews.MaterialSearchField
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.draw.clip
import androidx.compose.material3.ListItemShapes
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import org.sparcs.soap.app.features.settings.components.SettingsSectionHeader
import org.sparcs.soap.app.features.settings.components.SettingsSegmentRow
import org.sparcs.soap.app.features.settings.components.settingsSegmentedColors
import org.sparcs.soap.app.shared.extensions.PullToRefreshHapticHandler
import org.sparcs.soap.app.shared.views.contentViews.ExpressiveMenu
import org.sparcs.soap.app.shared.views.contentViews.SkeletonBlock
import org.sparcs.soap.app.shared.views.contentViews.SkeletonLine
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import org.sparcs.soap.app.shared.views.contentViews.MenuGroup
import org.sparcs.soap.app.shared.views.contentViews.menuItemShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.features.friends.components.InitialsAvatar
import org.sparcs.soap.app.features.friends.components.exceptBottom
import org.sparcs.soap.app.features.navigationBar.Channel
import org.sparcs.soap.app.shared.extensions.analyticsScreen
import org.sparcs.soap.app.shared.mocks.otl.mockList
import org.sparcs.soap.app.shared.views.contentViews.GlobalAlertDialog
import org.sparcs.soap.app.theme.ui.Theme
import org.sparcs.soap.app.theme.ui.isDark
import org.sparcs.soap.buddyPreviewSupport.friends.PreviewFriendsListViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FriendsListView(
    viewModel: FriendsListViewModelProtocol = hiltViewModel<FriendsListViewModel>(),
    navController: NavController,
) {
    val state by viewModel.state.collectAsState()
    val alertState by viewModel.alertState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    var friendToDelete by remember { mutableStateOf<Friend?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val pullState = rememberPullToRefreshState()
    PullToRefreshHapticHandler(pullState, isRefreshing)
    val openSharing = { navController.navigate(Channel.TimetableSharing.name) }

    LaunchedEffect(Unit) {
        viewModel.load()
        viewModel.loadMyCode()
    }

    Scaffold(
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(stringResource(R.string.friends_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navController.navigate(Channel.AddFriends.name) },
                icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                text = { Text(stringResource(R.string.friends_add_friend)) }
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .analyticsScreen("Friends")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.exceptBottom())
        ) {
            when (val current = state) {
                FriendsListViewModel.ViewState.Empty -> FriendsMessage(
                    icon = Icons.Rounded.Group,
                    title = stringResource(R.string.friends_empty_title),
                    message = stringResource(R.string.friends_empty_message),
                    // Sharing can be set before there's anyone to see it, as on iOS.
                    action = {
                        OutlinedButton(onClick = openSharing, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.timetable_sharing_choose))
                        }
                    }
                )

                is FriendsListViewModel.ViewState.Error -> FriendsMessage(
                    icon = Icons.Rounded.Warning,
                    title = stringResource(R.string.friends_load_error_title),
                    message = current.error.localizedMessage
                        ?: stringResource(R.string.error_unknown_try_again),
                    action = {
                        Button(onClick = viewModel::load, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.friends_try_again))
                        }
                    }
                )

                // Loading is the loaded list with placeholder rows, as on iOS: the search field
                // and sharing row are there from the start, so nothing moves when friends arrive.
                FriendsListViewModel.ViewState.Loading,
                is FriendsListViewModel.ViewState.Loaded -> PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = viewModel::refresh,
                    enabled = current is FriendsListViewModel.ViewState.Loaded,
                    state = pullState,
                    indicator = {
                        PullToRefreshDefaults.LoadingIndicator(
                            state = pullState,
                            isRefreshing = isRefreshing,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    val friends = (current as? FriendsListViewModel.ViewState.Loaded)?.friends
                    val matches = friends?.matching(query).orEmpty()
                    // Favourites first, as their own group, as on iOS.
                    val (favorites, others) = matches.partition { it.isFavorite }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        // Room for the FAB so the last row can scroll clear of it.
                        contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 88.dp)
                    ) {
                        item(key = "search") {
                            MaterialSearchField(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = stringResource(R.string.friends_search_placeholder),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        // Not while searching, when the rows below are what matters.
                        if (query.isEmpty() || friends == null) {
                            item(key = "sharing") {
                                SharingRow(onClick = openSharing, modifier = Modifier.animateItem())
                            }
                        }
                        if (friends == null) {
                            friendsSkeleton(rows = 4)
                            return@LazyColumn
                        }
                        if (matches.isEmpty()) {
                            item(key = "no-results") {
                                NoSearchResults(query.trim(), Modifier.animateItem())
                            }
                        }
                        friendGroup(
                            key = "favorites",
                            title = R.string.friends_section_favorites,
                            friends = favorites,
                            navController = navController,
                            viewModel = viewModel,
                            onDelete = { friendToDelete = it },
                        )
                        friendGroup(
                            key = "others",
                            title = R.string.friends_title,
                            friends = others,
                            navController = navController,
                            viewModel = viewModel,
                            onDelete = { friendToDelete = it },
                        )
                    }
                }
            }
        }
    }

    friendToDelete?.let { friend ->
        AlertDialog(
            onDismissRequest = { friendToDelete = null },
            title = { Text(stringResource(R.string.friends_delete_title)) },
            text = { Text(stringResource(R.string.friends_delete_message, friend.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        friendToDelete = null
                        viewModel.delete(friend)
                    },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { friendToDelete = null }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    GlobalAlertDialog(
        isPresented = alertState != null,
        state = alertState,
        onDismiss = viewModel::dismissAlert
    )
}

/** What friends see of the user's timetables, above the friends themselves, as on iOS. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SharingRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shapes = ListItemDefaults.segmentedShapes(0, 1)
    SettingsSegmentRow(index = 0, count = 1, modifier = modifier.padding(bottom = 8.dp)) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            colors = settingsSegmentedColors(),
            leadingContent = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            },
            supportingContent = { Text(stringResource(R.string.friends_sharing_row_message)) },
            trailingContent = {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            },
        ) {
            Text(stringResource(R.string.timetable_sharing_choose))
        }
    }
}

/** A titled group of friends as one segmented card; nothing at all when [friends] is empty. */
private fun LazyListScope.friendGroup(
    key: String,
    @StringRes title: Int,
    friends: List<Friend>,
    navController: NavController,
    viewModel: FriendsListViewModelProtocol,
    onDelete: (Friend) -> Unit,
) {
    if (friends.isEmpty()) return
    item(key = "$key-header") {
        SettingsSectionHeader(text = stringResource(title), modifier = Modifier.animateItem())
    }
    itemsIndexed(friends, key = { _, friend -> friend.id }) { index, friend ->
        SettingsSegmentRow(index = index, count = friends.size, modifier = Modifier.animateItem()) {
            FriendRow(
                friend = friend,
                shapes = ListItemDefaults.segmentedShapes(index, friends.size),
                onClick = { navController.navigateToFriendTimetable(friend) },
                onToggleFavorite = { viewModel.toggleFavorite(friend) },
                onDelete = { onDelete(friend) },
            )
        }
    }
}

/**
 * Stands in for the friends while they load: a section header and [rows] friend rows the size of
 * the real ones, with no in-class dot or star. They don't respond to taps and aren't read out.
 */
private fun LazyListScope.friendsSkeleton(rows: Int) {
    item(key = "skeleton-header") {
        Box(
            // Lined up with SettingsSectionHeader, which sits 32dp in, over the cards.
            modifier = Modifier
                .padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 8.dp)
                .clearAndSetSemantics {}
        ) {
            SkeletonLine(MaterialTheme.typography.titleSmall, Modifier.width(64.dp))
        }
    }
    items(rows, key = { "skeleton-row-$it" }) { index ->
        SettingsSegmentRow(index = index, count = rows, modifier = Modifier.clearAndSetSemantics {}) {
            FriendSkeletonRow(
                nameWidth = skeletonNameWidths[index % skeletonNameWidths.size],
                shapes = ListItemDefaults.segmentedShapes(index, rows),
            )
        }
    }
}

// Varied so the placeholders don't read as one repeated row; fixed so they don't change between
// recompositions.
private val skeletonNameWidths = listOf(96.dp, 72.dp, 120.dp, 84.dp)

/** A [FriendRow] without a friend: a grey avatar and two grey bars, in the same list item. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FriendSkeletonRow(nameWidth: Dp, shapes: ListItemShapes) {
    SegmentedListItem(
        shapes = shapes,
        colors = settingsSegmentedColors(),
        leadingContent = { SkeletonBlock(Modifier.size(40.dp), CircleShape) },
        supportingContent = {
            SkeletonLine(MaterialTheme.typography.bodyMedium, Modifier.width(64.dp))
        },
        // The real row's overflow button, invisible, so the rows are as tall.
        trailingContent = { Spacer(Modifier.size(48.dp)) },
    ) {
        SkeletonLine(MaterialTheme.typography.bodyLarge, Modifier.width(nameWidth))
    }
}

/**
 * Swipe right to (un)favourite, swipe left to delete; the same actions live in
 * the overflow menu and on long press for anyone who doesn't discover swipes.
 * [shapes] are the row's corners in its segmented group, kept while it's swiped.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FriendRow(
    friend: Friend,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    var isMenuExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onToggleFavorite()
                SwipeToDismissBoxValue.EndToStart -> onDelete()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // Neither action removes the row by itself; it springs back and the
            // list updates once the server confirms.
            false
        }
    )
    // Swipes can still leave it resting past the threshold; reset it.
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            scope.launch { dismissState.reset() }
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier.clip(shapes.shape),
        backgroundContent = {
            SwipeBackground(direction = dismissState.dismissDirection, isFavorite = friend.isFavorite)
        }
    ) {
        SegmentedListItem(
            onClick = onClick,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                isMenuExpanded = true
            },
            shapes = shapes,
            colors = settingsSegmentedColors(),
            leadingContent = { FriendAvatar(friend) },
            // Like iOS: green "In class now", grey "Not in class", nothing when
            // the server can't tell (null, e.g. between semesters). The row's
            // merged semantics read this text out with the name.
            supportingContent = when (friend.hasScheduleNow) {
                true -> {
                    { Text(stringResource(R.string.friends_in_class_now), color = inClassColor()) }
                }
                false -> {
                    {
                        Text(
                            stringResource(R.string.friends_not_in_class),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                null -> null
            },
            trailingContent = {
                Box {
                    IconButton(onClick = { isMenuExpanded = true }, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.friends_more_options)
                        )
                    }
                    FriendMenu(
                        expanded = isMenuExpanded,
                        isFavorite = friend.isFavorite,
                        onDismiss = { isMenuExpanded = false },
                        onToggleFavorite = onToggleFavorite,
                        onDelete = onDelete
                    )
                }
            },
        ) {
            Text(friend.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Favouriting in one group, deleting apart in its own, as the app's other menus split destructive actions. */
@Composable
private fun FriendMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    ExpressiveMenu(expanded = expanded, onDismissRequest = onDismiss) {
        MenuGroup(index = 0, count = 2) {
            DropdownMenuItem(
                text = {
                    Text(stringResource(if (isFavorite) R.string.friends_unfavorite else R.string.friends_favorite))
                },
                leadingIcon = {
                    Icon(if (isFavorite) Icons.Rounded.StarOutline else Icons.Rounded.Star, contentDescription = null)
                },
                onClick = {
                    onDismiss()
                    onToggleFavorite()
                },
                shape = menuItemShape(0, 1),
            )
        }
        MenuGroup(index = 1, count = 2) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    onDismiss()
                    onDelete()
                },
                shape = menuItemShape(0, 1),
            )
        }
    }
}

@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue, isFavorite: Boolean) {
    val (color, icon, alignment) = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            if (isFavorite) Icons.Rounded.StarOutline else Icons.Rounded.Star,
            Alignment.CenterStart
        )

        SwipeToDismissBoxValue.EndToStart -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            Icons.Rounded.Delete,
            Alignment.CenterEnd
        )

        SwipeToDismissBoxValue.Settled -> Triple(Color.Transparent, null, Alignment.Center)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(color)
            .padding(horizontal = 24.dp),
        contentAlignment = alignment
    ) {
        icon?.let {
            Icon(
                it,
                contentDescription = null,
                tint = if (direction == SwipeToDismissBoxValue.EndToStart) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                }
            )
        }
    }
}

/** Said in place of the groups when no friend's name matches the search. */
@Composable
private fun NoSearchResults(query: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            stringResource(R.string.friends_search_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.friends_search_empty_message, query),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Letter avatar with a green presence dot while the friend is in class. */
@Composable
private fun FriendAvatar(friend: Friend) {
    Box {
        InitialsAvatar(name = friend.name)
        if (friend.hasScheduleNow == true) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                    .padding(2.dp)
                    .background(inClassColor(), CircleShape)
            )
        }
    }
}

@Composable
internal fun FriendsMessage(
    icon: ImageVector,
    title: String,
    message: String,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        action?.invoke()
    }
}

internal val FavoriteColor = Color(0xFFF9AB00)

@Composable
internal fun inClassColor(): Color =
    if (MaterialTheme.colorScheme.isDark()) Color(0xFF81C995) else Color(0xFF1E8E3E)

// MARK: - Previews

@Preview(showBackground = true)
@Composable
private fun FriendsListLoadedPreview() {
    Theme {
        FriendsListView(
            viewModel = PreviewFriendsListViewModel(
                FriendsListViewModel.ViewState.Loaded(Friend.mockList())
            ),
            navController = rememberNavController()
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FriendsListLoadingPreview() {
    Theme {
        FriendsListView(
            viewModel = PreviewFriendsListViewModel(FriendsListViewModel.ViewState.Loading),
            navController = rememberNavController()
        )
    }
}

@Preview(showBackground = true, locale = "ko")
@Composable
private fun FriendsListEmptyPreview() {
    Theme {
        FriendsListView(
            viewModel = PreviewFriendsListViewModel(FriendsListViewModel.ViewState.Empty),
            navController = rememberNavController()
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FriendsListErrorPreview() {
    Theme {
        FriendsListView(
            viewModel = PreviewFriendsListViewModel(
                FriendsListViewModel.ViewState.Error(Exception("The server couldn’t be reached."))
            ),
            navController = rememberNavController()
        )
    }
}
