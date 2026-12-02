package org.sparcs.soap

import androidx.activity.compose.setContent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.unit.dp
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

    private fun showScreen(modifier: Modifier = Modifier) {
        model = CampusMapViewModel(compose.activity.assets.open("campus-map.json").bufferedReader().use {
            Gson().fromJson(it, CampusMapData::class.java)
        })
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                Theme {
                    CampusMapScreen(model, modifier = modifier, onClose = { closed = true }, mapContent = {
                        viewport = it
                        Box(Modifier.fillMaxSize())
                    })
                }
            }
        }
    }
    @Test fun wideScreenShowsPlaceDetailsBesideMap() {
        showScreen(Modifier.requiredWidth(900.dp))
        compose.runOnIdle { viewport.onPlaceSelected("N11") }
        compose.onNode(hasTestTag("campus-detail-name") and hasAnyAncestor(hasTestTag("campus-side-panel"))).assertExists()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_detail_expand)).assertDoesNotExist()
    }

    private fun search(query: String) {
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_search)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput(query)
    }

    @Test fun searchFilterSelectPinAndEmptyResults() {
        showScreen()
        search("e11")
        compose.onNodeWithTag("campus-place-E11").performClick()
        compose.onNodeWithTag("campus-detail-name").assertTextEquals(model.place("E11")!!.localizedName(compose.activity.resources.configuration.locales[0].language))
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
        compose.onNodeWithTag("campus-detail-name").assertTextEquals(model.place("OV3")!!.localizedName(compose.activity.resources.configuration.locales[0].language))
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_detail_expand)).performClick()
        compose.onNodeWithTag("campus-details-list").performScrollToNode(hasTestTag("campus-route-stop-3"))
        compose.onNodeWithTag("campus-route-stop-3").performClick()
        compose.runOnIdle { assertEquals("OV4", viewport.selectedPlace?.id) }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_detail_close)).performClick()
        search("없는 장소")
        compose.onNodeWithText(compose.activity.getString(R.string.campus_empty)).assertExists()
        compose.onNodeWithText(compose.activity.getString(R.string.campus_clear)).performClick()
        compose.onNode(hasTestTag("campus-place-N11") and hasAnyAncestor(hasTestTag("campus-search-overlay"))).assertExists()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_search_close)).performClick()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_close)).performClick()
        compose.runOnIdle { assertTrue(closed) }
    }

    @Test fun departureCardsScrollAcrossTheFullStopPanel() {
        showScreen()
        compose.runOnIdle { viewport.onPlaceSelected("OV3") }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_detail_expand)).performClick()
        val panel = compose.onNodeWithTag("campus-details-list")
        panel.performScrollToNode(hasTestTag("campus-departure-cards"))
        val cards = compose.onNodeWithTag("campus-departure-cards")
        val panelBounds = panel.getUnclippedBoundsInRoot()
        val cardBounds = cards.getUnclippedBoundsInRoot()
        assertEquals(panelBounds.left, cardBounds.left)
        assertEquals(panelBounds.right, cardBounds.right)
        val departures = model.data.timetable.departures
        cards.performScrollToIndex(departures.lastIndex)
        cards.performScrollToIndex(0)
        cards.assertIsDisplayed()
    }

    private fun showComponent(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.activityRule.scenario.onActivity { activity -> activity.setContent(content = content) }
    }

    @Test fun connectedZoomControlsDispatchToTheirOwnActions() {
        var zoom = 0
        showComponent { Theme { CampusZoomControls(onZoomIn = { zoom++ }, onZoomOut = { zoom-- }) } }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_zoom_in)).performClick()
        compose.runOnIdle { assertEquals(1, zoom) }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.campus_zoom_out)).performClick()
        compose.runOnIdle { assertEquals(0, zoom) }
    }

    @Test fun cafeteriaMealButtonsSwitchTheDisplayedMenu() {
        val menus = compose.activity.assets.open("campus-menu-samples.json").bufferedReader().use {
            Gson().fromJson(it, Array<CampusMenu>::class.java)
        }
        val menu = menus.first { it.cafeteria && it.sections.size == 3 }
        showComponent { Theme { org.sparcs.soap.app.features.campusMap.detail.CampusMenuSection(menu) } }
        for (section in menu.sections) {
            compose.onNodeWithText(section.title).performClick().assertIsOn()
            compose.onNodeWithText(section.items.first().name).assertIsDisplayed()
            for (other in menu.sections.filter { it != section }) compose.onNodeWithText(other.title).assertIsOff()
        }
    }

    @Test fun stopCardShowsOnlyTheNextBusBelowTheName() {
        val fixture = compose.activity.assets.open("campus-map.json").bufferedReader().use {
            Gson().fromJson(it, CampusMapData::class.java)
        }
        val stop = fixture.places.first { it.category == CampusCategory.OlevStop }.copy(code = "O2")
        val timetable = CampusOlevTimetable(listOf(9 * 60), listOf(CampusOlevStop(stop.id, 0, emptyList())))
        val map = CampusMapViewModel(fixture.copy(places = listOf(stop), timetable = timetable))
        showComponent {
            Theme {
                org.sparcs.soap.app.features.campusMap.components.CampusPlaceCarousel(
                    listOf(stop), map, java.time.LocalDateTime.of(2026, 12, 1, 8, 55), {})
            }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.campus_bus_in_minutes, 5L)).assertIsDisplayed()
        compose.onNodeWithText("O2", substring = true).assertDoesNotExist()
    }

    @Test fun carouselHeightStaysConstantWhenLongNamesScrollIntoView() {
        val fixture = compose.activity.assets.open("campus-map.json").bufferedReader().use {
            Gson().fromJson(it, CampusMapData::class.java)
        }
        val places = List(5) { index ->
            val name = if (index < 3) "A" else "Creative Learning Building North Entrance"
            fixture.places.first().copy(id = "card-$index", name = name, nameEn = name,
                code = if (index < 3) "A" else "North Entrance Building")
        }
        val map = CampusMapViewModel(fixture.copy(places = places))
        showComponent {
            Theme {
                org.sparcs.soap.app.features.campusMap.components.CampusPlaceCarousel(
                    places, map, java.time.LocalDateTime.of(2026, 12, 1, 12, 0), {})
            }
        }
        val carousel = compose.onNodeWithTag("campus-place-carousel")
        val initialHeight = carousel.fetchSemanticsNode().size.height
        val cardHeight = compose.onNodeWithTag("campus-place-card-0").fetchSemanticsNode().size.height
        carousel.performScrollToIndex(places.lastIndex)
        assertEquals(cardHeight, compose.onNodeWithTag("campus-place-card-4").fetchSemanticsNode().size.height)
        assertEquals(initialHeight, carousel.fetchSemanticsNode().size.height)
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
        compose.onNodeWithTag("campus-details-list").performScrollToNode(hasTestTag("campus-all-reviews"))
        compose.onNodeWithTag("campus-all-reviews").performClick()
        compose.onNodeWithTag("campus-reviews-screen").assertExists()
        compose.onNode(hasContentDescription(compose.activity.getString(R.string.campus_close)) and
            hasAnyAncestor(hasTestTag("campus-reviews-screen"))).performClick()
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
        compose.onNodeWithTag("campus-confirm-delete").performClick()
        compose.runOnIdle { assertFalse(model.reviewsFor("N11").any { it.isMine }) }
    }
}
