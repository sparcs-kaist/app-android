package org.sparcs.soap.app.domain.models.notification

import org.sparcs.soap.app.domain.helpers.NotificationCategory
import java.util.Date

/**
 * A notification in the list on the Feed tab: comments and replies on your Feed and Ara posts.
 * Buddy's backend keeps them whether or not their push reached this device. Taxi's are left out,
 * as its chats show them.
 */
data class InboxNotification(
    val id: String,
    val kind: Kind,
    /** The server's title, for kinds the app can't word itself. */
    val title: String?,
    /** The comment or reply. */
    val body: String?,
    /** The post it's on: an Ara post's title, or the start of a Feed post, which has none. */
    val postTitle: String?,
    val destination: Destination?,
    val isRead: Boolean,
    val createdAt: Date,
) {
    sealed interface Kind {
        /** Someone commented on your Feed post. [name] is null for an anonymous comment. */
        data class FeedComment(val name: String?) : Kind
        /** Someone replied to your Feed comment. [name] is null for an anonymous reply. */
        data class FeedReply(val name: String?) : Kind
        /** Someone commented on your Ara post. [name] is null on anonymous boards. */
        data class AraComment(val name: String?) : Kind
        /** Someone replied to your Ara comment. [name] is null on anonymous boards. */
        data class AraReply(val name: String?) : Kind
        /** A kind this version of the app doesn't know, shown with the server's own text. */
        data object Other : Kind

        val isAra: Boolean get() = this is AraComment || this is AraReply

        companion object {
            /** The commenter's name is the subtitle's only argument, left out when anonymous. */
            fun from(category: String, subtitleLocArgs: List<String>): Kind {
                val name = subtitleLocArgs.firstOrNull()?.takeIf { it.isNotBlank() }
                return when (NotificationCategory.fromRawValue(category)) {
                    NotificationCategory.FEED_COMMENT -> FeedComment(name)
                    NotificationCategory.FEED_REPLY -> FeedReply(name)
                    NotificationCategory.ARA_COMMENT -> AraComment(name)
                    NotificationCategory.ARA_REPLY -> AraReply(name)
                    else -> Other
                }
            }
        }
    }

    /** What a notification opens. */
    sealed interface Destination {
        data class FeedPost(val id: String, val commentId: String?) : Destination
        data class AraPost(val id: Int) : Destination

        companion object {
            /**
             * Where a Feed or Ara notification leads, from the category and data its push and its
             * entry in the list both carry. Null for any other notification, such as Taxi's.
             */
            fun from(category: String?, data: Map<String, String>): Destination? =
                when (category?.let(NotificationCategory::fromRawValue)) {
                    NotificationCategory.FEED_COMMENT, NotificationCategory.FEED_REPLY ->
                        data["post_id"]?.takeIf { it.isNotBlank() }
                            ?.let { FeedPost(it, data["comment_id"]?.takeIf(String::isNotBlank)) }
                    NotificationCategory.ARA_COMMENT, NotificationCategory.ARA_REPLY ->
                        data["article_id"]?.toIntOrNull()?.let(::AraPost)
                    else -> null
                }
        }
    }

    companion object {
        /**
         * The post's title from a notification's data, as Ara (`article_title`) and the Feed
         * (`post_preview`) send it, on one line. Null when it's missing or blank.
         */
        fun postTitle(data: Map<String, String>): String? =
            (data["article_title"] ?: data["post_preview"])
                ?.trim()
                ?.replace(Regex("\\s*\\n\\s*"), " ")
                ?.takeIf { it.isNotBlank() }
    }
}

data class InboxNotificationPage(val items: List<InboxNotification>, val nextCursor: String?) {
    val hasNext: Boolean get() = nextCursor != null
}
