package org.sparcs.soap.app.domain.services

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.sparcs.soap.app.domain.repositories.NotificationInboxRepositoryProtocol
import org.sparcs.soap.app.domain.usecases.AuthUseCaseProtocol
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/**
 * How many notifications in the Feed tab's list you haven't read, for the badge on its menu.
 *
 * Fetched from the server when you sign in, whenever Buddy comes back to the foreground and when a
 * Feed or Ara push arrives. Reading notifications lowers it straight away. It isn't part of any
 * launcher badge.
 */
interface NotificationInboxStoreProtocol {
    val unreadCount: StateFlow<Int>

    /** Replaces the count with the server's. */
    fun refresh()
    /** Replaces the count with the server's, and returns once it has. */
    suspend fun refreshNow()
    /** Marks the notification read on the server and lowers the count, if it was unread. */
    suspend fun markRead(id: String, wasUnread: Boolean)
    /** Marks every notification read on the server and clears the count. */
    suspend fun markAllRead()
}

class MockNotificationInboxStore(count: Int = 0) : NotificationInboxStoreProtocol {
    override val unreadCount = MutableStateFlow(count)
    var refreshCount = 0
        private set
    val markedRead = mutableListOf<Pair<String, Boolean>>()
    var markReadError: Exception? = null
    var markAllReadError: Exception? = null

    override fun refresh() { refreshCount += 1 }
    override suspend fun refreshNow() { refreshCount += 1 }
    override suspend fun markRead(id: String, wasUnread: Boolean) {
        markedRead += id to wasUnread
        markReadError?.let { throw it }
        if (wasUnread) unreadCount.update { maxOf(0, it - 1) }
    }
    override suspend fun markAllRead() {
        markAllReadError?.let { throw it }
        unreadCount.value = 0
    }
}

@Singleton
class NotificationInboxStore @Inject constructor(
    private val repository: NotificationInboxRepositoryProtocol,
    private val authUseCaseProvider: Provider<AuthUseCaseProtocol>,
    private val foregroundMonitor: AppForegroundMonitor,
) : NotificationInboxStoreProtocol {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _unreadCount = MutableStateFlow(0)
    override val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    // Only fetched while signed in: an unauthorised request ends the session, which would also
    // cancel a sign-in under way.
    @Volatile private var isAuthenticated = false
    // Changes whenever you sign in or out, so a count fetched for a session that has ended is dropped.
    @Volatile private var session = 0
    // Changes whenever notifications are marked read, so a count fetched before that is dropped
    // rather than bringing back what was just read.
    @Volatile private var readGeneration = 0

    init {
        scope.launch {
            combine(authUseCaseProvider.get().isAuthenticatedFlow, foregroundMonitor.isForeground, ::Pair)
                .collect { (authenticated, foreground) ->
                    if (authenticated != isAuthenticated || session == 0) {
                        isAuthenticated = authenticated
                        session += 1
                        // The next person to sign in mustn't see the previous account's count.
                        _unreadCount.value = 0
                    }
                    if (authenticated && foreground) refresh()
                }
        }
    }

    override fun refresh() {
        scope.launch { refreshNow() }
    }

    override suspend fun refreshNow() {
        if (!isAuthenticated) return
        val fetchedSession = session
        val fetchedGeneration = readGeneration
        try {
            val count = repository.fetchUnreadCount()
            if (session == fetchedSession && readGeneration == fetchedGeneration) _unreadCount.value = count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "[NotificationInboxStore] Failed to fetch unread notifications")
        }
    }

    override suspend fun markRead(id: String, wasUnread: Boolean) {
        readGeneration += 1
        if (wasUnread) _unreadCount.update { maxOf(0, it - 1) }
        try {
            repository.markRead(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "[NotificationInboxStore] Failed to mark a notification read")
            refreshNow()
            throw e
        }
    }

    override suspend fun markAllRead() {
        repository.markAllRead()
        readGeneration += 1
        _unreadCount.value = 0
    }
}
