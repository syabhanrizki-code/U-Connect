package com.uconnect.app.presentation.viewmodel

import com.uconnect.app.core.components.ActivityStatusUi
import com.uconnect.app.data.model.MyActivityDto
import com.uconnect.app.data.repository.ActivityParticipantDto
import com.uconnect.app.data.repository.ActivityRpcParams
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Wp09LogicTest {

    @Test
    fun `participant select columns never request npm or email`() {
        val cols = ActivityRpcParams.PARTICIPANT_SELECT_COLUMNS.lowercase()
        assertFalse(cols.contains("npm"))
        assertFalse(cols.contains("email"))
        assertTrue(cols.contains("profiles(id,name,faculty,program,cohort,photo_path)"))
    }

    @Test
    fun `null participant profile maps to null name so UI renders Mahasiswa tidak tersedia`() {
        val dto = ActivityParticipantDto(
            activityId = "act-1",
            userId = "user-1",
            joinedAt = "2026-12-25T10:00:00Z",
            profiles = null
        )
        val ui = ActivityParticipantsLogic.toUiItem(dto)
        assertNull(ui.name)
        assertNull(ui.program)
        assertNull(ui.cohort)
    }

    @Test
    fun `participant deduplicateAppend removes duplicate userIds across pages`() {
        val p1 = listOf(
            ParticipantItemUi("u1", "A", "TI", "2024"),
            ParticipantItemUi("u2", "B", "SI", "2023")
        )
        val p2 = listOf(
            ParticipantItemUi("u2", "B", "SI", "2023"),
            ParticipantItemUi("u3", "C", "TI", "2022")
        )
        val merged = ActivityParticipantsLogic.deduplicateAppend(p1, p2)
        assertEquals(listOf("u1", "u2", "u3"), merged.map { it.userId })
    }

    @Test
    fun `hidden activity in MyActivities becomes placeholder without title or location`() {
        val hiddenDto = MyActivityDto(
            id = "act-hidden",
            createdBy = null,
            title = null,
            description = null,
            type = null,
            category = null,
            startAt = null,
            endAt = null,
            location = null,
            status = null,
            isHidden = true,
            effectiveStatus = "hidden"
        )
        val ui = MyActivitiesLogic.toUiItem(hiddenDto, "2026-12-25T10:00:00+07:00")
        assertTrue(ui.isHiddenPlaceholder)
        assertEquals("", ui.title)
        assertEquals("", ui.location)
    }

    @Test
    fun `decodes hidden MyActivityDto JSON with null fields without SerializationException`() {
        val rawJson = """
            [
              {
                "id": "act-hidden-json",
                "created_by": null,
                "title": null,
                "description": null,
                "type": null,
                "category": null,
                "start_at": null,
                "end_at": null,
                "location": null,
                "status": null,
                "is_hidden": true,
                "effective_status": "hidden",
                "server_now": "2026-12-25T10:00:00Z"
              }
            ]
        """.trimIndent()

        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString<List<MyActivityDto>>(rawJson)
        assertEquals(1, decoded.size)
        val ui = MyActivitiesLogic.toUiItem(decoded.first(), null)
        assertTrue(ui.isHiddenPlaceholder)
        assertEquals("", ui.title)
        assertEquals("", ui.location)
    }

    @Test
    fun `ended and cancelled statuses are preserved in MyActivities`() {
        val endedDto = MyActivityDto(
            id = "act-ended",
            createdBy = "u1",
            title = "Lama",
            type = "open_activity",
            category = "academic",
            startAt = "2026-12-20T08:00:00+07:00",
            endAt = "2026-12-20T10:00:00+07:00",
            location = "UIKA",
            status = "published"
        )
        val ui = MyActivitiesLogic.toUiItem(endedDto, "2026-12-25T10:00:00+07:00")
        assertFalse(ui.isHiddenPlaceholder)
        assertEquals(ActivityStatusUi.ENDED, ui.status)
    }

    @Test
    fun `rpc forMyActivities sends p_kind p_limit p_offset`() {
        val params = ActivityRpcParams.forMyActivities("joined", limit = 20, offset = 40)
        assertEquals("joined", params["p_kind"]?.jsonPrimitive?.content)
        assertEquals("20", params["p_limit"]?.jsonPrimitive?.content)
        assertEquals("40", params["p_offset"]?.jsonPrimitive?.content)
    }

    @Test
    fun `hidden MyActivityDto redacts posterPath to null`() {
        val hiddenDto = MyActivityDto(
            id = "act-hidden-poster",
            isHidden = true,
            posterPath = "should-not-leak.jpg",
            effectiveStatus = "hidden"
        )
        val ui = MyActivitiesLogic.toUiItem(hiddenDto, null)
        assertTrue(ui.isHiddenPlaceholder)
        assertNull(ui.posterPath)
    }
}
