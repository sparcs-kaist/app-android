package org.sparcs.soap.app.features.feed.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import org.sparcs.soap.R
import org.sparcs.soap.app.shared.views.contentViews.ExpressiveMenu
import org.sparcs.soap.app.shared.views.contentViews.MenuGroup
import org.sparcs.soap.app.shared.views.contentViews.menuItemShape
import org.sparcs.soap.app.theme.ui.Theme

@Composable
fun FeedViewDropDownMenu(
    unreadNotificationCount: Int = 0,
    onClickNotifications: () -> Unit = {},
    onClickSettings: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val unreadDescription = pluralStringResource(
        R.plurals.inbox_unread_count, unreadNotificationCount, unreadNotificationCount
    )

    IconButton(onClick = { expanded = !expanded }, shapes = IconButtonDefaults.shapes()) {
        // Unread notifications are inside the menu, so the menu shows that there are some.
        BadgedBox(
            badge = {
                if (unreadNotificationCount > 0) Badge { Text(unreadNotificationCount.badgeText()) }
            }
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = if (unreadNotificationCount > 0) {
                    stringResource(R.string.more) + ", " + unreadDescription
                } else {
                    stringResource(R.string.more)
                }
            )
        }
    }

    ExpressiveMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false }
    ) {
        MenuGroup(index = 0, count = 1) {
            DropDownItems(
                text = stringResource(R.string.inbox_title),
                icon = Icons.Rounded.Notifications,
                index = 0,
                count = 2,
                supportingText = unreadDescription.takeIf { unreadNotificationCount > 0 },
            ) {
                expanded = false
                onClickNotifications()
            }

            DropDownItems(
                text = stringResource(R.string.settings),
                icon = Icons.Rounded.Settings,
                index = 1,
                count = 2,
            ) {
                expanded = false
                onClickSettings()
            }
        }
    }
}

@Composable
private fun DropDownItems(
    text: String,
    icon: ImageVector,
    index: Int = 0,
    count: Int = 1,
    supportingText: String? = null,
    color: Color = MaterialTheme.colorScheme.onBackground,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Column {
                Text(
                    text = text,
                    color = color
                )
                // Menu rows don't draw badges, so the count is the row's second line.
                supportingText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        onClick = { onClick() },
        shape = menuItemShape(index, count),
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = color
            )
        }
    )
}

@Composable
@Preview
private fun Preview() {
    Theme {
        Box(Modifier.fillMaxSize()) {
            Button(
                onClick = {},
                shapes = ButtonDefaults.shapes()
            ) {
                FeedViewDropDownMenu(unreadNotificationCount = 3) {}
            }
        }
    }
}
/** Large counts are shortened, as on the Taxi tab. */
private fun Int.badgeText(): String = if (this > 99) "99+" else toString()
