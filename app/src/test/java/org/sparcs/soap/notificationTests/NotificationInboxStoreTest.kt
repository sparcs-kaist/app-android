package org.sparcs.soap.notificationTests

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.app.domain.models.notification.InboxNotificationPage
import org.sparcs.soap.app.domain.repositories.NotificationInboxRepositoryProtocol
import org.sparcs.soap.app.domain.services.AppForegroundMonitor
import org.sparcs.soap.app.domain.services.NotificationInboxStore
import org.sparcs.soap.buddyTestSupport.useCase.MockAuthUseCase
import org.sparcs.soap.testSupport.MainDispatcherRule

class NotificationInboxStoreTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** The server's count, and gates that hold a request until the test lets it through. */
    private class FakeRepository : NotificationInboxRepositoryProtocol {
        var serverCount = 0
        var markReadGate: CompletableDeferred<Unit>? = null
        var countGate: CompletableDeferred<Unit>? = null
        var countFetches = 0
        override suspend fun fetchNotifications(cursor: String?, limit: Int) = InboxNotificationPage(emptyList(), null)
        override suspend fun fetchUnreadCount(): Int {
            countFetches += 1
            val counted = serverCount
            countGate?.await()
            return counted
        }
        override suspend fun markRead(id: String) {
            markReadGate?.await()
            serverCount -= 1
        }
        override suspend fun markAllRead() { serverCount = 0 }
    }

    private val repository = FakeRepository()
    private val foreground = object : AppForegroundMonitor {
        override val isForeground = MutableStateFlow(false)
    }
    private fun store() = NotificationInboxStore(repository, { MockAuthUseCase() }, foreground)

    @Test fun `a count asked for while a mark is on its way waits for it`() = runTest(mainDispatcherRule.testDispatcher) {
        repository.serverCount = 3
        val store = store()
        store.refreshNow()
        assertEquals(3, store.unreadCount.value)

        repository.markReadGate = CompletableDeferred()
        val marking = launch { store.markRead("1", wasUnread = true) }
        assertEquals(2, store.unreadCount.value)

        store.refreshNow()
        assertEquals(2, store.unreadCount.value)

        repository.markReadGate!!.complete(Unit)
        marking.join()
        assertEquals(2, store.unreadCount.value)
        assertEquals(2, repository.countFetches)
    }

    @Test fun `a count fetched before a mark is dropped and fetched again`() = runTest(mainDispatcherRule.testDispatcher) {
        repository.serverCount = 3
        val store = store()
        store.refreshNow()

        val firstFetch = CompletableDeferred<Unit>()
        repository.countGate = firstFetch
        val refreshing = launch { store.refreshNow() }
        repository.countGate = null
        store.markRead("1", wasUnread = true)
        assertEquals(2, store.unreadCount.value)

        // The first fetch counted 3 before the mark arrived; it's dropped for a fresh one.
        firstFetch.complete(Unit)
        refreshing.join()
        assertEquals(2, store.unreadCount.value)
        assertEquals(3, repository.countFetches)
    }
}
