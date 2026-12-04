package org.sparcs.soap.app.features.notifications

import androidx.annotation.StringRes
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.models.notification.InboxNotification
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date

/** When notifications arrived, for the headings that split the list. */
enum class NotificationSection(@param:StringRes val title: Int) {
    TODAY(R.string.inbox_today),
    YESTERDAY(R.string.inbox_yesterday),
    /** The six days before yesterday. */
    THIS_WEEK(R.string.inbox_this_week),
    EARLIER(R.string.inbox_earlier);

    companion object {
        fun of(date: Date, now: Date, zone: ZoneId = ZoneId.systemDefault()): NotificationSection {
            val day = date.toInstant().atZone(zone).toLocalDate()
            val today = now.toInstant().atZone(zone).toLocalDate()
            return when (ChronoUnit.DAYS.between(day, today)) {
                in Long.MIN_VALUE..0L -> TODAY
                1L -> YESTERDAY
                in 2L..7L -> THIS_WEEK
                else -> EARLIER
            }
        }

        /** [notifications], newest first, split into their sections in order. Empty sections are left out. */
        fun group(
            notifications: List<InboxNotification>,
            now: Date = Date(),
            zone: ZoneId = ZoneId.systemDefault(),
        ): List<Pair<NotificationSection, List<InboxNotification>>> {
            val groups = mutableListOf<Pair<NotificationSection, MutableList<InboxNotification>>>()
            for (notification in notifications) {
                val section = of(notification.createdAt, now, zone)
                if (groups.lastOrNull()?.first == section) {
                    groups.last().second += notification
                } else {
                    groups += section to mutableListOf(notification)
                }
            }
            return groups
        }
    }
}
