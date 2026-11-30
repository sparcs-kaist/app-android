package org.sparcs.soap.app.features.taxiChat

import androidx.annotation.StringRes
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.taxi.ChatRenderItem
import org.sparcs.soap.app.domain.models.taxi.TaxiChat
import org.sparcs.soap.app.domain.models.taxi.TaxiParticipant
import org.sparcs.soap.app.domain.models.taxi.TaxiRoom
import org.sparcs.soap.app.domain.models.taxi.TaxiUser
import org.sparcs.soap.app.domain.repositories.taxi.TaxiRoomRepositoryProtocol
import org.sparcs.soap.app.domain.usecases.UserUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.taxi.TaxiChatUseCaseProtocol
import org.sparcs.soap.app.features.taxiChat.components.ChatBubblePositionResolver
import org.sparcs.soap.app.features.taxiChat.components.ChatRenderItemBuilder
import org.sparcs.soap.app.features.taxiChat.components.DefaultMessagePresentationPolicy
import org.sparcs.soap.app.features.taxiChat.components.TaxiGroupingPolicy
import org.sparcs.soap.app.shared.extensions.toAlertState
import timber.log.Timber
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import org.sparcs.soap.app.domain.services.MockTaxiUnreadStore
import org.sparcs.soap.app.domain.services.TaxiUnreadStoreProtocol


interface TaxiChatViewModelProtocol {
    /** Marks this ride's chat as on screen, whose chats are read as they arrive. */
    fun enterChat()
    /** Marks this ride's chat as no longer on screen. */
    fun exitChat()

    // MARK: - ViewModel Properties
    val state: StateFlow<TaxiChatViewModel.ViewState>
    val renderItems: StateFlow<List<ChatRenderItem>>
    val taxiUser: StateFlow<TaxiUser?>

    var alertState: AlertState?
    var isAlertPresented: Boolean

    val room: StateFlow<TaxiRoom>
    val isUploading: StateFlow<Boolean>

    // MARK: - Computed Properties
    val isLeaveRoomAvailable: Boolean
    val isCommitSettlementAvailable: Boolean
    val isCommitPaymentAvailable: Boolean
    val account: String?
    val topChatID: String?

    var scrollToBottomTrigger: Int

    // MARK: - Functions
    suspend fun setup()

    suspend fun loadMoreChats()
    suspend fun fetchInitialChats()
    fun sendChat(message: String, type: TaxiChat.ChatType)
    suspend fun leaveRoom(): Boolean
    fun commitSettlement(amount: Int)
    suspend fun commitPayment()
    suspend fun sendImage(image: Bitmap)
    fun switchRoom(newRoom: TaxiRoom)
    fun toggleCarrier(hasCarrier: Boolean)
    fun updateArrival(isArrived: Boolean)
}

@HiltViewModel
class TaxiChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val taxiChatUseCase: TaxiChatUseCaseProtocol,
    val userUseCase: UserUseCaseProtocol,
    private val taxiRoomRepository: TaxiRoomRepositoryProtocol,
    private val taxiUnreadStore: TaxiUnreadStoreProtocol = MockTaxiUnreadStore(),
) : ViewModel(), TaxiChatViewModelProtocol {

    // The ride last entered, which is left even if the ride shown changes meanwhile.
    private var enteredRoomId: String? = null

    // While the chat is on screen its chats are read as they arrive, so they neither count as
    // unread nor show as notifications.
    override fun enterChat() {
        val roomId = room.value.id
        enteredRoomId = roomId
        taxiUnreadStore.enterRoom(roomId)
    }

    override fun exitChat() {
        enteredRoomId?.let(taxiUnreadStore::leaveRoom)
        enteredRoomId = null
    }

    private val initialRoom: TaxiRoom by lazy {
        val json = savedStateHandle.get<String>("room_json")
            ?: throw IllegalStateException("room_json is null. TaxiChatViewModel requires a room_json to initialize.")
        Gson().fromJson(Uri.decode(json), TaxiRoom::class.java)
    }

    sealed class ViewState {
        data object Loading : ViewState()
        data object Loaded : ViewState()
        data class Error(val error: Exception) : ViewState()
    }

    // MARK: - ViewModel Properties
    private val _room = MutableStateFlow(initialRoom)
    override val room: StateFlow<TaxiRoom> = _room.asStateFlow()

    private val _state = MutableStateFlow<ViewState>(ViewState.Loading)
    override val state: StateFlow<ViewState> = _state.asStateFlow()

    private val _taxiUser = MutableStateFlow<TaxiUser?>(null)
    override val taxiUser: StateFlow<TaxiUser?> = _taxiUser.asStateFlow()

    override var topChatID: String? = null
        private set

    override var alertState: AlertState? by mutableStateOf(null)
    override var isAlertPresented: Boolean by mutableStateOf(false)

    private val _isUploading = MutableStateFlow(false)
    override val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private var isFetching = false
    private var fetchedBeforeTimestamps: MutableSet<Long> = mutableSetOf()
    private var isInitialFetching = false
    private val _scrollToBottomTrigger = MutableStateFlow(0)
    override var scrollToBottomTrigger: Int
        get() = _scrollToBottomTrigger.value
        set(value) {
            _scrollToBottomTrigger.value = value
        }
    private val isBound = AtomicBoolean(false)

    private val builder = ChatRenderItemBuilder(
        policy = TaxiGroupingPolicy(),
        positionResolver = ChatBubblePositionResolver(),
        presentationPolicy = DefaultMessagePresentationPolicy()
    )
    private val _renderItems = MutableStateFlow<List<ChatRenderItem>>(emptyList())
    override val renderItems: StateFlow<List<ChatRenderItem>> = _renderItems.asStateFlow()

    // MARK: - Setup
    override suspend fun setup() {
        taxiChatUseCase.setRoom(room.value, owner = this)
        bind()
        viewModelScope.launch { fetchTaxiUser() }
        viewModelScope.launch { taxiChatUseCase.refreshRoom() }
    }

    override fun switchRoom(newRoom: TaxiRoom) {
        _room.value = newRoom
        isFetching = false
        fetchedBeforeTimestamps.clear()
        taxiChatUseCase.setRoom(newRoom)
        taxiChatUseCase.switchRoom(newRoom.id)
    }

    private suspend fun fetchTaxiUser() {
        if (userUseCase.taxiUser == null) {
            try {
                userUseCase.fetchTaxiUser()
            } catch (e: Exception) {
                Timber.tag("TaxiChatViewModel").e(e, "Failed to fetch taxi user")
            }
        }
        _taxiUser.value = userUseCase.taxiUser
    }

    private fun bind() {
        if (!isBound.compareAndSet(false, true)) return
        combine(taxiChatUseCase.chats, taxiUser) { chats, user -> chats to user?.oid.orEmpty() }
            .onEach { (chats, myId) ->
                val distinctChats = chats.distinctBy { it.id }
                val filtered = distinctChats.filter { it.roomID == room.value.id }

                val builtItems = builder.build(filtered, myUserID = myId)

                if (_renderItems.value == builtItems) {
                    return@onEach
                }

                val lastItemId = _renderItems.value.lastOrNull()?.id
                val newLastItemId = builtItems.lastOrNull()?.id

                _renderItems.value = builtItems

                if (lastItemId != null && lastItemId != newLastItemId) {
                    scrollToBottomTrigger += 1
                }

                if (builtItems.isNotEmpty() && _state.value is ViewState.Loading) {
                    _state.value = ViewState.Loaded
                }
            }
            .flowOn(Dispatchers.Default)
            .launchIn(viewModelScope)


        taxiChatUseCase.roomUpdateFlow
            .onEach { updatedRoom ->
                _room.value = updatedRoom
            }
            .flowOn(Dispatchers.Main)
            .launchIn(viewModelScope)
    }

    // MARK: - Chat loading
    override suspend fun loadMoreChats() {
        if (isFetching) return

        val oldestChatTime = renderItems.value
            .filterIsInstance<ChatRenderItem.Message>()
            .firstOrNull()
            ?.chat
            ?.time
            ?: return

        if (fetchedBeforeTimestamps.contains(oldestChatTime.time)) return

        isFetching = true
        try {
            taxiChatUseCase.fetchChats(before = oldestChatTime)
            fetchedBeforeTimestamps.add(oldestChatTime.time)
        } catch (e: Exception) {
            Timber.e(e, "loadMoreChats failed")
        } finally {
            isFetching = false
        }
    }

    override suspend fun fetchInitialChats() {
        if (isInitialFetching) return
        isInitialFetching = true
        try {
            taxiChatUseCase.fetchInitialChats()
            _state.value = ViewState.Loaded
        } finally {
            isInitialFetching = false
        }
    }

    // MARK: - Chat send
    override fun sendChat(message: String, type: TaxiChat.ChatType) {
        if (type == TaxiChat.ChatType.TEXT && message.isBlank()) return
        viewModelScope.launch {
            taxiChatUseCase.sendChat(message, type)
            scrollToBottomTrigger += 1
        }
    }

    // MARK: - Room management
    override suspend fun leaveRoom(): Boolean {
        return try {
            taxiRoomRepository.leaveRoom(room.value.id)
            true
        } catch (e: Exception){
            this.alertState = e.toAlertState(R.string.error_unknown)
            this.isAlertPresented = true
            false
        }
    }

    override val isLeaveRoomAvailable: Boolean
        get() {
            val currentRoom = room.value
            val isTimeDeparted = Date().after(currentRoom.departAt)
            return !(currentRoom.isDeparted || isTimeDeparted)
        }

    override val isCommitSettlementAvailable: Boolean
        get() {
            val currentRoom = room.value
            val isTimeDeparted = Date().after(currentRoom.departAt)
            val isAlreadySettled = (currentRoom.settlementTotal ?: 0) > 0
            
            return (currentRoom.isDeparted || isTimeDeparted) && !isAlreadySettled
        }


    override fun commitSettlement(amount: Int) {
        if (amount <= 0 || room.value.participants.isEmpty()) return
        viewModelScope.launch {
            try {
                val newRoom = taxiRoomRepository.commitSettlement(room.value.id, amount)
                _room.value = newRoom

                // Explicitly refresh UseCase state
                taxiChatUseCase.refreshRoom()

                val me = newRoom.participants.firstOrNull { it.id == taxiUser.value?.oid }
                if (me?.isSettlement == TaxiParticipant.SettlementType.RequestedSettlement) {
                    val myAccount = _taxiUser.value?.account
                    taxiChatUseCase.sendChat(myAccount, TaxiChat.ChatType.ACCOUNT)
                }
            } catch (e: Exception) {
                alertState = e.toAlertState(R.string.error_settlement_failed)
                isAlertPresented = true

                Timber.e(e, "commitSettlement failed")
            }
        }
    }


    override suspend fun commitPayment() {
        try {
            val newRoom = taxiRoomRepository.commitPayment(room.value.id)
            _room.value = newRoom
            
            // Explicitly refresh UseCase state
            taxiChatUseCase.refreshRoom()
        } catch (e: Exception) {
            this.alertState = e.toAlertState(R.string.error_payment_failed)
            this.isAlertPresented = true
            Timber.e(e, "Failed to commit payment")
        }
    }

    override fun toggleCarrier(hasCarrier: Boolean) {
        updateMine(
            change = { it.copy(hasCarrier = hasCarrier) },
            send = { taxiRoomRepository.toggleCarrier(id = room.value.id, hasCarrier = hasCarrier) },
            error = R.string.error_toggle_carrier_failed,
        )
    }

    override fun updateArrival(isArrived: Boolean) {
        updateMine(
            change = { it.copy(isArrived = isArrived) },
            send = { taxiRoomRepository.updateArrival(id = room.value.id, isArrived = isArrived) },
            error = R.string.error_update_arrival_failed,
        )
    }

    /**
     * Changes your own rider entry at once, so the switch you touched moves straight away, then
     * sends it; the room comes back from the server, or your entry is put back if it refuses.
     */
    private fun updateMine(
        change: (TaxiParticipant) -> TaxiParticipant,
        send: suspend () -> TaxiRoom,
        @StringRes error: Int,
    ) {
        val myId = _taxiUser.value?.oid
        val before = room.value
        if (myId != null) {
            _room.value = before.copy(participants = before.participants.map { if (it.id == myId) change(it) else it })
        }
        viewModelScope.launch {
            try {
                val updatedRoom = send()
                _room.value = updatedRoom
                taxiChatUseCase.setRoom(updatedRoom)
            } catch (e: Exception) {
                _room.value = before
                alertState = e.toAlertState(error)
                isAlertPresented = true
                Timber.e(e, "updating your status failed")
            }
        }
    }

    override val isCommitPaymentAvailable: Boolean
        get() = room.value.canCommitPayment(taxiUser.value?.oid)


    override val account: String?
        get() {
            val paidParticipant = room.value.participants
                .firstOrNull { it.isSettlement == TaxiParticipant.SettlementType.RequestedSettlement }
                ?: return null

            return taxiChatUseCase.accountChats
                .lastOrNull { it.authorID == paidParticipant.id }
                ?.content
        }

    override fun onCleared() {
        taxiChatUseCase.unbind(owner = this)
        super.onCleared()
    }

    // MARK: - Image upload
    override suspend fun sendImage(image: Bitmap) {
        _isUploading.value = true
        try {
            taxiChatUseCase.sendImage(image)

            scrollToBottomTrigger += 1
        } finally {
            _isUploading.value = false
        }
    }
}
