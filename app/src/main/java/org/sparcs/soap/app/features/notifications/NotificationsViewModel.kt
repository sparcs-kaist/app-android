package org.sparcs.soap.app.features.notifications

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.enums.Event
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.notification.InboxNotification
import org.sparcs.soap.app.domain.repositories.NotificationInboxRepositoryProtocol
import org.sparcs.soap.app.domain.services.AnalyticsServiceProtocol
import org.sparcs.soap.app.domain.services.NotificationInboxStoreProtocol
import org.sparcs.soap.app.shared.extensions.toAlertState
import org.sparcs.soap.buddyTestSupport.MockAnalyticsService
import timber.log.Timber
import javax.inject.Inject

interface NotificationsViewModelProtocol {
    val state: NotificationsViewModel.ViewState
    val notifications: List<InboxNotification>
    val isRefreshing: Boolean
    val isLoadingMore: Boolean
    val hasUnread: Boolean
    var alertState: AlertState?
    var isAlertPresented: Boolean

    fun load()
    fun refresh()
    /** Loads the next page once [notification], the last one shown, appears. */
    fun loadMoreIfNeeded(notification: InboxNotification)
    /** Marks [notification] read and returns where it leads, without waiting for the server. */
    fun open(notification: InboxNotification): InboxNotification.Destination?
    fun markRead(notification: InboxNotification)
    fun markAllRead()
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: NotificationInboxRepositoryProtocol,
    private val store: NotificationInboxStoreProtocol,
    private val analyticsService: AnalyticsServiceProtocol = MockAnalyticsService(),
) : ViewModel(), NotificationsViewModelProtocol {

    sealed interface ViewState {
        data object Loading : ViewState
        data object Loaded : ViewState
        data class Error(val error: Exception) : ViewState
    }

    override var state: ViewState by mutableStateOf(ViewState.Loading)
        private set
    override var notifications: List<InboxNotification> by mutableStateOf(emptyList())
        private set
    override var isRefreshing: Boolean by mutableStateOf(false)
        private set
    override var isLoadingMore: Boolean by mutableStateOf(false)
        private set
    override var alertState: AlertState? by mutableStateOf(null)
    override var isAlertPresented: Boolean by mutableStateOf(false)

    override val hasUnread: Boolean get() = notifications.any { !it.isRead }

    private var nextCursor: String? = null
    // Changes whenever the list is loaded afresh, so a page fetched for the list it replaced is
    // dropped rather than appended to the new one.
    private var listGeneration = 0

    override fun load() {
        if (state is ViewState.Error) state = ViewState.Loading
        viewModelScope.launch { fetchFirstPage() }
    }

    override fun refresh() {
        viewModelScope.launch {
            isRefreshing = true
            fetchFirstPage()
            isRefreshing = false
        }
    }

    private suspend fun fetchFirstPage() {
        listGeneration += 1
        val generation = listGeneration
        try {
            val page = repository.fetchNotifications(cursor = null, limit = PAGE_SIZE)
            if (generation != listGeneration) return
            notifications = page.items
            nextCursor = page.nextCursor
            state = ViewState.Loaded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "[NotificationsViewModel] Failed to fetch notifications")
            // A failed pull to refresh keeps what's already shown.
            if (state !is ViewState.Loaded) {
                state = ViewState.Error(e)
            } else {
                alertState = e.toAlertState(R.string.inbox_error_load)
                isAlertPresented = true
            }
        }
        // The list is what the badge counts, so it's brought up to date with it.
        store.refreshNow()
    }

    override fun loadMoreIfNeeded(notification: InboxNotification) {
        val cursor = nextCursor ?: return
        if (notification.id != notifications.lastOrNull()?.id || isLoadingMore) return
        isLoadingMore = true
        val generation = listGeneration
        viewModelScope.launch {
            try {
                val page = repository.fetchNotifications(cursor = cursor, limit = PAGE_SIZE)
                // Refreshed in the meantime: this page belongs to the list that was replaced.
                if (generation != listGeneration) return@launch
                val shown = notifications.map { it.id }.toSet()
                notifications = notifications + page.items.filterNot { it.id in shown }
                nextCursor = page.nextCursor
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation != listGeneration) return@launch
                Timber.e(e, "[NotificationsViewModel] Failed to load more notifications")
                alertState = e.toAlertState(R.string.inbox_error_load_more)
                isAlertPresented = true
            } finally {
                isLoadingMore = false
            }
        }
    }

    override fun open(notification: InboxNotification): InboxNotification.Destination? {
        analyticsService.logEvent(NotificationsViewEvent.NotificationOpened(notification.kind))
        markRead(notification)
        return notification.destination
    }

    override fun markRead(notification: InboxNotification) {
        if (notification.isRead || notifications.firstOrNull { it.id == notification.id }?.isRead != false) return
        setRead(notification.id, true)
        viewModelScope.launch {
            try {
                store.markRead(notification.id, wasUnread = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The server still counts it, so the list shows it unread again, matching the badge.
                setRead(notification.id, false)
            }
        }
    }

    override fun markAllRead() {
        viewModelScope.launch {
            try {
                store.markAllRead()
                notifications = notifications.map { it.copy(isRead = true) }
                analyticsService.logEvent(NotificationsViewEvent.MarkedAllRead)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "[NotificationsViewModel] Failed to mark all notifications read")
                alertState = e.toAlertState(R.string.inbox_error_mark_read)
                isAlertPresented = true
            }
        }
    }

    private fun setRead(id: String, isRead: Boolean) {
        notifications = notifications.map { if (it.id == id) it.copy(isRead = isRead) else it }
    }

    companion object {
        private const val PAGE_SIZE = 20
    }
}

sealed class NotificationsViewEvent : Event {
    data class NotificationOpened(val kind: InboxNotification.Kind) : NotificationsViewEvent()
    data object MarkedAllRead : NotificationsViewEvent()

    override val source: String = "NotificationsView"

    override val name: String
        get() = when (this) {
            is NotificationOpened -> "notification_opened"
            MarkedAllRead -> "notifications_marked_all_read"
        }

    override val parameters: Map<String, Any>
        get() = when (this) {
            is NotificationOpened -> mapOf("source" to source, "kind" to kind.analyticsName)
            MarkedAllRead -> mapOf("source" to source)
        }
}

private val InboxNotification.Kind.analyticsName: String
    get() = when (this) {
        is InboxNotification.Kind.FeedComment -> "feed_comment"
        is InboxNotification.Kind.FeedReply -> "feed_reply"
        is InboxNotification.Kind.AraComment -> "ara_comment"
        is InboxNotification.Kind.AraReply -> "ara_reply"
        InboxNotification.Kind.Other -> "other"
    }
