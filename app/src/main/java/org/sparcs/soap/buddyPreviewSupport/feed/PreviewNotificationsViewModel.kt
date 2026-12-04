package org.sparcs.soap.buddyPreviewSupport.feed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.notification.InboxNotification
import org.sparcs.soap.app.domain.models.notification.InboxNotification.Destination
import org.sparcs.soap.app.domain.models.notification.InboxNotification.Kind
import org.sparcs.soap.app.features.notifications.NotificationsViewModel
import org.sparcs.soap.app.features.notifications.NotificationsViewModelProtocol
import java.util.Date

class PreviewNotificationsViewModel(
    notifications: List<InboxNotification> = InboxNotification.previewSamples(),
    override val state: NotificationsViewModel.ViewState = NotificationsViewModel.ViewState.Loaded,
) : NotificationsViewModelProtocol {
    override var notifications: List<InboxNotification> by mutableStateOf(notifications)
        private set
    override val isRefreshing: Boolean = false
    override val isLoadingMore: Boolean = false
    override val loadMoreFailed: Boolean = false
    override val hasUnread: Boolean get() = notifications.any { !it.isRead }
    override var alertState: AlertState? = null
    override var isAlertPresented: Boolean = false

    override fun load() {}
    override fun refresh() {}
    override fun loadMoreIfNeeded(notification: InboxNotification) {}
    override fun retryLoadMore() {}
    override fun open(notification: InboxNotification): Destination? {
        markRead(notification)
        return null
    }
    override fun markRead(notification: InboxNotification) {
        notifications = notifications.map { if (it.id == notification.id) it.copy(isRead = true) else it }
    }
    override fun markAllRead() {
        notifications = notifications.map { it.copy(isRead = true) }
    }
}

/** Feed and Ara comments and replies from the last week, some unread, for previews. */
fun InboxNotification.Companion.previewSamples(now: Date = Date()): List<InboxNotification> {
    fun ago(minutes: Long) = Date(now.time - minutes * 60_000)
    fun sample(
        id: String, kind: Kind, postTitle: String, body: String, minutes: Long, isRead: Boolean,
    ) = InboxNotification(
        id = id, kind = kind, title = null, body = body, postTitle = postTitle,
        destination = if (kind.isAra) Destination.AraPost(id.length) else Destination.FeedPost(id, null),
        isRead = isRead, createdAt = ago(minutes),
    )
    return listOf(
        sample("1", Kind.AraReply("Taxi Lover"), "아침 셔틀이 정류장을 그냥 지나쳤어요",
            "I had the same problem with the shuttle this morning. It left the main gate five minutes early!", 2, false),
        sample("2", Kind.FeedComment("Mina"), "Sunset from the duck pond tonight 🌅",
            "Where was this taken? It looks amazing 😍", 18, false),
        sample("3", Kind.AraComment(null), "중간고사 기출 공유합니다", "Thanks for sharing.", 60, false),
        sample("4", Kind.FeedReply("Jun"), "The library is open 24/7 from next week!",
            "Agreed. The new library hours are so much better for exam season, especially the 24-hour reading room.", 300, true),
        sample("5", Kind.AraComment("넙죽이"), "세탁실 이용 시간 질문", "기숙사 세탁기 고장 신고는 어디로 하나요?", 60 * 26, false),
        sample("6", Kind.FeedComment(null), "Badminton at the sports complex tonight?", "Count me in!", 60 * 28, true),
        sample("7", Kind.AraReply(null), "익명 게시판 질문 있습니다", "Same here.", 60 * 24 * 3, true),
        sample("8", Kind.FeedReply("Hana"), "Lost AirPods near the E3 building", "Found them! They're at the info desk.", 60 * 24 * 10, true),
    )
}
