package org.sparcs.soap.app.features.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Feed
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.enums.DeepLink
import org.sparcs.soap.app.domain.enums.DeepLinkEventBus
import org.sparcs.soap.app.domain.models.notification.InboxNotification
import org.sparcs.soap.app.features.navigationBar.Channel
import org.sparcs.soap.app.features.navigationBar.components.BackButton
import org.sparcs.soap.app.shared.extensions.PullToRefreshHapticHandler
import org.sparcs.soap.app.shared.extensions.analyticsScreen
import org.sparcs.soap.app.shared.extensions.timeAgoDisplay
import org.sparcs.soap.app.shared.views.contentViews.ErrorView
import org.sparcs.soap.app.shared.views.contentViews.GlobalAlertDialog
import org.sparcs.soap.app.theme.ui.Theme
import org.sparcs.soap.buddyPreviewSupport.feed.PreviewNotificationsViewModel

/** Comments and replies on your Feed and Ara posts, newest first. Taxi's are left out, as its chats show them. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NotificationsView(
    navController: NavController,
    viewModel: NotificationsViewModelProtocol = hiltViewModel<NotificationsViewModel>(),
) {
    LaunchedEffect(viewModel) { viewModel.load() }

    val scope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    PullToRefreshHapticHandler(pullState, viewModel.isRefreshing)

    fun open(notification: InboxNotification) {
        when (val destination = viewModel.open(notification)) {
            is InboxNotification.Destination.FeedPost -> navController.navigate(
                buildString {
                    append(Channel.FeedPost.name + "?feedId=${destination.id}")
                    destination.commentId?.let { append("&commentId=$it") }
                }
            )
            // Ara posts open on the Boards tab.
            is InboxNotification.Destination.AraPost ->
                scope.launch { DeepLinkEventBus.post(DeepLink.AraPost(destination.id)) }
            null -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { BackButton(onClick = { navController.popBackStack() }) },
                title = { Text(stringResource(R.string.inbox_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    IconButton(
                        onClick = viewModel::markAllRead,
                        enabled = viewModel.hasUnread,
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(Icons.Outlined.DoneAll, contentDescription = stringResource(R.string.inbox_mark_all_read))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.analyticsScreen("Notifications")
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = viewModel.isRefreshing,
            onRefresh = viewModel::refresh,
            state = pullState,
            contentAlignment = Alignment.TopCenter,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullState,
                    isRefreshing = viewModel.isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            ) {
                when (val state = viewModel.state) {
                    NotificationsViewModel.ViewState.Loading -> item(key = "loading") {
                        FullHeight { LoadingIndicator() }
                    }

                    is NotificationsViewModel.ViewState.Error -> item(key = "error") {
                        FullHeight {
                            ErrorView(
                                error = state.error,
                                defaultMessageResId = R.string.inbox_error_load,
                                onRetry = viewModel::load
                            )
                        }
                    }

                    NotificationsViewModel.ViewState.Loaded -> if (viewModel.notifications.isEmpty()) {
                        item(key = "empty") { FullHeight { EmptyNotifications() } }
                    } else {
                        NotificationSection.group(viewModel.notifications).forEach { (section, notifications) ->
                            item(key = "section-${section.name}") { SectionHeader(stringResource(section.title)) }
                            items(notifications, key = { it.id }) { notification ->
                                LaunchedEffect(notification.id) { viewModel.loadMoreIfNeeded(notification) }
                                NotificationRow(
                                    notification = notification,
                                    onClick = { open(notification) },
                                    onMarkRead = { viewModel.markRead(notification) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                        if (viewModel.isLoadingMore) {
                            item(key = "loading-more") {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    LoadingIndicator()
                                }
                            }
                        } else if (viewModel.loadMoreFailed) {
                            // The last row stays on screen, so it won't ask for the page again by itself.
                            item(key = "load-more-failed") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                                ) {
                                    Text(
                                        stringResource(R.string.inbox_error_load_more),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    TextButton(onClick = viewModel::retryLoadMore, shapes = ButtonDefaults.shapes()) {
                                        Text(stringResource(R.string.retry))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    GlobalAlertDialog(
        isPresented = viewModel.isAlertPresented,
        onDismiss = { viewModel.isAlertPresented = false },
        state = viewModel.alertState
    )
}

@Composable
private fun LazyItemScope.FullHeight(content: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillParentMaxSize()) { content() }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp)
    )
}

@Composable
private fun EmptyNotifications() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(32.dp)
    ) {
        Icon(
            Icons.Outlined.NotificationsNone,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp)
        )
        Text(stringResource(R.string.inbox_empty), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.inbox_empty_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** A notification as a line in a list: the post it's on, the comment, and who did what underneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationRow(
    notification: InboxNotification,
    onClick: () -> Unit,
    onMarkRead: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnMarkRead by rememberUpdatedState(onMarkRead)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) currentOnMarkRead()
            // The row stays; only its unread mark goes.
            false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = !notification.isRead,
        enableDismissFromEndToStart = false,
        backgroundContent = { MarkReadSwipeBackground() },
        modifier = modifier
    ) {
        val unreadLabel = stringResource(R.string.inbox_unread)
        // Unread rows are tinted, along with their dot, so what's new stands out at a glance.
        val background = if (notification.isRead) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f).compositeOver(MaterialTheme.colorScheme.surface)
        Column(
            modifier = Modifier
                .background(background)
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) {
                    if (!notification.isRead) stateDescription = unreadLabel
                }
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
            ) {
                // Centred on the title's line.
                Box(Modifier.width(20.dp).padding(top = 7.dp), contentAlignment = Alignment.Center) {
                    if (!notification.isRead) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = notification.postTitle ?: notification.action(),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (notification.isRead) FontWeight.Normal else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = notification.createdAt.timeAgoDisplay(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    notification.body?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Footnote(notification)
                }
            }
            HorizontalDivider(Modifier.padding(start = 28.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** The service it's from, then what happened, unless the title already says. */
@Composable
private fun Footnote(notification: InboxNotification) {
    val source = stringResource(if (notification.kind.isAra) R.string.ara else R.string.feed)
    val action = notification.action()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            if (notification.kind.isAra) Icons.AutoMirrored.Outlined.FormatListBulleted else Icons.AutoMirrored.Outlined.Feed,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(source) }
                if (notification.postTitle != null) append(" · $action")
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Who did what, such as "Reply from Bob". */
@Composable
private fun InboxNotification.action(): String = when (val kind = kind) {
    is InboxNotification.Kind.FeedComment -> kind.name?.let { stringResource(R.string.inbox_comment_from, it) }
        ?: stringResource(R.string.inbox_anonymous_comment)
    is InboxNotification.Kind.AraComment -> kind.name?.let { stringResource(R.string.inbox_comment_from, it) }
        ?: stringResource(R.string.inbox_anonymous_comment)
    is InboxNotification.Kind.FeedReply -> kind.name?.let { stringResource(R.string.inbox_reply_from, it) }
        ?: stringResource(R.string.inbox_anonymous_reply)
    is InboxNotification.Kind.AraReply -> kind.name?.let { stringResource(R.string.inbox_reply_from, it) }
        ?: stringResource(R.string.inbox_anonymous_reply)
    InboxNotification.Kind.Other -> title ?: stringResource(R.string.inbox_notification)
}

@Composable
private fun MarkReadSwipeBackground() {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 24.dp)
    ) {
        Icon(
            Icons.Outlined.Drafts,
            contentDescription = stringResource(R.string.inbox_mark_read),
            tint = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Preview
@Composable
private fun Preview() {
    Theme {
        NotificationsView(navController = rememberNavController(), viewModel = PreviewNotificationsViewModel())
    }
}

@Preview
@Composable
private fun EmptyPreview() {
    Theme {
        NotificationsView(navController = rememberNavController(), viewModel = PreviewNotificationsViewModel(emptyList()))
    }
}
