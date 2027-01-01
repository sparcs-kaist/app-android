package org.sparcs.soap.app.features.navigationBar

import org.sparcs.soap.app.features.navigationBar.components.UnreadCountBadge
import androidx.compose.material3.BadgedBox
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Feed
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Feed
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import androidx.navigation.navigation
import androidx.window.core.layout.WindowWidthSizeClass
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.helpers.Constants
import org.sparcs.soap.app.features.boardList.BoardListView
import org.sparcs.soap.app.features.boardList.BoardListViewModel
import org.sparcs.soap.app.features.course.CourseView
import org.sparcs.soap.app.features.course.CourseViewModel
import org.sparcs.soap.app.features.courseCompose.CourseComposeView
import org.sparcs.soap.app.features.credit.CreditView
import org.sparcs.soap.app.features.settings.OpenSourceLicensesView
import org.sparcs.soap.app.features.feed.ActiveFeedPostViewModel
import org.sparcs.soap.app.features.feed.FeedPostRoute
import org.sparcs.soap.app.features.feed.FeedView
import org.sparcs.soap.app.features.feed.FeedViewModel
import org.sparcs.soap.app.features.feed.rememberFeedPostSelection
import org.sparcs.soap.app.features.feedPostCompose.FeedPostComposeView
import org.sparcs.soap.app.features.feedPostCompose.FeedPostComposeViewModel
import org.sparcs.soap.app.features.highlightPostList.HighlightPostListView
import org.sparcs.soap.app.features.highlightPostList.HighlightPostListViewModel
import org.sparcs.soap.app.features.lectureDetail.LectureDetailView
import org.sparcs.soap.app.features.lectureDetail.LectureDetailViewModel
import org.sparcs.soap.app.features.lectureSearch.LectureSearchPage
import org.sparcs.soap.app.features.lectureSearch.LectureSearchSession
import org.sparcs.soap.app.features.lectureSearch.LectureSearchViewModel
import org.sparcs.soap.app.features.lectureSearch.components.LectureTimeRangePage
import org.sparcs.soap.app.features.navigationBar.animation.navEnterTransition
import org.sparcs.soap.app.features.navigationBar.animation.navExitTransition
import org.sparcs.soap.app.features.navigationBar.animation.navPopEnterTransition
import org.sparcs.soap.app.features.navigationBar.animation.navPopExitTransition
import org.sparcs.soap.app.features.navigationBar.components.MainDeepLinkHandler
import org.sparcs.soap.app.features.post.PostView
import org.sparcs.soap.app.features.post.PostViewModel
import org.sparcs.soap.app.features.postCompose.PostComposeView
import org.sparcs.soap.app.features.postCompose.PostComposeViewModel
import org.sparcs.soap.app.features.postList.PostListView
import org.sparcs.soap.app.features.postList.PostListViewModel
import org.sparcs.soap.app.features.reviewCompose.ReviewComposeView
import org.sparcs.soap.app.features.reviewCompose.ReviewComposeViewModel
import org.sparcs.soap.app.features.search.SearchView
import org.sparcs.soap.app.features.search.SearchViewModel
import org.sparcs.soap.app.features.settings.SettingsView
import org.sparcs.soap.app.features.settings.SettingsViewModel
import org.sparcs.soap.app.features.settings.ara.AraMyPostView
import org.sparcs.soap.app.features.settings.ara.AraMyPostViewModel
import org.sparcs.soap.app.features.settings.ara.AraSettingsView
import org.sparcs.soap.app.features.settings.ara.AraSettingsViewModel
import org.sparcs.soap.app.features.settings.ara.BlockedUsersView
import org.sparcs.soap.app.features.settings.ara.BoardSectionsSettingsView
import org.sparcs.soap.app.features.settings.feed.FeedSettingsView
import org.sparcs.soap.app.features.settings.feed.FeedSettingsViewModel
import org.sparcs.soap.app.features.settings.notification.NotificationSettingsView
import org.sparcs.soap.app.features.settings.notification.NotificationSettingsViewModel
import org.sparcs.soap.app.features.settings.taxi.TaxiReportListView
import org.sparcs.soap.app.features.settings.taxi.TaxiReportListViewModel
import org.sparcs.soap.app.features.settings.taxi.TaxiSettingsView
import org.sparcs.soap.app.features.settings.taxi.TaxiSettingsViewModel
import org.sparcs.soap.app.features.settings.timetable.InterestedDepartmentsView
import org.sparcs.soap.app.features.settings.timetable.TimetableSettingsView
import org.sparcs.soap.app.features.settings.timetable.timetableThemeGraph
import org.sparcs.soap.app.features.signIn.SignInView
import org.sparcs.soap.app.features.signIn.SignInViewModel
import org.sparcs.soap.app.features.taxiChat.TaxiChatView
import org.sparcs.soap.app.features.taxiChat.TaxiChatViewModel
import org.sparcs.soap.app.features.taxiChatList.TaxiChatListView
import org.sparcs.soap.app.features.taxiChatList.TaxiChatListViewModel
import org.sparcs.soap.app.features.taxiList.TaxiListView
import org.sparcs.soap.app.features.taxiList.TaxiListViewModel
import org.sparcs.soap.app.features.taxiList.TaxiListViewModelProtocol
import org.sparcs.soap.app.features.taxiPreview.TaxiPreviewViewModel
import org.sparcs.soap.app.features.taxiReport.TaxiReportView
import org.sparcs.soap.app.features.taxiReport.TaxiReportViewModel
import org.sparcs.soap.app.features.taxiRoomCreation.TaxiRoomCreationView
import org.sparcs.soap.app.features.taxiRoomCreation.TaxiRoomCreationViewModel
import org.sparcs.soap.app.features.friends.FriendTimetableView
import org.sparcs.soap.app.features.friends.FRIENDS_CHANGED
import org.sparcs.soap.app.features.friends.FriendTimetableViewModel
import org.sparcs.soap.app.features.friends.sharing.TimetableSharingListView
import org.sparcs.soap.app.features.friends.sharing.TimetableSharingSemesterView
import org.sparcs.soap.app.features.friends.sharing.TimetableSharingViewModel
import org.sparcs.soap.app.features.friends.FriendsListView
import org.sparcs.soap.app.features.friends.FriendsListViewModel
import org.sparcs.soap.app.features.friends.addFriends.AddFriendsRoute
import org.sparcs.soap.app.features.timetable.TimetableAlerts
import org.sparcs.soap.app.features.timetable.TimetableView
import org.sparcs.soap.app.features.timetable.TimetableViewModel
import org.sparcs.soap.app.features.timetable.activity.ActivityCreationRoute
import org.sparcs.soap.app.features.timetable.creditCalculation.CreditCalculationView
import org.sparcs.soap.app.features.timetable.creditCalculation.CreditCalculationViewModel
import org.sparcs.soap.app.features.timetable.creditCalculation.CreditRequirementsView
import org.sparcs.soap.app.features.timetable.creditCalculation.GradeEntryRoute
import org.sparcs.soap.app.features.userPostList.UserPostListView
import org.sparcs.soap.app.features.userPostList.UserPostListViewModel
import org.sparcs.soap.app.theme.ui.Theme

enum class Channel(@param:StringRes val title: Int) {
    //Feed
    Start(title = R.string.start),
    FeedPost(title = R.string.feed_post_view),
    FeedPostCompose(title = R.string.feed_post_compose_view),

    //OTL
    TimeTable(title = R.string.timetable),
    LectureDetail(title = R.string.lecturedetail),
    ReviewCompose(title = R.string.reviewcompose),
    CourseView(title = R.string.course_view),
    CreditCalculation(title = R.string.credit_calculation),
    CreditRequirements(title = R.string.credit_requirements),
    GradeEntry(title = R.string.credit_enter_grade),
    ActivityCreation(title = R.string.activity_new),
    FriendsList(title = R.string.friends_title),
    AddFriends(title = R.string.add_friends_title),
    FriendTimetable(title = R.string.friends_title),
    TimetableSharing(title = R.string.timetable_sharing_title),
    TimetableSharingSemester(title = R.string.timetable_sharing_title),

    //Ara
    BoardList(title = R.string.general_board),
    Boards(title = R.string.boards),
    PostView(title = R.string.postview),
    PostCompose(title = R.string.postcompose),
    UserPostListView(title = R.string.user_post_list_view),
    HighlightPostList(title = R.string.boards),

    //Taxi
    Taxi(title = R.string.taxi),
    TaxiRoomCreation(title = R.string.taxi_room_creation),
    TaxiChatView(title = R.string.taxichatview),
    TaxiChatListView(title = R.string.taxichatlistview),
    TaxiReportView(title = R.string.taxi_report_view),

    //Search
    SearchView(title = R.string.search),

    //CourseCompose (Everytime Style Split View)
    CourseCompose(title = R.string.timetable),
    LectureSearch(title = R.string.timetable),
    LectureTimeRange(title = R.string.lecture_time_filter),

    //Setting
    SignOut(title = R.string.sign_out),
    Settings(title = R.string.settings),
    NotificationSettings(title = R.string.notifications_title),
    OpenSourceLicenses(title = R.string.open_source_licenses),
    CreditView(title = R.string.acknowledgements),
    FeedSettings(title = R.string.feed_settings),
    TimetableSettings(title = R.string.timetable),
    InterestedDepartments(title = R.string.interested_departments),
    TimetableThemeSettings(title = R.string.timetable_theme),
    AraSettings(title = R.string.ara_settings),
    AraMyPostSettings(title = R.string.ara_my_post_settings),
    BoardSectionsSettings(title = R.string.board_sections),
    BlockedUsersSettings(title = R.string.blocked_users),
    TaxiSettings(title = R.string.taxi_settings),
    TaxiReportSettings(title = R.string.taxi_report_settings)
}

@Composable
fun MainTabBar(
    navController: NavHostController = rememberNavController(),
    taxiUnreadCount: Int = 0,
) {
    val feedPostSelection = rememberFeedPostSelection()
    val navBackStackEntryState = navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntryState.value?.destination?.route

    // Filled icon for the selected destination, outlined otherwise.
    data class TabItem(
        val channel: Channel,
        val label: String,
        val selectedIcon: ImageVector,
        val unselectedIcon: ImageVector
    )

    val navigationItems = listOf(
        TabItem(
            Channel.Start,
            stringResource(Channel.Start.title),
            Icons.AutoMirrored.Filled.Feed,
            Icons.AutoMirrored.Outlined.Feed
        ),
        TabItem(
            Channel.Boards,
            stringResource(Channel.Boards.title),
            Icons.AutoMirrored.Filled.FormatListBulleted,
            Icons.AutoMirrored.Outlined.FormatListBulleted
        ),
        TabItem(
            Channel.TimeTable,
            stringResource(Channel.TimeTable.title),
            Icons.Filled.TableChart,
            Icons.Outlined.TableChart
        ),
        TabItem(
            Channel.Taxi,
            stringResource(Channel.Taxi.title),
            Icons.Filled.LocalTaxi,
            Icons.Outlined.LocalTaxi
        ),
        TabItem(
            Channel.SearchView,
            stringResource(R.string.search),
            Icons.Filled.Search,
            Icons.Outlined.Search
        )
    )

    fun isTabActive(route: String?, target: Channel): Boolean {
        if (route == null) return false
        val base = route.substringBefore('?')
        return base == target.name
    }

    val isMainTab = when {
        isTabActive(currentRoute, Channel.Start) -> true
        isTabActive(currentRoute, Channel.Boards) -> true
        isTabActive(currentRoute, Channel.TimeTable) -> true
        isTabActive(currentRoute, Channel.Taxi) -> true
        isTabActive(currentRoute, Channel.SearchView) -> true
        else -> false
    }

    val onTabClick: (Channel) -> Unit = { channel ->
        if (!isTabActive(currentRoute, channel)) {
            val targetRoute = when (channel) {
                Channel.Start -> "FeedGraph"
                Channel.Boards -> "AraGraph"
                Channel.TimeTable -> "OTLGraph"
                Channel.Taxi -> "TaxiGraph"
                Channel.SearchView -> Channel.SearchView.name
                else -> channel.name
            }
            navController.navigate(targetRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    //Expressive short bar and wide rail. Rail whenever the window is wider than a portrait
    //phone (see usesNavigationRail). Tabletop keeps the bar so the rail does not straddle the
    //hinge, at the medium size.
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val navigationLayoutType = when {
        !isMainTab -> NavigationSuiteType.None
        usesNavigationRail(adaptiveInfo) -> NavigationSuiteType.WideNavigationRailCollapsed
        adaptiveInfo.windowPosture.isTabletop -> NavigationSuiteType.ShortNavigationBarMedium
        else -> NavigationSuiteType.ShortNavigationBarCompact
    }

    // The navigationItems overload: the older navigationSuiteItems one predates the short bar and
    // wide rail, and does not consume their insets, so each tab's Scaffold would pad its content
    // by the system bar again and leave a blank strip above the bar.
    NavigationSuiteScaffold(
        navigationItems = {
            navigationItems.forEach { tab ->
                val selected = isTabActive(currentRoute, tab.channel)
                NavigationSuiteItem(
                    selected = selected,
                    onClick = { onTabClick(tab.channel) },
                    icon = {
                        val badgeCount = if (tab.channel == Channel.Taxi) taxiUnreadCount else 0
                        BadgedBox(badge = { if (badgeCount > 0) UnreadCountBadge(badgeCount) }) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = null
                            )
                        }
                    },
                    label = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationSuiteType = navigationLayoutType
                )
            }
        },
        navigationSuiteType = navigationLayoutType
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            val isTabRoot: (NavDestination) -> Boolean = { destination ->
                navigationItems.any { isTabActive(destination.route, it.channel) }
            }
            NavHost(
                navController = navController,
                startDestination = "FeedGraph",
                enterTransition = navEnterTransition(isTabRoot),
                exitTransition = navExitTransition(isTabRoot),
                popEnterTransition = navPopEnterTransition(isTabRoot),
                popExitTransition = navPopExitTransition(isTabRoot)
            ) {
                navigation(
                    startDestination = Channel.Start.name,
                    route = "FeedGraph"
                ) {
                    composable(
                        route = Channel.Start.name,
                    ) { backStackEntry ->
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry("FeedGraph")
                        }
                        val viewModel: FeedViewModel = hiltViewModel(parentEntry)
                        val activePost: ActiveFeedPostViewModel = hiltViewModel(parentEntry)
                        FeedView(
                            navController = navController,
                            viewModel = viewModel,
                            postViewModel = activePost[feedPostSelection.value.postID],
                            selection = feedPostSelection,
                        )
                    }

                    composable(
                        route = Channel.FeedPost.name + "?feedId={feedId}&commentId={commentId}",
                        arguments = listOf(
                            navArgument("feedId") { type = NavType.StringType },
                            navArgument("commentId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        ),
                        deepLinks = listOf(
                            navDeepLink {
                                uriPattern = Constants.FEED_SHARE_URL + "{feedId}"
                                action = Intent.ACTION_VIEW
                            }
                        ),
                    ) { backStackEntry ->
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry("FeedGraph")
                        }
                        val feedViewModel: FeedViewModel = hiltViewModel(parentEntry)
                        val activePost: ActiveFeedPostViewModel = hiltViewModel(parentEntry)
                        val postID = requireNotNull(backStackEntry.arguments?.getString("feedId"))
                        val postViewModel = remember(activePost, postID) { requireNotNull(activePost[postID]) }
                        FeedPostRoute(
                            postID = postID,
                            commentID = backStackEntry.arguments?.getString("commentId"),
                            navController = navController,
                            viewModel = postViewModel,
                            feedViewModel = feedViewModel,
                            selection = feedPostSelection,
                        )
                    }

                    composable(
                        route = Channel.FeedPostCompose.name + "?initial_text={initial_text}&initial_image_uri={initial_image_uri}",
                        arguments = listOf(
                            navArgument("initial_text") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("initial_image_uri") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: FeedPostComposeViewModel = hiltViewModel(backStackEntry)
                        FeedPostComposeView(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }

                /*___________OTL___________*/
                navigation(
                    startDestination = Channel.TimeTable.name,
                    route = "OTLGraph"
                ) {
                    composable(
                        route = Channel.TimeTable.name,
                        deepLinks = listOf(navDeepLink {
                            uriPattern = Constants.OTL_SHARE_URL
                            action = Intent.ACTION_VIEW
                        }),
                    ) { backStackEntry ->
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry("OTLGraph")
                        }
                        val viewModel: TimetableViewModel = hiltViewModel(parentEntry)
                        val creditViewModel: CreditCalculationViewModel = hiltViewModel(parentEntry)
                        TimetableView(
                            viewModel = viewModel,
                            navController = navController,
                            creditViewModel = creditViewModel,
                        )
                    }

                    composable(
                        route = Channel.CreditCalculation.name,
                    ) { entry ->
                        val parentEntry =
                            remember(entry) { navController.getBackStackEntry("OTLGraph") }
                        val creditViewModel: CreditCalculationViewModel = hiltViewModel(parentEntry)
                        CreditCalculationView(
                            navController = navController,
                            viewModel = creditViewModel
                        )
                    }

                    composable(
                        route = Channel.GradeEntry.name + "/{semesterId}",
                        arguments = listOf(navArgument("semesterId") { type = NavType.StringType }),
                    ) { entry ->
                        val parentEntry =
                            remember(entry) { navController.getBackStackEntry("OTLGraph") }
                        val creditViewModel: CreditCalculationViewModel = hiltViewModel(parentEntry)
                        GradeEntryRoute(
                            semesterId = requireNotNull(entry.arguments?.getString("semesterId")),
                            viewModel = creditViewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.CreditRequirements.name,
                    ) { entry ->
                        val parentEntry =
                            remember(entry) { navController.getBackStackEntry("OTLGraph") }
                        val creditViewModel: CreditCalculationViewModel = hiltViewModel(parentEntry)
                        CreditRequirementsView(
                            viewModel = creditViewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.ActivityCreation.name + "/{timetableId}?activityId={activityId}",
                        arguments = listOf(
                            navArgument("timetableId") { type = NavType.IntType },
                            navArgument("activityId") { type = NavType.IntType; defaultValue = -1 }
                        ),
                    ) { entry ->
                        val parentEntry =
                            remember(entry) { navController.getBackStackEntry("OTLGraph") }
                        val model: TimetableViewModel = hiltViewModel(parentEntry)
                        ActivityCreationRoute(
                            model, entry.arguments!!.getInt("timetableId"),
                            entry.arguments?.getInt("activityId")?.takeIf { it >= 0 },
                            navController = navController
                        )
                    }

                    navigation(startDestination = Channel.CourseCompose.name, route = "LectureSearchGraph") {
                        listOf(Channel.CourseCompose, Channel.LectureSearch).forEach { channel ->
                            composable(
                                route = channel.name,
                            ) { entry ->
                                val tableEntry = remember(entry) { navController.getBackStackEntry("OTLGraph") }
                                val searchEntry = remember(entry) { navController.getBackStackEntry("LectureSearchGraph") }
                                val table: TimetableViewModel = hiltViewModel(tableEntry)
                                val search: LectureSearchViewModel = hiltViewModel(searchEntry)
                                if (channel == Channel.CourseCompose) {
                                    CourseComposeView(navController, table, search)
                                } else {
                                    val session: LectureSearchSession = hiltViewModel(searchEntry)
                                    LectureSearchPage(navController, table, search, session = session)
                                }
                            }
                        }
                        composable(Channel.LectureTimeRange.name) { entry ->
                            val tableEntry = remember(entry) { navController.getBackStackEntry("OTLGraph") }
                            val searchEntry = remember(entry) { navController.getBackStackEntry("LectureSearchGraph") }
                            val table: TimetableViewModel = hiltViewModel(tableEntry)
                            val search: LectureSearchViewModel = hiltViewModel(searchEntry)
                            LectureTimeRangePage(search, table, navController)
                        }
                    }

                    composable(
                        route = Channel.LectureDetail.name + "?lecture_json={lecture_json}",
                        arguments = listOf(
                            navArgument("lecture_json") {
                                type = NavType.StringType
                                nullable = false
                            },
                        ),
                    ) { backStackEntry ->
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry("OTLGraph")
                        }

                        val timetableViewModel: TimetableViewModel = hiltViewModel(parentEntry)
                        val lectureDetailViewModel: LectureDetailViewModel =
                            hiltViewModel(backStackEntry)

                        LectureDetailView(
                            viewModel = lectureDetailViewModel,
                            timetableViewModel = timetableViewModel,
                            navController = navController,
                        )
                    }

                    composable(
                        route = Channel.CourseView.name + "?courseId={courseId}",
                        arguments = listOf(
                            navArgument("courseId") {
                                type = NavType.StringType
                                nullable = false
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: CourseViewModel = hiltViewModel(backStackEntry)
                        CourseView(viewModel = viewModel, navController = navController)
                    }

                    composable(
                        route = Channel.ReviewCompose.name + "?lecture_json={lecture_json}&written_review_json={written_review_json}",
                        arguments = listOf(
                            navArgument("lecture_json") {
                                type = NavType.StringType
                                nullable = false
                            },
                            navArgument("written_review_json") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: ReviewComposeViewModel = hiltViewModel(backStackEntry)
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry(Channel.LectureDetail.name + "?lecture_json={lecture_json}")
                        }
                        val lectureDetailViewModel: LectureDetailViewModel =
                            hiltViewModel(parentEntry)

                        ReviewComposeView(
                            viewModel = viewModel,
                            lectureDetailViewModel = lectureDetailViewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.FriendsList.name
                    ) { backStackEntry ->
                        val viewModel: FriendsListViewModel = hiltViewModel(backStackEntry)
                        val friendsChanged by backStackEntry.savedStateHandle
                            .getStateFlow(FRIENDS_CHANGED, false).collectAsState()
                        LaunchedEffect(friendsChanged) {
                            if (friendsChanged) {
                                backStackEntry.savedStateHandle[FRIENDS_CHANGED] = false
                                viewModel.refresh()
                            }
                        }
                        FriendsListView(viewModel = viewModel, navController = navController)
                    }

                    composable(
                        route = Channel.AddFriends.name
                    ) { backStackEntry ->
                        // Shares the list's view model so an added friend shows up there.
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry(Channel.FriendsList.name)
                        }
                        val friendsViewModel: FriendsListViewModel = hiltViewModel(parentEntry)
                        AddFriendsRoute(
                            friendsViewModel = friendsViewModel,
                            onClose = {
                                // An add can finish after the user already backed out.
                                if (navController.currentBackStackEntry == backStackEntry) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    composable(
                        route = Channel.FriendTimetable.name + "/{friendId}?name={name}&favorite={favorite}&inClass={inClass}&year={year}&semester={semester}",
                        arguments = listOf(
                            navArgument("friendId") { type = NavType.IntType },
                            navArgument("name") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("favorite") {
                                type = NavType.BoolType
                                defaultValue = false
                            },
                            // Whether the friend was in class when opened: 1, 0, or -1 when unknown.
                            navArgument("inClass") {
                                type = NavType.IntType
                                defaultValue = -1
                            },
                            // A semester to open on; the newest when absent.
                            navArgument("year") {
                                type = NavType.IntType
                                defaultValue = -1
                            },
                            navArgument("semester") {
                                type = NavType.IntType
                                defaultValue = -1
                            },
                        )
                    ) { backStackEntry ->
                        val viewModel: FriendTimetableViewModel = hiltViewModel(backStackEntry)
                        FriendTimetableView(
                            viewModel = viewModel,
                            navController = navController,
                            onFriendChanged = {
                                // The friends list, when it's further back, shows the change on return.
                                runCatching { navController.getBackStackEntry(Channel.FriendsList.name) }
                                    .getOrNull()?.savedStateHandle?.set(FRIENDS_CHANGED, true)
                            },
                        )
                    }

                    composable(route = Channel.TimetableSharing.name) { backStackEntry ->
                        val viewModel: TimetableSharingViewModel = hiltViewModel(backStackEntry)
                        TimetableSharingListView(viewModel = viewModel, navController = navController)
                    }

                    composable(
                        route = Channel.TimetableSharingSemester.name + "/{year}/{semester}",
                        arguments = listOf(
                            navArgument("year") { type = NavType.IntType },
                            navArgument("semester") { type = NavType.IntType },
                        ),
                    ) { backStackEntry ->
                        // Shares the list's view model, so a choice here shows there on the way back.
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry(Channel.TimetableSharing.name)
                        }
                        val viewModel: TimetableSharingViewModel = hiltViewModel(parentEntry)
                        val semesters by viewModel.semesters.collectAsState()
                        val year = backStackEntry.arguments?.getInt("year")
                        val semesterValue = backStackEntry.arguments?.getInt("semester")
                        semesters.firstOrNull { it.year == year && it.semesterType.intValue == semesterValue }?.let { semester ->
                            TimetableSharingSemesterView(viewModel = viewModel, semester = semester, navController = navController)
                        }
                    }
                }

                /*___________Taxi___________*/
                navigation(
                    startDestination = Channel.Taxi.name,
                    route = "TaxiGraph"
                ) {
                    composable(
                        route = Channel.Taxi.name + "?roomId={roomId}",
                        arguments = listOf(
                            navArgument("roomId") {
                                nullable = true
                                type = NavType.StringType
                            }
                        ),
                        deepLinks = listOf(
                            navDeepLink {
                                uriPattern = Constants.TAXI_INVITE_URL + "{roomId}"
                                action = Intent.ACTION_VIEW
                            }
                        ),
                    )
                    { backStackEntry ->
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry("TaxiGraph")
                        }
                        val viewModel: TaxiListViewModelProtocol =
                            hiltViewModel<TaxiListViewModel>(parentEntry)

                        val taxiPreviewViewModel: TaxiPreviewViewModel =
                            hiltViewModel(backStackEntry)

                        TaxiListView(
                            viewModel = viewModel,
                            taxiPreviewViewModel = taxiPreviewViewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.TaxiRoomCreation.name,
                    ) { backStackEntry ->
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry("TaxiGraph")
                        }
                        val taxiListViewModel: TaxiListViewModelProtocol =
                            hiltViewModel<TaxiListViewModel>(parentEntry)
                        val taxiRoomCreationViewModel: TaxiRoomCreationViewModel =
                            hiltViewModel(backStackEntry)

                        TaxiRoomCreationView(
                            navController = navController,
                            taxiListViewModel = taxiListViewModel,
                            taxiRoomCreationViewModel = taxiRoomCreationViewModel
                        )
                    }

                    composable(
                        route = Channel.TaxiChatView.name + "?room_json={room_json}",
                        arguments = listOf(
                            navArgument("room_json") {
                                type = NavType.StringType
                                nullable = false
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: TaxiChatViewModel = hiltViewModel(backStackEntry)
                        TaxiChatView(
                            viewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.TaxiChatListView.name,
                    ) { backStackEntry ->
                        val viewModel: TaxiChatListViewModel = hiltViewModel(backStackEntry)
                        TaxiChatListView(viewModel, navController)
                    }

                    composable(
                        route = Channel.TaxiReportView.name + "?room_json={room_json}",
                        arguments = listOf(
                            navArgument("room_json") {
                                type = NavType.StringType
                                nullable = false
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: TaxiReportViewModel = hiltViewModel(backStackEntry)
                        TaxiReportView(viewModel, navController)
                    }
                }

                /*___________Ara___________*/
                navigation(
                    startDestination = "AraBoardList",
                    route = "AraGraph"
                ) {
                    navigation(
                        startDestination = Channel.Boards.name,
                        route = "AraBoardList"
                    ) {
                        composable(
                            route = Channel.Boards.name,
                        ) { backStackEntry ->
                            val viewModel: BoardListViewModel = hiltViewModel(backStackEntry)
                            BoardListView(viewModel = viewModel, navController = navController)
                        }

                        composable(
                            route = Channel.BoardList.name + "?board_json={board_json}",
                            arguments = listOf(
                                navArgument("board_json") {
                                    type = NavType.StringType
                                    nullable = false
                                }
                            ),
                        ) { backStackEntry ->
                            val viewModel: PostListViewModel = hiltViewModel(backStackEntry)
                            PostListView(
                                viewModel = viewModel,
                                navController = navController
                            )
                        }
                    }

                    composable(
                        route = Channel.HighlightPostList.name + "?section={section}",
                        arguments = listOf(
                            navArgument("section") {
                                type = NavType.StringType
                                nullable = false
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: HighlightPostListViewModel = hiltViewModel(backStackEntry)
                        HighlightPostListView(navController = navController, viewModel = viewModel)
                    }

                    composable(
                        route = Channel.PostView.name + "?postId={postId}",
                        arguments = listOf(
                            navArgument("postId") { type = NavType.IntType }
                        ),
                        deepLinks = listOf(
                            navDeepLink {
                                uriPattern = Constants.ARA_SHARE_URL + "{postId}"
                                action = Intent.ACTION_VIEW
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: PostViewModel = hiltViewModel(backStackEntry)
                        PostView(viewModel = viewModel, navController = navController)
                    }

                    composable(
                        route = Channel.PostCompose.name + "?board_json={board_json}&post_json={post_json}",
                        arguments = listOf(
                            navArgument("board_json") {
                                type = NavType.StringType
                                nullable = false
                            },
                            navArgument("post_json") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: PostComposeViewModel = hiltViewModel(backStackEntry)
                        PostComposeView(
                            viewModel = viewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.UserPostListView.name + "?author_json={author_json}",
                        arguments = listOf(
                            navArgument("author_json") {
                                type = NavType.StringType
                                nullable = false
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: UserPostListViewModel = hiltViewModel(backStackEntry)
                        UserPostListView(viewModel = viewModel, navController = navController)
                    }
                }

                composable(
                    route = Channel.SearchView.name,
                ) { backStackEntry ->
                    val viewModel: SearchViewModel = hiltViewModel(backStackEntry)
                    val taxiPreviewViewModel: TaxiPreviewViewModel =
                        hiltViewModel(backStackEntry)
                    SearchView(
                        viewModel = viewModel,
                        taxiPreviewViewModel = taxiPreviewViewModel,
                        navController = navController
                    )
                }

                composable(
                    route = Channel.SignOut.name
                ) { backStackEntry ->
                    val viewModel: SignInViewModel = hiltViewModel(backStackEntry)
                    SignInView(viewModel = viewModel)
                }

                /*___________Settings___________*/
                navigation(
                    startDestination = Channel.Settings.name,
                    route = "SettingsGraph"
                ) {
                    composable(
                        route = Channel.Settings.name,
                    ) { backStackEntry ->
                        val settingsEntry = remember(backStackEntry) {
                            navController.getBackStackEntry("SettingsGraph")
                        }
                        // Start fetching preferences while the settings menu is visible.
                        hiltViewModel<NotificationSettingsViewModel>(settingsEntry)
                        val viewModel: SettingsViewModel = hiltViewModel(backStackEntry)
                        SettingsView(
                            navController = navController,
                            settingsViewModel = viewModel
                        )
                    }

                    composable(
                        route = Channel.TimetableSettings.name
                    ) {
                        TimetableSettingsView(navController)
                    }
                    composable(
                        route = Channel.InterestedDepartments.name,
                    ) {
                        InterestedDepartmentsView(
                            navController
                        )
                    }

                    timetableThemeGraph(navController)

                    composable(
                        route = Channel.NotificationSettings.name,
                    ) { backStackEntry ->
                        val settingsEntry = remember(backStackEntry) {
                            navController.getBackStackEntry("SettingsGraph")
                        }
                        val viewModel: NotificationSettingsViewModel =
                            hiltViewModel(settingsEntry)
                        NotificationSettingsView(navController, viewModel)
                    }

                    composable(Channel.OpenSourceLicenses.name) {
                        OpenSourceLicensesView { navController.popBackStack() }
                    }

                    composable(
                        route = Channel.CreditView.name,
                    ) {
                        CreditView(navController = navController)
                    }

                    composable(
                        route = Channel.AraSettings.name,
                    ) { backStackEntry ->
                        val viewModel: AraSettingsViewModel = hiltViewModel(backStackEntry)
                        AraSettingsView(viewModel = viewModel, navController = navController)
                    }

                    composable(route = Channel.BoardSectionsSettings.name) {
                        BoardSectionsSettingsView(navController = navController)
                    }

                    composable(route = Channel.BlockedUsersSettings.name) {
                        BlockedUsersView(navController = navController)
                    }

                    composable(
                        route = Channel.FeedSettings.name,
                    ) { backStackEntry ->
                        val viewModel: FeedSettingsViewModel = hiltViewModel(backStackEntry)
                        FeedSettingsView(
                            viewModel = viewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.AraMyPostSettings.name + "?type_json={type_json}",
                        arguments = listOf(
                            navArgument("type_json") {
                                type = NavType.StringType
                                nullable = false
                            }
                        ),
                    ) { backStackEntry ->
                        val viewModel: AraMyPostViewModel = hiltViewModel(backStackEntry)
                        AraMyPostView(
                            viewModel = viewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.TaxiSettings.name,
                    ) { backStackEntry ->
                        val viewModel: TaxiSettingsViewModel = hiltViewModel(backStackEntry)
                        TaxiSettingsView(
                            viewModel = viewModel,
                            navController = navController
                        )
                    }

                    composable(
                        route = Channel.TaxiReportSettings.name,
                    ) { backStackEntry ->
                        val viewModel: TaxiReportListViewModel = hiltViewModel(backStackEntry)
                        TaxiReportListView(
                            viewModel = viewModel,
                            navController = navController
                        )
                    }
                }
            }
            TimetableAlerts(navController)
            MainDeepLinkHandler(
                navController = navController,
                onTabSelected = onTabClick
            )
        }
    }
}

//Rail whenever the window is wider than a portrait phone. Deliberately diverges from
//NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo, which returns the bar for
//compact-height windows i.e. phones in landscape. Tabletop keeps the bar so the rail
//does not straddle the hinge.
fun usesNavigationRail(adaptiveInfo: WindowAdaptiveInfo): Boolean =
    !adaptiveInfo.windowPosture.isTabletop &&
        adaptiveInfo.windowSizeClass.windowWidthSizeClass != WindowWidthSizeClass.COMPACT

@Preview
@Composable
private fun Preview() {
    Theme {
        MainTabBar(rememberNavController())
    }
}
