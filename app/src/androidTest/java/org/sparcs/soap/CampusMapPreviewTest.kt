package org.sparcs.soap

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.campusMap.CampusMapPreviewActivity
import java.io.File

/** Device smoke test for the real SDK. Requires internet and a registered debug signing key. */
class CampusMapPreviewTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        File(instrumentation.targetContext.getExternalFilesDir(null), "$name.png").outputStream().use {
            instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun standaloneMapLoadsAndSurvivesRecreation() {
        ActivityScenario.launch(CampusMapPreviewActivity::class.java).use { scenario ->
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag("campus-map-ready").fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodesWithTag("campus-map-error").fetchSemanticsNodes().isNotEmpty()
            }
            screenshot("campus-map-overview")
            compose.onNodeWithTag("campus-map-ready").assertExists()
            compose.onNodeWithTag("campus-place-N11").performClick()
            compose.onNodeWithTag("campus-detail-name").assertTextEquals("학생식당")
            screenshot("campus-map-building")
            compose.onNodeWithContentDescription("상세 정보 펼치기").performClick()
            screenshot("campus-map-details")
            compose.onNodeWithContentDescription("상세 정보 접기").performClick()
            scenario.recreate()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag("campus-map-ready").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("campus-detail-name").assertTextEquals("학생식당")
            screenshot("campus-map-recreated")
            compose.onNodeWithContentDescription("장소 정보 닫기").performClick()
            compose.onNodeWithTag("campus-filter-Olev").performClick()
            screenshot("campus-map-olev")
        }
    }
}
