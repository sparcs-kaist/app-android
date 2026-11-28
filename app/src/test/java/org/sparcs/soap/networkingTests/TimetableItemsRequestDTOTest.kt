package org.sparcs.soap.networkingTests

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.sparcs.soap.app.domain.models.otl.ActivityDraft
import org.sparcs.soap.app.domain.models.otl.ActivityTime
import org.sparcs.soap.app.domain.models.otl.TimetableItemChange
import org.sparcs.soap.app.networking.requestDTO.otl.TimetableItemsRequestDTO

class TimetableItemsRequestDTOTest {
    private val gson = Gson()

    @Test
    fun `changes are grouped as the web sends them`() {
        val draft = ActivityDraft(" Gym ", " Hall ", listOf(ActivityTime(0, 540, 600), ActivityTime(2, 1200, 1260)))
        val json = gson.toJsonTree(
            TimetableItemsRequestDTO.of(
                listOf(
                    TimetableItemChange.RemoveActivity(4),
                    TimetableItemChange.RemoveLecture(7),
                    TimetableItemChange.AddLecture(9),
                    TimetableItemChange.UpdateActivity(4, draft),
                    TimetableItemChange.AddActivity(draft),
                )
            )
        ).asJsonObject

        assertEquals("""{"lectureIds":[7],"customBlockIds":[4]}""", json["deletes"].toString())
        val adds = json["adds"].asJsonObject
        assertEquals("[9]", adds["lectureIds"].toString())
        val added = adds["customBlocks"].asJsonArray.single().asJsonObject
        assertFalse(added.has("id"))
        assertEquals("Gym", added["block_name"].asString)
        assertEquals("Hall", added["place"].asString)
        assertEquals("""[{"day":0,"begin":540,"end":600},{"day":2,"begin":1200,"end":1260}]""", added["times"].toString())
        val updated = json["updates"].asJsonObject["customBlocks"].asJsonArray.single().asJsonObject
        assertEquals(4, updated["id"].asInt)
        assertEquals("Gym", updated["block_name"].asString)
        assertFalse(json.has("changes"))
    }

    @Test
    fun `every group is sent even when empty`() {
        val json = gson.toJson(TimetableItemsRequestDTO.of(listOf(TimetableItemChange.AddLecture(1))))
        assertEquals(
            """{"adds":{"lectureIds":[1],"customBlocks":[]},"deletes":{"lectureIds":[],"customBlockIds":[]},"updates":{"customBlocks":[]}}""",
            json,
        )
    }
}
