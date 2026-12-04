@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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

@Composable
internal fun CampusMenuSection(menu: CampusMenu) {
    val hour = java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Seoul")).hour
    val meal = when (hour) { in 0..9 -> "아침"; in 10..14 -> "점심"; else -> "저녁" }
    var selection by rememberSaveable(menu.placeId) {
        mutableIntStateOf(menu.sections.indexOfFirst { it.title == meal }.coerceAtLeast(0))
    }
    var expanded by rememberSaveable(menu.placeId) { mutableStateOf(false) }
    CampusDetailSection(stringResource(if (menu.cafeteria) R.string.campus_today_menu else R.string.campus_menu), contained = false) {
        Text(stringResource(R.string.campus_menu_sample), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
        if (menu.cafeteria && menu.sections.size > 1) Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            menu.sections.forEachIndexed { index, section ->
                ToggleButton(
                    checked = selection == index,
                    onCheckedChange = { selection = index },
                    shapes = when {
                        index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        index == menu.sections.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                ) { Text(section.title) }
            }
        }
        val sections = when {
            menu.cafeteria -> listOfNotNull(menu.sections.getOrNull(selection))
            expanded -> menu.sections
            else -> {
                val items = menu.sections.flatMap { it.items }
                listOf(org.sparcs.soap.app.features.campusMap.CampusMenuSection(stringResource(R.string.campus_popular),
                    items = items.filter { it.popular }.ifEmpty { items.take(3) }))
            }
        }
        sections.forEach { section ->
            if (!menu.cafeteria || menu.sections.size == 1) Text(section.title, style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 8.dp))
            section.serving?.let { Text(it, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp)) }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                section.items.forEachIndexed { index, item ->
                    Surface(shape = ListItemDefaults.segmentedShapes(index, section.items.size).shape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                item.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                item.calories?.let { Text("$it kcal", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                if (item.popular) Text(stringResource(R.string.campus_popular), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            Text(priceText(item.price), style = MaterialTheme.typography.labelLargeEmphasized,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
        if (!menu.cafeteria) TextButton(onClick = { expanded = !expanded }) {
            Text(stringResource(if (expanded) R.string.campus_less else R.string.campus_full_menu))
        }
    }
}
