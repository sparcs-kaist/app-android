package org.sparcs.soap.app.features.friends

import android.net.Uri
import androidx.navigation.NavController
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.features.navigationBar.Channel

/** Opens [friend]'s timetable at [term], or at their newest semester when it's `null`. */
fun NavController.navigateToFriendTimetable(friend: Friend, term: FriendTimetableTerm? = null) {
    val route = buildString {
        append("${Channel.FriendTimetable.name}/${friend.id}?name=${Uri.encode(friend.name)}")
        term?.let { append("&year=${it.year}&semester=${it.semester.intValue}") }
    }
    navigate(route)
}
