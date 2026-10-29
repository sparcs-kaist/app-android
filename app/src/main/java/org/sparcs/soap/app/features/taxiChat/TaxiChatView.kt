package org.sparcs.soap.app.features.taxiChat

import org.sparcs.soap.app.features.taxiChatList.TaxiUnreadViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.helpers.Constants
import org.sparcs.soap.app.domain.models.taxi.ChatRenderItem
import org.sparcs.soap.app.domain.models.taxi.TaxiChat
import org.sparcs.soap.app.domain.models.taxi.TaxiRoom
import org.sparcs.soap.app.domain.models.taxi.TaxiUser
import org.sparcs.soap.app.features.fullscreenImage.FullscreenImagesViewer
import org.sparcs.soap.app.features.navigationBar.Channel
import org.sparcs.soap.app.features.taxiChat.components.CallTaxiDialog
import org.sparcs.soap.app.features.taxiChat.components.SendPaymentDialog
import org.sparcs.soap.app.features.taxiChat.components.TaxiChatInputBar
import org.sparcs.soap.app.features.taxiChat.components.TaxiChatViewNavigationBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.saveable.rememberSaveable
import org.sparcs.soap.app.features.taxiChat.rideInfo.TaxiRideInfoSheet
import org.sparcs.soap.app.features.taxiChat.components.TaxiSettlementAmountSheet
import org.sparcs.soap.app.features.taxiChatList.TaxiChatListViewModel
import org.sparcs.soap.app.features.taxiChatList.TaxiChatListViewModelProtocol
import org.sparcs.soap.app.features.taxiChatList.components.TaxiChatRoomList
import org.sparcs.soap.app.features.taxiChatList.components.TaxiChatRoomListSkeleton
import org.sparcs.soap.app.shared.extensions.analyticsScreen
import org.sparcs.soap.app.shared.mocks.taxi.mockList
import org.sparcs.soap.app.shared.views.contentViews.ErrorView
import org.sparcs.soap.app.shared.views.contentViews.GlobalAlertDialog
import org.sparcs.soap.app.theme.ui.Theme
import org.sparcs.soap.buddyPreviewSupport.taxi.PreviewTaxiChatListViewModel
import org.sparcs.soap.buddyPreviewSupport.taxi.PreviewTaxiChatViewModel
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaxiChatView(
    viewModel: TaxiChatViewModelProtocol = hiltViewModel<TaxiChatViewModel>(),
    listViewModel: TaxiChatListViewModelProtocol = hiltViewModel<TaxiChatListViewModel>(),
    navController: NavController,
) {
    val state by viewModel.state.collectAsState()
    val taxiUser by viewModel.taxiUser.collectAsState()
    val room by viewModel.room.collectAsState()
    val isUploading by viewModel.isUploading.collectAsState()

    var text by remember { mutableStateOf("") }
    var showCallTaxiAlert by remember { mutableStateOf(false) }
    var showPayMoneyAlert by remember { mutableStateOf(false) }
    var showSettlementAmountDialog by remember { mutableStateOf(false) }
    var gallery by remember { mutableStateOf<ChatGallery?>(null) }
    var showRideInfo by rememberSaveable { mutableStateOf(false) }
    val rideInfoSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    fun dismissCallTaxiAlert() { showCallTaxiAlert = false }
    fun dismissPayMoneyAlert() { showPayMoneyAlert = false }
    fun resetSettlementDialog() {
        showSettlementAmountDialog = false
    }
    fun dismissFullscreenImage() { gallery = null }

    // While the chat is on screen its chats are read as they arrive, so they neither count as
    // unread nor show as notifications.
    val unreadViewModel: TaxiUnreadViewModel = hiltViewModel()
    val unreadCounts by unreadViewModel.counts.collectAsState()
    LifecycleResumeEffect(room.id) {
        unreadViewModel.enterRoom(room.id)
        onPauseOrDispose { unreadViewModel.leaveRoom(room.id) }
    }

    LaunchedEffect(Unit) {
        viewModel.setup()
        viewModel.fetchInitialChats()
        listViewModel.fetchData()
    }

    // Trigger recomposition when departure time is reached
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(room.departAt) {
        val delayMs = room.departAt.time - Date().time
        if (delayMs > 0) {
            delay(delayMs + 1000)
            now = Date()
        }
    }

    val chatListContent = @Composable {
        ModalDrawerSheet(
            drawerContainerColor = MaterialTheme.colorScheme.surface,
            drawerShape = RectangleShape,
            modifier = Modifier.width(360.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                val listStateValue by listViewModel.state.collectAsState()
                Text(
                    text = stringResource(R.string.active_groups),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
                when (val listState = listStateValue) {
                    is TaxiChatListViewModel.ViewState.Loading -> TaxiChatRoomListSkeleton()
                    is TaxiChatListViewModel.ViewState.Loaded -> {
                        TaxiChatRoomList(
                            onGoing = listState.onGoing,
                            done = listState.done,
                            taxiUser = viewModel.taxiUser.collectAsState().value,
                            onRoomClick = { selectedRoom ->
                                coroutineScope.launch { drawerState.close() }
                                val json = Uri.encode(Gson().toJson(selectedRoom))
                                navController.navigate(Channel.TaxiChatView.name + "?room_json=$json") {
                                    popUpTo(Channel.TaxiChatView.name + "?room_json={room_json}") { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            unreadCounts = unreadCounts
                        )
                    }
                    is TaxiChatListViewModel.ViewState.Error -> {
                        ErrorView(error = listState.error, onRetry = { listViewModel.fetchData() })
                    }
                }
            }
        }
    }

    val mainScaffold = @Composable {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TaxiChatViewNavigationBar(
                    room = room,
                    onDismiss = { navController.popBackStack() },
                    onOpenRideInfo = { showRideInfo = true },
                )
            },
            bottomBar = {
                // Nothing to send while the chat failed to load.
                if (state !is TaxiChatViewModel.ViewState.Error) Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = if (isLandscape) Modifier.widthIn(max = 1000.dp)
                        else Modifier.fillMaxWidth()
                    ) {
                        TaxiChatInputBar(
                            text = text,
                            onTextChange = { text = it },
                            taxiUser = taxiUser,
                            isUploading = isUploading,
                            isCommitPaymentAvailable = viewModel.isCommitPaymentAvailable,
                            isCommitSettlementAvailable = viewModel.isCommitSettlementAvailable,
                            onSendText = { message ->
                                viewModel.sendChat(message, TaxiChat.ChatType.TEXT)
                            },
                            onSendImage = { bitmap ->
                                coroutineScope.launch { viewModel.sendImage(bitmap) }
                            },
                            onCommitSettlement = { showSettlementAmountDialog = true },
                            onCommitPayment = { showPayMoneyAlert = true }
                        )
                    }
                }
            },
            // The input bar pads itself for the gesture bar, so the chat's colour runs on behind it
            // rather than leaving a strip of the window's.
            modifier = Modifier.analyticsScreen("Taxi Chat")
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    TaxiChatPortraitLayout(
                        state = state,
                        room = room,
                        taxiUser = taxiUser,
                        listState = listState,
                        viewModel = viewModel,
                        onImageClick = { gallery = ChatGallery.of(viewModel.renderItems.value, selectedId = it) },
                        onPayMoneyClick = { showPayMoneyAlert = true },
                        coroutineScope = coroutineScope
                    )
                }
            }
        }
    }

    if (isLandscape) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = { chatListContent() },
            gesturesEnabled = true,
            scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f),
            modifier = Modifier.clipToBounds()
        ) {
            mainScaffold()
        }
    } else {
        mainScaffold()
    }

    if (showRideInfo) {
        val closeRideInfo: (then: () -> Unit) -> Unit = { then ->
            coroutineScope.launch { rideInfoSheetState.hide() }.invokeOnCompletion {
                showRideInfo = false
                then()
            }
        }
        TaxiRideInfoSheet(
            room = room,
            myUserId = taxiUser?.oid,
            isLeaveAvailable = viewModel.isLeaveRoomAvailable,
            sheetState = rideInfoSheetState,
            onDismiss = { showRideInfo = false },
            onArrivalChange = { viewModel.updateArrival(it) },
            onCarrierChange = { viewModel.toggleCarrier(it) },
            onCallTaxi = { showCallTaxiAlert = true },
            onReport = {
                closeRideInfo {
                    val json = Uri.encode(Gson().toJson(room))
                    navController.navigate("${Channel.TaxiReportView.name}?room_json=$json")
                }
            },
            onLeave = {
                coroutineScope.launch {
                    if (viewModel.leaveRoom()) {
                        showRideInfo = false
                        navController.popBackStack()
                    }
                }
            },
        )
    }

    if (showCallTaxiAlert) {
        CallTaxiDialog(room = room, onDismiss = ::dismissCallTaxiAlert)
    }

    if (showPayMoneyAlert) {
        SendPaymentDialog(
            account = viewModel.account,
            onAlreadySent = { coroutineScope.launch { viewModel.commitPayment() } },
            onDismiss = ::dismissPayMoneyAlert
        )
    }

    if (showSettlementAmountDialog) {
        TaxiSettlementAmountSheet(
            participantCount = room.participants.size,
            onDismiss = ::resetSettlementDialog,
            onCommit = viewModel::commitSettlement,
        )
    }

    GlobalAlertDialog(
        isPresented = viewModel.isAlertPresented,
        state = viewModel.alertState,
        onDismiss = { viewModel.isAlertPresented = false }
    )

    gallery?.let { gallery ->
        Dialog(
            onDismissRequest = ::dismissFullscreenImage,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            FullscreenImagesViewer(
                imageUrls = gallery.urls,
                startIndex = gallery.startIndex,
                onDismiss = ::dismissFullscreenImage,
            )
        }
    }
}

/** Every photo sent in the chat, oldest first, opened at the one that was tapped, as on iOS. */
internal data class ChatGallery(val urls: List<String>, val startIndex: Int) {
    companion object {
        fun of(items: List<ChatRenderItem>, selectedId: String): ChatGallery {
            val ids = items.mapNotNull { item ->
                (item as? ChatRenderItem.Message)?.chat?.takeIf { it.type == TaxiChat.ChatType.S3IMG }?.content
            }
            // The tapped photo is always in the chat, but open it alone if the list has moved on.
            val index = ids.indexOf(selectedId)
            val shown = if (index >= 0) ids else listOf(selectedId)
            return ChatGallery(shown.map { Constants.taxiChatImageURL + it }, maxOf(index, 0))
        }
    }
}

@Composable
private fun TaxiChatPortraitLayout(
    state: TaxiChatViewModel.ViewState,
    room: TaxiRoom,
    taxiUser: TaxiUser?,
    listState: LazyListState,
    viewModel: TaxiChatViewModelProtocol,
    onImageClick: (String) -> Unit,
    onPayMoneyClick: () -> Unit,
    coroutineScope: CoroutineScope
) {
    Crossfade(
        targetState = state,
        animationSpec = tween(300),
        label = "StateTransition"
    ) { currentState ->
        when (currentState) {
            is TaxiChatViewModel.ViewState.Loading -> {
                ChatLoadingSkeleton()
            }

            is TaxiChatViewModel.ViewState.Loaded -> {
                val shouldLoadMore by remember {
                    derivedStateOf {
                        val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.maxOfOrNull { it.index } ?: 0
                        val totalCount = listState.layoutInfo.totalItemsCount
                        totalCount > 0 && lastVisibleIndex >= totalCount - 3
                    }
                }

                LaunchedEffect(Unit) {
                    snapshotFlow { shouldLoadMore }.collect { loadMore ->
                            if (loadMore) { viewModel.loadMoreChats() }
                        }
                }

                ChatCollectionView(
                    items = viewModel.renderItems.collectAsState().value,
                    room = room,
                    user = taxiUser,
                    onImageClick = onImageClick,
                    onCommitPayment = onPayMoneyClick,
                    listState = listState,
                    scrollToBottomTrigger = viewModel.scrollToBottomTrigger
                )
            }

            is TaxiChatViewModel.ViewState.Error -> {
                ErrorView(
                    error = currentState.error,
                    onRetry = { coroutineScope.launch { viewModel.fetchInitialChats() } }
                )
            }
        }
    }
}


@Preview(showBackground = true, name = "Loading State")
@Composable
private fun TaxiChatView_Loading_Preview() {
    val viewModel = PreviewTaxiChatViewModel(initialState = TaxiChatViewModel.ViewState.Loading)
    Theme {
        TaxiChatView(
            viewModel = viewModel,
            listViewModel = PreviewTaxiChatListViewModel(TaxiChatListViewModel.ViewState.Loading),
            navController = rememberNavController()
        )
    }
}

@Preview(showBackground = true, name = "Loaded State Landscape", widthDp = 1200, heightDp = 800)
@Composable
private fun TaxiChatView_Loaded_Landscape_Preview() {
    val viewModel = PreviewTaxiChatViewModel(initialState = TaxiChatViewModel.ViewState.Loaded)
    Theme {
        TaxiChatView(
            viewModel = viewModel,
            listViewModel = PreviewTaxiChatListViewModel(
                TaxiChatListViewModel.ViewState.Loaded(
                    TaxiRoom.mockList().subList(0, 3),
                    TaxiRoom.mockList().subList(3, 5)
                )
            ),
            navController = rememberNavController()
        )
    }
}

@Preview(showBackground = true, name = "Loaded State")
@Composable
private fun TaxiChatView_Loaded_Preview() {
    val viewModel = PreviewTaxiChatViewModel(initialState = TaxiChatViewModel.ViewState.Loaded)
    Theme {
        TaxiChatView(
            viewModel = viewModel,
            listViewModel = PreviewTaxiChatListViewModel(
                TaxiChatListViewModel.ViewState.Loaded(
                    TaxiRoom.mockList().subList(0, 3),
                    TaxiRoom.mockList().subList(3, 5)
                )
            ),
            navController = rememberNavController()
        )
    }
}

@Preview(showBackground = true, name = "Error State")
@Composable
private fun TaxiChatView_Error_Preview() {
    val viewModel = PreviewTaxiChatViewModel(initialState = TaxiChatViewModel.ViewState.Error(Exception()))
    Theme {
        TaxiChatView(
            viewModel = viewModel,
            listViewModel = PreviewTaxiChatListViewModel(TaxiChatListViewModel.ViewState.Error(Exception())),
            navController = rememberNavController()
        )
    }
}
