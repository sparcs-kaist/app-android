package org.sparcs.soap.notificationTests

import android.app.Application
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.sparcs.soap.app.domain.enums.DeepLink
import org.sparcs.soap.app.domain.helpers.NotificationCategory
import org.sparcs.soap.app.domain.models.notification.InboxNotification
import org.sparcs.soap.app.domain.models.notification.InboxNotification.Destination
import org.sparcs.soap.app.domain.models.notification.InboxNotification.Kind
import org.sparcs.soap.app.domain.repositories.parseDate
import org.sparcs.soap.app.domain.repositories.toModel
import org.sparcs.soap.app.networking.retrofitAPI.InboxNotificationDTO

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class InboxNotificationTest {

    @Test fun `Ara comments and replies are two categories`() {
        assertEquals(NotificationCategory.ARA_COMMENT, NotificationCategory.fromRawValue("ara_comment"))
        assertEquals(NotificationCategory.ARA_REPLY, NotificationCategory.fromRawValue("ara_reply"))
        assertNull(NotificationCategory.fromRawValue("ara"))
    }

    @Test fun `an Ara push opens its post`() {
        val data = mapOf("category" to "ara_reply", "article_id" to "42", "comment_id" to "7", "inbox_id" to "n1")
        assertEquals(DeepLink.AraPost(42), DeepLink.fromNotificationData(data))
    }

    @Test fun `an Ara push tapped in the background opens its post from the intent's extras`() {
        val intent = Intent().apply {
            putExtra("category", "ara_comment")
            putExtra("article_id", "42")
        }
        assertEquals(DeepLink.AraPost(42), DeepLink.fromIntent(intent))
    }

    @Test fun `a Feed push still opens its post`() {
        val data = mapOf("category" to "feed_comment", "post_id" to "p1", "comment_id" to "c1")
        assertEquals(DeepLink.FeedPost("p1", "c1"), DeepLink.fromNotificationData(data))
    }

    @Test fun `an entry in the list knows its kind, commenter, post and destination`() {
        val ara = InboxNotificationDTO(
            id = "1", category = "ara_reply", title = "Shuttle times?", body = "Only on Saturdays.",
            subtitleLocArgs = listOf("Bob"),
            data = mapOf("article_id" to "42", "article_title" to "Shuttle times?"),
            isRead = false, createdAt = "2026-12-04T06:00:00.123456Z",
        ).toModel()
        assertEquals(Kind.AraReply("Bob"), ara.kind)
        assertEquals(Destination.AraPost(42), ara.destination)
        assertEquals("Shuttle times?", ara.postTitle)

        val feed = InboxNotificationDTO(
            id = "2", category = "feed_comment", title = "Sunset", body = "Wow",
            subtitleLocArgs = emptyList(),
            data = mapOf("post_id" to "p1", "comment_id" to "c1", "post_preview" to "Sunset\nfrom the pond"),
            isRead = true, createdAt = "2026-12-04T06:00:00Z",
        ).toModel()
        assertEquals(Kind.FeedComment(null), feed.kind)
        assertEquals(Destination.FeedPost("p1", "c1"), feed.destination)
        assertEquals("Sunset from the pond", feed.postTitle)
    }

    @Test fun `unknown kinds are kept, and lead nowhere`() {
        val other = InboxNotificationDTO(
            id = "3", category = "something_new", title = "Hello", body = null,
            subtitleLocArgs = null, data = null, isRead = false, createdAt = "2026-12-04T06:00:00Z",
        ).toModel()
        assertEquals(Kind.Other, other.kind)
        assertNull(other.destination)
    }

    @Test fun `microseconds are read as microseconds, not milliseconds`() {
        assertEquals(
            parseDate("2026-12-04T06:00:00Z").time + 123,
            parseDate("2026-12-04T06:00:00.123456Z").time
        )
        assertEquals(parseDate("2026-12-04T06:00:00Z"), parseDate("2026-12-04T15:00:00+09:00"))
    }
}
