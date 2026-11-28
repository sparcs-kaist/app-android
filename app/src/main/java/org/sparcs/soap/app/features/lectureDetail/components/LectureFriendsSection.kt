package org.sparcs.soap.app.features.lectureDetail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.sparcs.soap.app.features.friends.FavoriteColor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.LectureFriends
import org.sparcs.soap.app.features.friends.components.InitialsAvatar
import org.sparcs.soap.app.theme.ui.Theme

/**
 * The Friends section of a lecture's details: friends taking this class, and friends who took
 * the course in another semester. Each opens that friend's timetable at that semester.
 *
 * [edgeInset] is the screen's own side padding. The chips scroll through it to the screen's
 * edge rather than being cut off where the padding begins, and still start aligned with the
 * text above them.
 */
@Composable
fun LectureFriendsSection(
    friends: LectureFriends,
    onFriendSelected: (LectureFriends.Entry) -> Unit,
    modifier: Modifier = Modifier,
    edgeInset: Dp = 16.dp,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DetailSectionHeader(title = stringResource(R.string.friends_title))
        if (friends.sameLecture.isNotEmpty()) {
            FriendGroup(stringResource(R.string.lecture_friends_same_lecture), friends.sameLecture, showsTerm = false, edgeInset, onFriendSelected)
        }
        if (friends.sameCourse.isNotEmpty()) {
            FriendGroup(stringResource(R.string.lecture_friends_same_course), friends.sameCourse, showsTerm = true, edgeInset, onFriendSelected)
        }
    }
}

@Composable
private fun FriendGroup(
    title: String,
    entries: List<LectureFriends.Entry>,
    showsTerm: Boolean,
    edgeInset: Dp,
    onFriendSelected: (LectureFriends.Entry) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .bleed(edgeInset)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = edgeInset),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            entries.forEach { entry ->
                FriendChip(entry, showsTerm, onClick = { onFriendSelected(entry) })
            }
        }
    }
}

/**
 * A pill concentric with the avatar it holds: the avatar sits the same inset from the top,
 * bottom and start, so the pill's end is the avatar's circle grown by it.
 */
@Composable
private fun FriendChip(entry: LectureFriends.Entry, showsTerm: Boolean, onClick: () -> Unit) {
    val openLabel = stringResource(R.string.lecture_friends_open_timetable)
    Surface(
        shape = CircleShape,
        // The screen's other cards' color, so the chips sit with the information above.
        color = CardDefaults.cardColors().containerColor,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                InitialsAvatar(name = entry.friend.name, size = AVATAR_SIZE)
                // Where the friends list puts its in-class dot.
                if (entry.friend.isFavorite) FavoriteBadge(Modifier.align(Alignment.BottomEnd))
            }
            // Fixed, so two lines of text can't grow the pill past the avatar.
            Column(modifier = Modifier.height(AVATAR_SIZE), verticalArrangement = Arrangement.Center) {
                Text(
                    entry.friend.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showsTerm) {
                    Text(
                        "${entry.term.year} ${stringResource(entry.term.semester.rawValue)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** A white star on yellow, set apart from the avatar by a ring of the chip's own colour. */
@Composable
private fun FavoriteBadge(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.friends_favorite_badge)
    Box(
        modifier = modifier
            .size(14.dp)
            .border(1.5.dp, CardDefaults.cardColors().containerColor, CircleShape)
            .padding(1.5.dp)
            .background(FavoriteColor, CircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(8.dp))
    }
}

private val AVATAR_SIZE = 36.dp

/** Grows the content [horizontal] past both sides of its parent, into the parent's padding. */
private fun Modifier.bleed(horizontal: Dp) = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val extra = horizontal.roundToPx()
    val width = constraints.maxWidth + extra * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

@Preview(showBackground = true)
@Composable
private fun Preview() {
    Theme {
        LectureFriendsSection(
            friends = LectureFriends(
                sameLecture = listOf(
                    LectureFriends.Entry(Friend(1, "Sujin Park", isFavorite = true, hasScheduleNow = false), FriendTimetableTerm(2026, SemesterType.AUTUMN)),
                    LectureFriends.Entry(Friend(2, "Minho Lee", isFavorite = false, hasScheduleNow = false), FriendTimetableTerm(2026, SemesterType.AUTUMN)),
                ),
                sameCourse = listOf(
                    LectureFriends.Entry(Friend(3, "Ari Kim", isFavorite = false, hasScheduleNow = false), FriendTimetableTerm(2025, SemesterType.AUTUMN)),
                ),
            ),
            onFriendSelected = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
