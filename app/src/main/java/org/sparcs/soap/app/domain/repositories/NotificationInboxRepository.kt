package org.sparcs.soap.app.domain.repositories

import org.sparcs.soap.app.domain.models.notification.InboxNotification
import org.sparcs.soap.app.domain.models.notification.InboxNotificationPage
import org.sparcs.soap.app.networking.retrofitAPI.InboxNotificationDTO
import org.sparcs.soap.app.networking.retrofitAPI.NotificationInboxApi
import org.sparcs.soap.app.shared.extensions.toDate
import java.time.OffsetDateTime
import java.util.Date
import javax.inject.Inject

interface NotificationInboxRepositoryProtocol {
    /** Newest first. [cursor] is the previous page's `nextCursor`, or null for the first page. */
    suspend fun fetchNotifications(cursor: String?, limit: Int): InboxNotificationPage
    suspend fun fetchUnreadCount(): Int
    suspend fun markRead(id: String)
    suspend fun markAllRead()
}

class NotificationInboxRepository @Inject constructor(
    private val api: NotificationInboxApi,
) : NotificationInboxRepositoryProtocol {

    override suspend fun fetchNotifications(cursor: String?, limit: Int): InboxNotificationPage {
        val response = api.fetchNotifications(cursor, limit)
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw Exception("Failed to load notifications: ${response.code()}")
        }
        return InboxNotificationPage(body.items.map { it.toModel() }, body.nextCursor)
    }

    override suspend fun fetchUnreadCount(): Int {
        val response = api.fetchUnreadCount()
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw Exception("Failed to load the unread notification count: ${response.code()}")
        }
        return body.count
    }

    override suspend fun markRead(id: String) {
        val response = api.markRead(id)
        if (!response.isSuccessful) throw Exception("Failed to mark a notification read: ${response.code()}")
    }

    override suspend fun markAllRead() {
        val response = api.markAllRead()
        if (!response.isSuccessful) throw Exception("Failed to mark notifications read: ${response.code()}")
    }
}

internal fun InboxNotificationDTO.toModel(): InboxNotification {
    val data = data.orEmpty()
    return InboxNotification(
        id = id,
        kind = InboxNotification.Kind.from(category, subtitleLocArgs.orEmpty()),
        title = title,
        body = body,
        postTitle = InboxNotification.postTitle(data),
        destination = InboxNotification.Destination.from(category, data),
        isRead = isRead,
        createdAt = parseDate(createdAt),
    )
}

/** The backend sends microseconds, which `toDate`'s `SSS` would read as milliseconds. */
internal fun parseDate(value: String): Date =
    runCatching { Date.from(OffsetDateTime.parse(value).toInstant()) }.getOrNull()
        ?: value.toDate()
        ?: Date()
