package org.sparcs.soap.app.features.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.browser.auth.AuthTabIntent
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.kakao.vectormap.KakaoMapSdk
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import org.sparcs.soap.BuildConfig
import org.sparcs.soap.R
import org.sparcs.soap.app.ChannelManager
import org.sparcs.soap.app.InAppUpdateHelper
import org.sparcs.soap.app.domain.enums.DeepLink
import org.sparcs.soap.app.domain.helpers.Constants
import org.sparcs.soap.app.domain.helpers.PopupManager
import org.sparcs.soap.app.domain.services.AnalyticsServiceProtocol
import org.sparcs.soap.app.domain.services.AuthTabHost
import org.sparcs.soap.app.domain.services.AuthenticationCallbackHandler
import org.sparcs.soap.app.features.navigationBar.MainTabBar
import org.sparcs.soap.app.features.navigationBar.MainTabBarViewModel
import org.sparcs.soap.app.features.settings.SettingsViewModel
import org.sparcs.soap.app.features.signIn.SignInView
import org.sparcs.soap.app.shared.tips.LocalTipStore
import org.sparcs.soap.app.shared.tips.TipStore
import org.sparcs.soap.app.theme.ui.Theme
import org.sparcs.soap.buddyTestSupport.MockAnalyticsService
import org.sparcs.soap.widgets.WidgetSyncHelper

val LocalAnalytics = staticCompositionLocalOf<AnalyticsServiceProtocol> {
    MockAnalyticsService()
}

@AndroidEntryPoint
class MainActivity : ComponentActivity(), AuthTabHost {

    private val viewModel: MainViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val deepLinkViewModel: MainTabBarViewModel by viewModels()

    private lateinit var helper: InAppUpdateHelper
    private val snackbarHostState = SnackbarHostState() // 유연한 인앱 업데이트용 스낵 바

    @Inject
    lateinit var analyticsService: AnalyticsServiceProtocol

    @Inject
    lateinit var tipStore: TipStore

    @Inject
    lateinit var widgetSyncHelper: WidgetSyncHelper

    // 인앱 업데이트 결과 처리 런처
    private val appUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result: ActivityResult -> helper.onActivityResult(result.resultCode) }

    // Registered here rather than per sign-in so the result survives activity recreation.
    // Dismissal is not handled here: browsers without Auth Tab support report a cancel even when
    // the redirect arrives through AuthRedirectActivity. AuthenticationService detects it on resume.
    private val authTabLauncher = AuthTabIntent.registerActivityResultLauncher(this) { result ->
        if (result.resultCode == AuthTabIntent.RESULT_OK) {
            result.resultUri?.let(AuthenticationCallbackHandler::handleUri)
        }
    }

    override fun launchAuthTab(url: Uri) {
        AuthTabIntent.Builder().build().launch(authTabLauncher, url, AUTH_REDIRECT_SCHEME)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        KakaoMapSdk.init(this, Constants.KAKAO_MAP_KEY)
        helper = InAppUpdateHelper(this, appUpdateLauncher, 4, snackbarHostState, lifecycleScope)
        helper.check()

        handleWidgetLaunch(intent)

        if (savedInstanceState == null) handleNotificationOrDeepLink(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        setContent {
            val darkMode by settingsViewModel.darkModeSetting.collectAsState(initial = null)
            val useDarkTheme = darkMode ?: isSystemInDarkTheme()
            LaunchedEffect(useDarkTheme) {
                ChannelManager.syncAppearance(useDarkTheme)
            }
            CompositionLocalProvider(LocalAnalytics provides analyticsService, LocalTipStore provides tipStore) {
                Theme(darkTheme = useDarkTheme) {
                    val mustUpdate by viewModel.mustUpdate.collectAsState()
                    val isAuthenticated by viewModel.isAuthenticated.collectAsState()
                    val isLoading by viewModel.isLoading.collectAsState()

                    var showNotice by remember {
                        mutableStateOf(PopupManager.shouldShowPopup(this@MainActivity, 7))
                    }

                    LaunchedEffect(isAuthenticated) {
                        if (isAuthenticated == true) {
                            viewModel.fetchUsersIfNeeded()
                            deepLinkViewModel.checkPendingDeepLink(true)
                        }
                    }

                    val currentVersion = BuildConfig.VERSION_NAME

                    LaunchedEffect(Unit) {
                        viewModel.onActivation(currentVersion)

                    }

                    LaunchedEffect(mustUpdate) {
                        if (mustUpdate) {
                            viewModel.resetTimer()
                            helper.forceStart()
                        }
                    }

                    if (isLoading && isAuthenticated == null) {
                        // MARK: THIS PLAYS CRUCIAL ROLE HIDING SIGN IN VIEW ON LOADING
                    } else {
                        if (isAuthenticated == true) {
                            /* TODO: 공지사항 팝업 기능 활성화 시 주석 해제
                            if (showNotice) {
                                NoticeDialog(
                                    onDismiss = { showNotice = false },
                                    onDoNotShowAgain = {
                                        PopupManager.saveIgnoreTimestamp(this@MainActivity)
                                        showNotice = false
                                    }
                                )
                            }
                            */
                            Box(modifier = Modifier.fillMaxSize()) {
                                val taxiUnreadCount by viewModel.taxiUnreadCount.collectAsState()
                                MainTabBar(taxiUnreadCount = taxiUnreadCount)
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .safeDrawingPadding()
                                        .padding(bottom = 20.dp)
                                ) {
                                    Snackbar(
                                        snackbarData = it,
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        } else {
                            SignInView()
                        }
                    }
                }
            }

        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetLaunch(intent)
        handleNotificationOrDeepLink(intent)
    }

    private fun handleWidgetLaunch(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_FROM_WIDGET, false) == true) {
            widgetSyncHelper.refreshAllWidgets()
        }
    }

    override fun onResume() {
        super.onResume()
        helper.resumeCheck()
        viewModel.onActivation(BuildConfig.VERSION_NAME)
    }

    override fun onDestroy() {
        super.onDestroy()
        helper.onDestroy()
    }

    private fun handleNotificationOrDeepLink(intent: Intent) {
        val deepLink = DeepLink.fromIntent(intent) ?: return
        val authed = viewModel.isAuthenticated.value ?: false
        deepLinkViewModel.handleDeepLink(deepLink, authed)
    }
}

@Composable
fun NoticeDialog(
    onDismiss: () -> Unit,
    onDoNotShowAgain: () -> Unit,
) {
    Dialog(onDismissRequest = { onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.width(300.dp)
        ) {
            Column {
                Image(
                    imageVector = Icons.Rounded.Search, //TODO: 팝업 임시 이미지
                    contentDescription = "Popup Image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp),
                    contentScale = ContentScale.Crop
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onDismiss() },
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(
                            text = stringResource(R.string.close),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    VerticalDivider(modifier = Modifier.height(20.dp), thickness = 1.dp)

                    TextButton(
                        onClick = { onDoNotShowAgain() },
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(
                            text = stringResource(R.string.never_show_again),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

private const val AUTH_REDIRECT_SCHEME = "sparcsapp"
private const val EXTRA_FROM_WIDGET = "extra_from_widget"
