@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package org.sparcs.soap.app.features.campusMap.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.CampusMenu
import org.sparcs.soap.app.features.campusMap.components.priceText
import org.sparcs.soap.app.shared.views.contentViews.SegmentedSection

@Composable
internal fun CampusMenuSection(menu: CampusMenu) {
    var selection by rememberSaveable(menu.placeId) { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(if (menu.cafeteria) R.string.campus_today_menu else R.string.campus_menu),
            style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(menu.sections) { index, section ->
                FilterChip(selection == index, onClick = { selection = index }, label = { Text(section.title) })
            }
        }
        menu.sections.getOrNull(selection)?.let { section ->
            section.serving?.let { Text(it, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp)) }
            SegmentedSection(section.title, section.items.size) { index ->
                val item = section.items[index]
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall)
                        item.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        item.calories?.let { Text("$it kcal", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (item.popular) Text(stringResource(R.string.campus_popular), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    Text(priceText(item.price), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}
