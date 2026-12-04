package org.sparcs.soap.notificationTests

import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.app.domain.models.notification.InboxNotification
import org.sparcs.soap.app.domain.models.notification.InboxNotification.Destination
import org.sparcs.soap.app.domain.models.notification.InboxNotification.Kind
import org.sparcs.soap.app.domain.models.notification.InboxNotificationPage
import org.sparcs.soap.app.domain.repositories.NotificationInboxRepositoryProtocol
import org.sparcs.soap.app.domain.services.MockNotificationInboxStore
import org.sparcs.soap.app.features.notifications.NotificationSection
import org.sparcs.soap.app.features.notifications.NotificationsViewModel
import org.sparcs.soap.app.features.notifications.NotificationsViewModel.ViewState
import org.sparcs.soap.testSupport.MainDispatcherRule
import java.time.ZoneOffset
import java.util.Date

class NotificationsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeRepository : NotificationInboxRepositoryProtocol {
        val pages = mutableListOf<Result<InboxNotificationPage>>()
        val requestedCursors = mutableListOf<String?>()
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun fetchNotifications(cursor: String?, limit: Int): InboxNotificationPage {
            requestedCursors += cursor
            val page = pages.removeAt(0)
            gate?.await()
            return page.getOrThrow()
        }
        override suspend fun fetchUnreadCount(): Int = 0
        override suspend fun markRead(id: String) {}
        override suspend fun markAllRead() {}
    }

    private fun notification(id: String, isRead: Boolean = false, createdAt: Date = Date(0)) = InboxNotification(
        id = id, kind = Kind.FeedComment("Mina"), title = null, body = "Hi", postTitle = "Post",
        destination = Destination.FeedPost("post-$id", null), isRead = isRead, createdAt = createdAt,
    )

    private val repository = FakeRepository()
    private val store = MockNotificationInboxStore(count = 2)
    private fun viewModel() = NotificationsViewModel(repository, store)

    @Test fun `loads the first page and refreshes the badge`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("2"), notification("1", isRead = true)), "1"))
        val viewModel = viewModel()

        viewModel.load()

        assertEquals(ViewState.Loaded, viewModel.state)
        assertEquals(listOf("2", "1"), viewModel.notifications.map { it.id })
        assertTrue(viewModel.hasUnread)
        assertEquals(1, store.refreshCount)
    }

    @Test fun `a failed first load shows an error, a failed refresh keeps the list`() {
        repository.pages += Result.failure(Exception("offline"))
        val viewModel = viewModel()
        viewModel.load()
        assertTrue(viewModel.state is ViewState.Error)

        repository.pages += Result.success(InboxNotificationPage(listOf(notification("1")), null))
        viewModel.load()
        repository.pages += Result.failure(Exception("offline"))
        viewModel.refresh()

        assertEquals(listOf("1"), viewModel.notifications.map { it.id })
        assertTrue(viewModel.isAlertPresented)
    }

    @Test fun `loads the next page after the last notification, without duplicates`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("3"), notification("2")), "2"))
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("2"), notification("1")), null))
        val viewModel = viewModel()
        viewModel.load()

        viewModel.loadMoreIfNeeded(viewModel.notifications.first())
        viewModel.loadMoreIfNeeded(viewModel.notifications.last())

        assertEquals(listOf(null, "2"), repository.requestedCursors)
        assertEquals(listOf("3", "2", "1"), viewModel.notifications.map { it.id })
    }

    @Test fun `opening an unread notification marks it read and returns where it leads`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("1")), null))
        store.unreadCount.value = 1
        val viewModel = viewModel()
        viewModel.load()

        val destination = viewModel.open(viewModel.notifications.first())
        viewModel.markRead(viewModel.notifications.first())

        assertEquals(Destination.FeedPost("post-1", null), destination)
        assertFalse(viewModel.hasUnread)
        assertEquals(listOf("1" to true), store.markedRead)
        assertEquals(0, store.unreadCount.value)
    }

    @Test fun `a failed mark-read shows the notification unread again`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("1")), null))
        store.markReadError = Exception("offline")
        val viewModel = viewModel()
        viewModel.load()

        viewModel.markRead(viewModel.notifications.first())

        assertTrue(viewModel.hasUnread)
    }

    @Test fun `Mark All as Read marks every notification read, or alerts`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("2"), notification("1")), null))
        val viewModel = viewModel()
        viewModel.load()

        store.markAllReadError = Exception("offline")
        viewModel.markAllRead()
        assertTrue(viewModel.hasUnread)
        assertTrue(viewModel.isAlertPresented)

        store.markAllReadError = null
        viewModel.markAllRead()
        assertFalse(viewModel.hasUnread)
        assertEquals(0, store.unreadCount.value)
    }

    @Test fun `Mark All as Read is on while the badge counts unread ones not loaded yet`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("2", isRead = true)), "2"))
        store.unreadCount.value = 1
        val viewModel = viewModel()
        viewModel.load()

        assertTrue(viewModel.hasUnread)
    }

    @Test fun `a refresh fetched before a notification was read keeps it read`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("2"), notification("1")), null))
        val viewModel = viewModel()
        viewModel.load()

        repository.gate = CompletableDeferred()
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("2"), notification("1")), null))
        viewModel.refresh()
        viewModel.markRead(viewModel.notifications.first { it.id == "1" })
        repository.gate!!.complete(Unit)

        assertEquals(listOf(false, true), viewModel.notifications.map { it.isRead })
    }

    @Test fun `a page fetched before Mark All as Read shows read`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("2")), "2"))
        val viewModel = viewModel()
        viewModel.load()

        repository.gate = CompletableDeferred()
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("1")), null))
        viewModel.loadMoreIfNeeded(viewModel.notifications.last())
        viewModel.markAllRead()
        repository.gate!!.complete(Unit)

        assertTrue(viewModel.notifications.all { it.isRead })
    }

    @Test fun `a page that failed to load can be tried again`() {
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("2")), "2"))
        repository.pages += Result.failure(Exception("offline"))
        repository.pages += Result.success(InboxNotificationPage(listOf(notification("1")), null))
        val viewModel = viewModel()
        viewModel.load()

        viewModel.loadMoreIfNeeded(viewModel.notifications.last())
        assertTrue(viewModel.loadMoreFailed)

        viewModel.retryLoadMore()
        assertFalse(viewModel.loadMoreFailed)
        assertEquals(listOf(null, "2", "2"), repository.requestedCursors)
        assertEquals(listOf("2", "1"), viewModel.notifications.map { it.id })
    }

    @Test fun `notifications are grouped by day, newest first`() {
        val now = Date(1_765_000_000_000)
        val day = 24L * 60 * 60 * 1000
        val groups = NotificationSection.group(
            listOf(
                notification("a", createdAt = now),
                notification("b", createdAt = Date(now.time - day)),
                notification("c", createdAt = Date(now.time - 3 * day)),
                notification("d", createdAt = Date(now.time - 30 * day)),
            ),
            now = now,
            zone = ZoneOffset.UTC,
        )
        assertEquals(
            listOf(NotificationSection.TODAY, NotificationSection.YESTERDAY, NotificationSection.THIS_WEEK, NotificationSection.EARLIER),
            groups.map { it.first }
        )
    }
}
