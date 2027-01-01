package org.sparcs.soap.app.features.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.util.withJson
import com.mikepenz.aboutlibraries.entity.Library
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.sparcs.soap.app.features.settings.components.SettingsNavigationItem
import org.sparcs.soap.app.features.settings.components.SettingsSegmentRow
import org.sparcs.soap.R
import org.sparcs.soap.app.features.settings.components.SettingsViewNavigationBar
import org.sparcs.soap.app.shared.extensions.hideTopBarOnScroll

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OpenSourceLicensesView(onBack: () -> Unit) {
    val context = LocalContext.current
    val libraries by produceState<List<Library>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            Libs.Builder().withJson(context, R.raw.aboutlibraries).build().libraries.sortedBy { it.name.lowercase() }
        }
    }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.hideTopBarOnScroll(scrollBehavior),
        topBar = {
            SettingsViewNavigationBar(
                title = stringResource(R.string.open_source_licenses),
                onDismiss = onBack,
                flexible = true,
                scrollBehavior = scrollBehavior,
                containerColor = MaterialTheme.colorScheme.surface,
            )
        }
    ) { padding ->
        val entries = libraries
        if (entries == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
                itemsIndexed(entries, key = { _, library -> library.uniqueId }) { index, library ->
                    SettingsSegmentRow(index, entries.size) {
                        SettingsNavigationItem(
                            text = library.name,
                            supportingText = (listOfNotNull(library.artifactVersion) + library.licenses.map { it.name })
                                .joinToString(" · "),
                            onClick = { selectedId = library.uniqueId },
                        )
                    }
                }
            }
        }
    }

    libraries?.firstOrNull { it.uniqueId == selectedId }?.let { library ->
        val uriHandler = LocalUriHandler.current
        AlertDialog(
            onDismissRequest = { selectedId = null },
            title = { Text(library.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(library.artifactId, style = MaterialTheme.typography.labelMedium)
                    if (library.licenses.isEmpty()) Text(stringResource(R.string.license_metadata_unavailable))
                    for (license in library.licenses) {
                        Text(license.name, style = MaterialTheme.typography.titleMedium)
                        license.licenseContent?.takeIf { it.isNotBlank() }?.let { Text(it) }
                        license.url?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { url ->
                            TextButton(onClick = { uriHandler.openUri(url) }) { Text(url) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedId = null }) { Text(stringResource(R.string.done)) }
            },
        )
    }
}
