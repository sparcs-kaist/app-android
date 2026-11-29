package org.sparcs.soap.app.features.friends.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.sparcs.soap.app.theme.ui.Theme
import java.util.Locale

/**
 * There are no profile photos, so each person gets their initials over a gradient picked from
 * their name, as on iOS. The pick is stable across launches and matches iOS, so the same person
 * keeps the same colours everywhere.
 */
@Composable
fun InitialsAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    /** Hidden under a spinner or checkmark so the two don't overlap. */
    showsInitials: Boolean = true,
) {
    val initialsAlpha by animateFloatAsState(if (showsInitials) 1f else 0f, label = "InitialsAlpha")
    val initials = remember(name) { initials(name) }
    val gradient = remember(name) { Brush.linearGradient(avatarPalettes[avatarPaletteIndex(name)]) }
    val fontSize = with(LocalDensity.current) { (size * 0.36f).toSp() }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        // Top left to bottom right, softened as on iOS.
        Box(
            Modifier
                .matchParentSize()
                .alpha(0.7f)
                .background(gradient, CircleShape)
        )
        Text(
            text = initials,
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.alpha(initialsAlpha),
            style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.SemiBold)
        )
    }
}

/**
 * "김수진" → "수진" (given name, as Korean speakers usually address friends),
 * "Minho Lee" → "ML", "Haeun" → "H".
 */
internal fun initials(name: String): String {
    val trimmed = name.trim()
    val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }

    if (words.size >= 2) {
        return words.take(2).joinToString("") { it.firstGrapheme() }.uppercase(Locale.ROOT)
    }
    if (trimmed.any { it in '가'..'힣' } && trimmed.length >= 3) {
        return trimmed.drop(1)
    }
    return trimmed.firstGrapheme().uppercase(Locale.ROOT).ifEmpty { "?" }
}

private fun String.firstGrapheme(): String =
    if (isEmpty()) "" else substring(0, Character.charCount(codePointAt(0)))

/**
 * Sixteen pairs, as on iOS, so friends share a colour less often: with four friends there's about
 * a one in three chance two match, against nearly three in four with six.
 */
internal val avatarPalettes: List<List<Color>> = listOf(
    listOf(rgb(0.93f, 0.33f, 0.56f), rgb(0.55f, 0.27f, 0.93f)), // pink → purple
    listOf(rgb(0.26f, 0.52f, 0.96f), rgb(0.36f, 0.85f, 0.93f)), // blue → cyan
    listOf(rgb(0.98f, 0.60f, 0.26f), rgb(0.93f, 0.30f, 0.40f)), // orange → red
    listOf(rgb(0.30f, 0.80f, 0.56f), rgb(0.20f, 0.55f, 0.85f)), // green → blue
    listOf(rgb(0.62f, 0.40f, 0.98f), rgb(0.30f, 0.35f, 0.90f)), // violet → indigo
    listOf(rgb(0.96f, 0.45f, 0.75f), rgb(0.99f, 0.72f, 0.40f)), // pink → peach
    listOf(rgb(0.18f, 0.75f, 0.75f), rgb(0.20f, 0.62f, 0.45f)), // teal → emerald
    listOf(rgb(0.99f, 0.80f, 0.30f), rgb(0.97f, 0.52f, 0.22f)), // sunflower → orange
    listOf(rgb(0.40f, 0.75f, 0.98f), rgb(0.35f, 0.40f, 0.92f)), // sky → indigo
    listOf(rgb(0.99f, 0.50f, 0.45f), rgb(0.85f, 0.25f, 0.65f)), // coral → magenta
    listOf(rgb(0.62f, 0.85f, 0.35f), rgb(0.18f, 0.68f, 0.62f)), // lime → teal
    listOf(rgb(0.72f, 0.60f, 0.98f), rgb(0.95f, 0.50f, 0.70f)), // lavender → pink
    listOf(rgb(0.88f, 0.22f, 0.35f), rgb(0.98f, 0.55f, 0.30f)), // crimson → orange
    listOf(rgb(0.15f, 0.60f, 0.80f), rgb(0.18f, 0.30f, 0.65f)), // ocean → navy
    listOf(rgb(0.40f, 0.88f, 0.70f), rgb(0.35f, 0.65f, 0.95f)), // mint → sky
    listOf(rgb(0.55f, 0.25f, 0.60f), rgb(0.92f, 0.42f, 0.55f)), // plum → rose
)

private fun rgb(red: Float, green: Float, blue: Float) = Color(red, green, blue)

/**
 * Which of [avatarPalettes] a name gets: the sum of its code points, as iOS sums unicode scalars,
 * so a person has the same colours on both. `hashCode` isn't guaranteed stable across versions.
 */
internal fun avatarPaletteIndex(name: String): Int =
    Math.floorMod(name.codePoints().asLongStream().sum(), avatarPalettes.size.toLong()).toInt()

@Preview(showBackground = true)
@Composable
private fun InitialsAvatarPreview() {
    Theme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InitialsAvatar(name = "김수진", size = 72.dp)
            InitialsAvatar(name = "Minho Lee", size = 72.dp)
            InitialsAvatar(name = "Haeun", size = 72.dp)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AvatarPalettesPreview() {
    Theme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            avatarPalettes.indices.forEach { index ->
                // A name whose code points sum to [index].
                InitialsAvatar(name = Char(index + 16 * 4).toString(), size = 20.dp)
            }
        }
    }
}
