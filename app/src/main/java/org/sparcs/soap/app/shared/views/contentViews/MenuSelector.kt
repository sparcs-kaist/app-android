package org.sparcs.soap.app.shared.views.contentViews

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A top bar selector, like iOS's toolbar menu: the current choice in semibold followed by an
 * up/down chevron, opening [menu] below it. While [isLoading] a spinner takes the chevron's place
 * at the same size, so the selector keeps its width. Reads as "[label], [value]" to TalkBack.
 * The selector is at least as wide as the widest of [reservedValues], so it doesn't change width
 * when [value] does, say from a placeholder to the loaded choice.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MenuSelector(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    reservedValues: List<String> = emptyList(),
    menu: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        FilledTonalButton(
            onClick = { expanded = true },
            enabled = enabled,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = "$label, $value"
                role = Role.Button
                if (enabled) {
                    onClick { expanded = true; true }
                } else {
                    disabled()
                }
            },
        ) {
            Box {
                // Invisible, only to take up the room.
                reservedValues.forEach {
                    Text(it, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.alpha(0f))
                }
                Text(value, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(ChevronSize), contentAlignment = Alignment.Center) {
                if (isLoading) {
                    LoadingIndicator(Modifier.size(ChevronSize))
                } else {
                    Icon(Icons.Rounded.UnfoldMore, contentDescription = null, modifier = Modifier.size(ChevronSize))
                }
            }
        }
        ExpressiveMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            menu { expanded = false }
        }
    }
}

private val ChevronSize = 20.dp
