package org.sparcs.soap

import androidx.activity.compose.setContent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.app.features.campusMap.*
import org.sparcs.soap.app.theme.ui.Theme

class CampusMapUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var model: CampusMapViewModel
    private lateinit var viewport: CampusMapViewport
    private var closed = false

    private fun showScreen() {
        model = CampusMapViewModel(compose.activity.assets.open("campus-map.json").bufferedReader().use {
            Gson().fromJson(it, CampusMapData::class.java)
        })
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                Theme {
                    CampusMapScreen(model, onClose = { closed = true }, mapContent = {
                        viewport = it
                        Box(Modifier.fillMaxSize())
                    })
                }
            }
        }
    }
    private fun search(query: String) {
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_search)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput(query)
    }

    @Test fun searchFilterSelectPinAndEmptyResults() {
        showScreen()
        search("e11")
        compose.onNodeWithTag("campus-place-E11").performClick()
        compose.onNodeWithTag("campus-detail-name").assertTextEquals("창의학습관")
        compose.runOnIdle { assertEquals("E11", viewport.selectedPlace?.id) }
        compose.onNodeWithTag("campus-pin").performClick()
        compose.runOnIdle { assertTrue("E11" in model.pinnedIds) }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_detail_close)).performClick()
        compose.onNodeWithTag("campus-filter-Olev").performClick()
        compose.runOnIdle {
            assertTrue(viewport.places.all { it.category == CampusCategory.OlevStop })
            assertTrue(viewport.route.isNotEmpty())
            viewport.onPlaceSelected("OV3")
        }
        compose.onNodeWithTag("campus-detail-name").assertTextEquals("창의학습관 정류장")
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_detail_close)).performClick()
        search("없는 장소")
        compose.onNodeWithText(compose.activity.getString(R.string.campus_empty)).assertExists()
        compose.onNodeWithText(compose.activity.getString(R.string.campus_clear)).performClick()
        compose.onNode(hasTestTag("campus-place-N11") and hasAnyAncestor(hasTestTag("campus-search-overlay"))).assertExists()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_search_close)).performClick()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_close)).performClick()
        compose.runOnIdle { assertTrue(closed) }
    }

    @Test fun hoursAnnounceTheirExpansionState() {
        showScreen()
        search("E11")
        compose.onNodeWithTag("campus-place-E11").performClick()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_detail_expand)).performClick()
        compose.onNodeWithTag("campus-details-list").performScrollToNode(hasTestTag("campus-hours-toggle"))
        val toggle = compose.onNodeWithTag("campus-hours-toggle")
        toggle.assert(hasStateDescription(compose.activity.getString(R.string.campus_collapsed))).performClick()
        toggle.assert(hasStateDescription(compose.activity.getString(R.string.campus_expanded))).performClick()
        toggle.assert(hasStateDescription(compose.activity.getString(R.string.campus_collapsed)))
    }

    @Test fun reviewCanBeValidatedSavedAndDeletedLocally() {
        showScreen()
        search("카마")
        compose.onNode(hasTestTag("campus-place-N11") and hasAnyAncestor(hasTestTag("campus-search-overlay"))).performClick()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_detail_expand)).performClick()
        compose.onNodeWithTag("campus-details-list").performScrollToNode(hasTestTag("campus-review-write"))
        compose.onNodeWithTag("campus-review-write").performClick()
        compose.onNodeWithTag("campus-review-save").assertIsNotEnabled()
        compose.onNodeWithTag("campus-rating-4").performClick()
        compose.onNodeWithTag("campus-review-text").performTextInput("지도 UI 테스트 리뷰")
        compose.onNodeWithTag("campus-review-save").performClick()
        compose.runOnIdle {
            assertEquals("지도 UI 테스트 리뷰", model.reviewsFor("N11").single { it.isMine }.text)
        }
        compose.onNodeWithTag("campus-details-list").performScrollToNode(hasContentDescription(compose.activity.getString(R.string.campus_review_delete)))
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_review_delete)).performClick()
        compose.runOnIdle { assertFalse(model.reviewsFor("N11").any { it.isMine }) }
    }
}
