package org.sparcs.soap.app.features.feed.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavController
import org.sparcs.soap.app.features.feed.FeedViewModelProtocol
import org.sparcs.soap.app.features.navigationBar.Channel
import org.sparcs.soap.app.theme.ui.Theme
import org.sparcs.soap.buddyPreviewSupport.feed.PreviewFeedViewModel


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedViewNavigationBar(
    viewModel: FeedViewModelProtocol,
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    CenterAlignedTopAppBar(
        // The logo stands in for the title, which still names the screen for TalkBack.
        title = {
            val title = stringResource(Channel.Start.title)
            Image(
                painter = painterResource(R.drawable.ic_buddy_icon),
                contentDescription = null,
                modifier = Modifier
                    .size(32.dp)
                    .semantics {
                        contentDescription = title
                        heading()
                    }
            )
        },
        navigationIcon = {
            val unreadCount by viewModel.unreadNotificationCount.collectAsState()
            FeedViewDropDownMenu(
                unreadNotificationCount = unreadCount,
                onClickNotifications = {
                    viewModel.openNotificationsTapped()
                    navController.navigate(Channel.Notifications.name)
                },
                onClickSettings = {
                    viewModel.openSettingsTapped()
                    navController.navigate(Channel.Settings.name)
                }
            )
        },
        scrollBehavior = scrollBehavior
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Preview
private fun Preview() {
    Theme {
        FeedViewNavigationBar(
            navController = NavController(LocalContext.current),
            viewModel = PreviewFeedViewModel()
        )
    }
}