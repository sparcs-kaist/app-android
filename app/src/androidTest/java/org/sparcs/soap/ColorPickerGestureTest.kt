package org.sparcs.soap

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.app.features.settings.timetable.components.AdvancedColorPicker
import org.sparcs.soap.app.theme.ui.Theme

class ColorPickerGestureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val field get() = compose.onNode(hasSetTextAction())

    private fun openPicker() {
        compose.runOnUiThread {
            compose.activity.setContent { Theme { AdvancedColorPicker("0000FF", {}, {}) } }
        }
    }

    @Test fun blackThenFullBrightnessRestoresBlue() {
        openPicker()
        compose.onNodeWithText(context.getString(R.string.theme_color_sliders)).performClick()
        val brightness = compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo))[2]
        brightness.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        field.assertTextContains("000000")
        brightness.performSemanticsAction(SemanticsActions.SetProgress) { it(100f) }
        field.assertTextContains("0000FF")
    }

    @Test fun partialHexKeepsLastPreview() {
        openPicker()
        field.performTextReplacement("0000F")
        compose.onNodeWithText(context.getString(R.string.theme_apply)).assertIsNotEnabled()
        val pixels = compose.onNodeWithTag("selectedColorPreview").captureToImage().toPixelMap()
        assertEquals(android.graphics.Color.BLUE, pixels[pixels.width / 2, pixels.height / 2].toArgb())
    }

    @Test fun cornerIgnoredAndRingDragSelectsNewHue() {
        openPicker()
        compose.onNodeWithText(context.getString(R.string.theme_color_spectrum)).performClick()
        val ring = compose.onNodeWithTag("hueRing")
        ring.performTouchInput { click(Offset(2f, 2f)) }
        field.assertTextContains("0000FF")
        ring.performTouchInput { swipe(Offset(width * .95f, centerY), Offset(centerX, height * .95f)) }
        val picked = field.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
        val rgb = picked.toInt(16)
        org.junit.Assert.assertTrue(picked, (rgb shr 16) in 125..130 && (rgb and 0xffff) == 0xff00)
    }
}
