package org.sparcs.soap.app.features.friends

import android.net.Uri
import androidx.navigation.NavController
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.features.navigationBar.Channel

/**
 * Set on the friends list's back stack entry when a friend's timetable changed something it shows,
 * such as a favourite, so the list reloads when the user comes back to it.
 */
const val FRIENDS_CHANGED = "friendsChanged"

/** Opens [friend]'s timetable at [term], or at their newest semester when it's `null`. */
fun NavController.navigateToFriendTimetable(friend: Friend, term: FriendTimetableTerm? = null) {
    val route = buildString {
        append("${Channel.FriendTimetable.name}/${friend.id}?name=${Uri.encode(friend.name)}&favorite=${friend.isFavorite}")
        friend.hasScheduleNow?.let { append("&inClass=${if (it) 1 else 0}") }
        term?.let { append("&year=${it.year}&semester=${it.semester.intValue}") }
    }
    navigate(route)
}
