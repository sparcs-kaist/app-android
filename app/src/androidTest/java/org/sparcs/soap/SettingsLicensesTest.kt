package org.sparcs.soap

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.app.features.settings.OpenSourceLicensesView
import org.sparcs.soap.app.theme.ui.Theme

class SettingsLicensesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun bundledFontShowsItsLicense() {
        compose.runOnUiThread {
            compose.activity.setContent { Theme { OpenSourceLicensesView {} } }
        }
        val list = compose.onNode(hasScrollAction())
        compose.waitUntil(20000) { compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty() }
        list.performScrollToNode(hasText("Pretendard"))
        compose.onNodeWithText("Pretendard").performClick()
        compose.onNodeWithText("Permission is hereby granted", substring = true, ignoreCase = true).assertExists()
    }
}
