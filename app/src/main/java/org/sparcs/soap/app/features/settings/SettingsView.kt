package org.sparcs.soap.app.features.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.google.firebase.crashlytics.FirebaseCrashlytics
import org.sparcs.soap.BuildConfig
import org.sparcs.soap.R
import org.sparcs.soap.app.ChannelManager
import org.sparcs.soap.app.domain.helpers.BoardSeenPostsStore
import org.sparcs.soap.app.domain.helpers.BoardSeenPostsStoreProtocol
import org.sparcs.soap.app.domain.helpers.Constants
import org.sparcs.soap.app.features.navigationBar.Channel
import org.sparcs.soap.app.features.settings.components.RowElementView
import org.sparcs.soap.app.features.settings.components.SettingsGroup
import org.sparcs.soap.app.features.settings.components.SettingsGroupScope
import org.sparcs.soap.app.features.settings.components.SettingsNavigationItem
import org.sparcs.soap.app.features.settings.components.SettingsSectionHeader
import org.sparcs.soap.app.features.settings.components.SettingsSwitchItem
import org.sparcs.soap.app.features.settings.components.SettingsViewNavigationBar
import org.sparcs.soap.app.shared.extensions.analyticsScreen
import org.sparcs.soap.app.shared.extensions.hideTopBarOnScroll
import org.sparcs.soap.app.shared.extensions.onlyBottom
import org.sparcs.soap.app.shared.extensions.plus
import org.sparcs.soap.app.shared.extensions.toggle
import androidx.compose.material3.TopAppBarDefaults
import org.sparcs.soap.app.shared.extensions.withoutBottom
import org.sparcs.soap.app.shared.tips.LocalTipStore
import org.sparcs.soap.app.shared.tips.TipStore
import org.sparcs.soap.app.shared.viewModelMocks.MockSettingsViewModel
import org.sparcs.soap.app.shared.views.contentViews.GlobalAlertDialog
import org.sparcs.soap.app.theme.ui.Theme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsView(
    navController: NavController,
    settingsViewModel: SettingsViewModelProtocol = hiltViewModel<SettingsViewModel>(),
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val isPreview = LocalInspectionMode.current
    val haptic = LocalHapticFeedback.current

    var isCrashlyticsEnabled by remember {
        mutableStateOf(if (!isPreview) FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled else false)
    }
    var debugExpanded by rememberSaveable { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isCrashlyticsEnabled) {
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = isCrashlyticsEnabled
    }

    val topBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            SettingsViewNavigationBar(
                title = stringResource(R.string.settings),
                onDismiss = { navController.popBackStack() },
                scrollBehavior = topBarScrollBehavior,
                flexible = true,
                containerColor = MaterialTheme.colorScheme.surface
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .hideTopBarOnScroll(topBarScrollBehavior)
            .analyticsScreen("Settings")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.withoutBottom()),
            contentAlignment = Alignment.TopCenter
        ) {
            // Scrolls behind the gesture bar; the bottom inset keeps the last row clear of it.
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = innerPadding.onlyBottom() + PaddingValues(bottom = 16.dp)
            ) {
                item { SettingsSectionHeader(stringResource(R.string.widget_miscellaneous)) }
                item {
                    SettingsGroup {
                        row {
                            NavigationItem(
                                text = stringResource(R.string.notifications_title),
                                icon = Icons.Outlined.Notifications,
                                color = SettingsIconColor.Notifications,
                            ) { navController.navigate(Channel.NotificationSettings.name) }
                        }
                        row { LanguageItem(context) }
                        row { ThemeSwitcherItem(settingsViewModel) }
                        row {
                            SendCrashReportsItem(isCrashlyticsEnabled) {
                                haptic.toggle(it)
                                isCrashlyticsEnabled = it
                            }
                        }
                    }
                }

                serviceSection(R.string.feed) {
                    row {
                        NavigationItem(stringResource(R.string.profile), Icons.Outlined.Person, SettingsIconColor.Timeline) {
                            navController.navigate(Channel.FeedSettings.name)
                        }
                    }
                }

                serviceSection(R.string.otl) {
                    row {
                        NavigationItem(stringResource(R.string.settings), Icons.Outlined.Tune, SettingsIconColor.Otl) {
                            navController.navigate(Channel.TimetableSettings.name)
                        }
                    }
                    row {
                        NavigationItem(stringResource(R.string.timetable_theme), Icons.Outlined.Palette, SettingsIconColor.Otl) {
                            navController.navigate(Channel.TimetableThemeSettings.name)
                        }
                    }
                }

                serviceSection(R.string.ara) {
                    row {
                        NavigationItem(stringResource(R.string.profile), Icons.Outlined.Person, SettingsIconColor.Ara) {
                            navController.navigate(Channel.AraSettings.name)
                        }
                    }
                    row {
                        NavigationItem(stringResource(R.string.board_sections), Icons.Outlined.ViewAgenda, SettingsIconColor.Ara) {
                            navController.navigate(Channel.BoardSectionsSettings.name)
                        }
                    }
                    row {
                        NavigationItem(stringResource(R.string.blocked_users), Icons.Outlined.Block, SettingsIconColor.Ara) {
                            navController.navigate(Channel.BlockedUsersSettings.name)
                        }
                    }
                }

                serviceSection(R.string.taxi) {
                    row {
                        NavigationItem(stringResource(R.string.profile), Icons.Outlined.Person, SettingsIconColor.Taxi) {
                            navController.navigate(Channel.TaxiSettings.name)
                        }
                    }
                }

                item {
                    SettingsGroup(Modifier.padding(top = 24.dp)) {
                        row {
                            NavigationItem(
                                text = stringResource(R.string.chat_with_us),
                                icon = Icons.Outlined.Feedback,
                                color = SettingsIconColor.Support,
                            ) { activity?.let { ChannelManager.showMessenger(it) } }
                        }
                    }
                }

                item { SettingsSectionHeader(stringResource(R.string.information)) }
                item {
                    SettingsGroup {
                        row {
                            NavigationItem(
                                text = stringResource(R.string.privacy_policy),
                                icon = Icons.Outlined.Policy, color = SettingsIconColor.PrivacyAndAccounts
                            ) { context.startActivity(Intent(Intent.ACTION_VIEW, Constants.PRIVACY_POLICY_URL.toUri())) }
                        }
                        row {
                            NavigationItem(
                                text = stringResource(R.string.terms_of_use_title),
                                icon = Icons.Outlined.Description
                            ) { context.startActivity(Intent(Intent.ACTION_VIEW, Constants.TERMS_OF_USE_URL.toUri())) }
                        }
                        row {
                            NavigationItem(
                                text = stringResource(R.string.acknowledgements),
                                icon = Icons.Outlined.VolunteerActivism,
                                color = SettingsIconColor.Support,
                            ) { navController.navigate(Channel.CreditView.name) }
                        }
                        row {
                            NavigationItem(stringResource(R.string.open_source_licenses), Icons.Outlined.Description) {
                                navController.navigate(Channel.OpenSourceLicenses.name)
                            }
                        }
                        row { VersionItem() }
                    }
                }

                if (BuildConfig.DEBUG) {
                    item {
                        val expandedState = stringResource(if (debugExpanded) R.string.debug_expanded else R.string.debug_collapsed)
                        SettingsGroup(Modifier.padding(top = 24.dp)) {
                            row {
                                SettingsNavigationItem(
                                    text = stringResource(R.string.debug_settings),
                                    leadingContent = { SettingsIcon(Icons.Outlined.BugReport, SettingsIconColor.System) },
                                    trailingContent = {
                                        Icon(if (debugExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                                    },
                                    modifier = Modifier.semantics { stateDescription = expandedState },
                                    onClick = { debugExpanded = !debugExpanded },
                                )
                            }
                            if (debugExpanded) {
                                row {
                                    NavigationItem(stringResource(R.string.debug_force_crash), Icons.Outlined.BugReport) {
                                        error("DEBUG: User forced a crash")
                                    }
                                }
                                row {
                                    NavigationItem(stringResource(R.string.debug_invoke_exception), Icons.Outlined.BugReport) {
                                        settingsViewModel.handleException(Exception("Test exception from debug"))
                                    }
                                }
                            }
                        }
                    }
                    if (debugExpanded) {
                        item { LocalTipStore.current?.let { TipsDebugSection(it) } }
                        item { BoardsDebugSection() }
                    }
                }

                item {
                    SettingsGroup(Modifier.padding(top = 24.dp)) {
                        row { SignOutItem { showSignOutDialog = true } }
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.sign_out)) },
            text = { Text(stringResource(R.string.sign_out_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        settingsViewModel.signOut()
                    },
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(R.string.sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    GlobalAlertDialog(
        state = settingsViewModel.alertState,
        isPresented = settingsViewModel.isAlertPresented,
    ) {
        settingsViewModel.isAlertPresented = false
    }
}

@Composable
private fun BoardsDebugSection() {
    val seenPostsStore = rememberBoardSeenPostsStore()
    var showsResetAlert by remember { mutableStateOf(false) }
    Column {
        SettingsSectionHeader(stringResource(R.string.debug_boards))
        SettingsGroup {
            row {
                SettingsNavigationItem(
                    text = stringResource(R.string.debug_reset_new_post_dots),
                    supportingText = stringResource(R.string.debug_reset_new_post_dots_footer),
                    leadingContent = { SettingsIcon(Icons.Outlined.RestartAlt, SettingsIconColor.System) },
                    onClick = {
                        seenPostsStore.reset()
                        showsResetAlert = true
                    }
                )
            }
        }
    }

    if (showsResetAlert) {
        AlertDialog(
            onDismissRequest = { showsResetAlert = false },
            title = { Text(stringResource(R.string.debug_dots_reset_title)) },
            text = { Text(stringResource(R.string.debug_dots_reset_message)) },
            confirmButton = {
                TextButton(onClick = { showsResetAlert = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.ok)) }
            }
        )
    }
}

@Composable
private fun rememberBoardSeenPostsStore(): BoardSeenPostsStoreProtocol {
    val context = LocalContext.current
    return remember(context) { BoardSeenPostsStore(context.applicationContext) }
}

@Composable
private fun TipsDebugSection(store: TipStore) {
    var isResetPending by remember { mutableStateOf(store.isResetPending) }
    var showsImmediately by remember { mutableStateOf(store.showsTipsImmediately) }
    Column {
        SettingsSectionHeader(stringResource(R.string.tips_debug_title))
        SettingsGroup {
            row {
                SettingsNavigationItem(
                    text = stringResource(R.string.tips_debug_reset),
                    supportingText = if (isResetPending) stringResource(R.string.tips_debug_reset_pending) else null,
                    enabled = !isResetPending,
                    onClick = {
                        store.requestReset()
                        isResetPending = true
                    }
                )
            }
            row {
                SettingsSwitchItem(
                    text = stringResource(R.string.tips_debug_show_immediately),
                    checked = showsImmediately,
                    onCheckedChange = {
                        store.showsTipsImmediately = it
                        showsImmediately = it
                    },
                    supportingText = stringResource(R.string.tips_debug_footer)
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// Android 17 expressive Settings hue families, with tone 60 for white symbols in light mode.
private enum class SettingsIconColor(val light: Color, val dark: Color) {
    General(Color(0xFF4E8FF8), Color(0xFFA1C9FF)),
    System(Color(0xFF919191), Color(0xFFC7C7C7)),
    Notifications(Color(0xFFF94AAB), Color(0xFFFFAEE4)),
    Display(Color(0xFFE86E00), Color(0xFFFFB683)),
    PrivacyAndAccounts(Color(0xFF009EBB), Color(0xFF60D5F3)),
    Support(Color(0xFFAD72FF), Color(0xFFD9BAFD)),
    Timeline(Color(0xFFF15B8D), Color(0xFFFFA5C3)),
    Otl(Color(0xFFAF3556), Color(0xFFEF8EAC)),
    Ara(Color(0xFFED3A3A), Color(0xFFFFA093)),
    Taxi(Color(0xFF9147A1), Color(0xFFDDA1EF)),
}

@Composable
private fun SettingsIcon(icon: ImageVector, color: SettingsIconColor) {
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val background = if (darkSurface) color.dark else color.light
    Box(
        modifier = Modifier.size(40.dp).background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = if (darkSurface) Color(0xFF101318) else Color.White,
        )
    }
}

@Composable
private fun NavigationItem(
    text: String,
    icon: ImageVector,
    color: SettingsIconColor = SettingsIconColor.General,
    onClick: () -> Unit,
) {
    SettingsNavigationItem(
        text = text,
        onClick = onClick,
        leadingContent = { SettingsIcon(icon, color) }
    )
}

/** A service's header over one card of its rows. */
private fun LazyListScope.serviceSection(@StringRes title: Int, content: SettingsGroupScope.() -> Unit) {
    item { SettingsSectionHeader(stringResource(title)) }
    item { SettingsGroup(content = content) }
}

@Composable
private fun LanguageItem(context: Context) {
    val languageDisplayName = context.resources.configuration.locales[0].displayLanguage
    val onClick = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                // Android 13 이상: 앱 언어 변경 화면
                val action =
                    Settings::class.java.getField("ACTION_APP_LOCALE_SETTINGS").get(null) as String
                val intent = Intent(action).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                val intent = Intent(Settings.ACTION_LOCALE_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        } else {
            // Android 12 이하: 시스템 언어 변경 화면
            val intent = Intent(Settings.ACTION_LOCALE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    SettingsNavigationItem(
        text = stringResource(R.string.change_language),
        supportingText = languageDisplayName,
        leadingContent = { SettingsIcon(Icons.Outlined.Language, SettingsIconColor.System) },
        onClick = onClick
    )
}

@Composable
private fun SendCrashReportsItem(
    isCrashlyticsEnabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsSwitchItem(
        text = stringResource(R.string.send_crash_reports),
        checked = isCrashlyticsEnabled,
        onCheckedChange = onCheckedChange,
        leadingContent = { SettingsIcon(Icons.Outlined.Lightbulb, SettingsIconColor.PrivacyAndAccounts) }
    )
}

@Composable
private fun SignOutItem(onClick: () -> Unit) {
    SettingsNavigationItem(
        text = stringResource(R.string.sign_out),
        leadingContent = { SettingsIcon(Icons.AutoMirrored.Outlined.Logout, SettingsIconColor.PrivacyAndAccounts) },
        destructive = true,
        onClick = onClick
    )
}

@Composable
private fun ThemeSwitcherItem(
    settingsViewModel: SettingsViewModelProtocol,
) {
    var showDialog by remember { mutableStateOf(false) }
    val darkMode by settingsViewModel.darkModeSetting.collectAsState(initial = null)
    // (theme key, selected, label)
    val options = listOf(
        Triple("system", darkMode == null, stringResource(R.string.widget_system_default)),
        Triple("light", darkMode == false, stringResource(R.string.widget_white_mode)),
        Triple("dark", darkMode == true, stringResource(R.string.widget_dark_mode))
    )

    SettingsNavigationItem(
        text = stringResource(R.string.widget_dark_mode),
        supportingText = options.first { it.second }.third,
        leadingContent = { SettingsIcon(Icons.Outlined.DarkMode, SettingsIconColor.Display) },
        onClick = { showDialog = true }
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.widget_dark_mode)) },
            text = {
                Column(Modifier.selectableGroup()) {
                    options.forEach { (key, selected, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        settingsViewModel.setTheme(key)
                                        showDialog = false
                                    }
                                )
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Text(text = label, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDialog = false }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun VersionItem() {
    val context = LocalContext.current
    val versionName = try {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        pInfo.versionName ?: "1.0"
    } catch (_: Exception) {
        "0.0"
    }

    RowElementView(
        title = stringResource(R.string.app_version),
        content = versionName,
        leadingContent = { SettingsIcon(Icons.Outlined.Info, SettingsIconColor.System) }
    )
}

@Composable
@Preview
private fun Preview() {
    Theme {
        SettingsView(rememberNavController(), MockSettingsViewModel())
    }
}

@Composable
@Preview(showBackground = true)
private fun BoardsDebugSectionPreview() {
    Theme { BoardsDebugSection() }
}

@Composable
@Preview(showBackground = true)
private fun TipsDebugSectionPreview() {
    val context = LocalContext.current
    Theme {
        TipsDebugSection(remember(context) { TipStore(context) })
    }
}
