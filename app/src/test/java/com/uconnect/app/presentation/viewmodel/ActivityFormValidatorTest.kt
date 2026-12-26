package com.uconnect.app.presentation.viewmodel

import com.uconnect.app.data.repository.ActivityRpcParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ActivityFormValidatorTest {

    private val fixedNow = Instant.parse("2026-12-23T03:00:00Z") // 10:00 WIB

    private fun validState(
        mode: ActivityFormMode = ActivityFormMode.CREATE,
        isOrganizer: Boolean = false,
        type: ActivityTypeOption = ActivityTypeOption.OPEN_ACTIVITY
    ) = ActivityFormUiState(
        mode = mode,
        isOrganizer = isOrganizer,
        title = "Belajar Bareng Kotlin",
        description = "Diskusi Compose dan Coroutines untuk tugas akhir.",
        location = "Perpustakaan UIKA Lt. 2",
        type = type,
        category = ActivityCategoryOption.ACADEMIC,
        startDateWib = "2026-12-24",
        startTimeWib = "15:30",
        endDateWib = "2026-12-24",
        endTimeWib = "17:00"
    )

    @Test
    fun `valid create payload converts WIB to ISO 8601 offset`() {
        val result = ActivityFormValidator.validate(validState(), fixedNow)
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertEquals("open_activity", payload.type)
        assertEquals("academic", payload.category)
        assertEquals("2026-12-24T15:30:00+07:00", payload.startAtIso)
        assertEquals("2026-12-24T17:00:00+07:00", payload.endAtIso)
    }

    @Test
    fun `edit mode omits p_type`() {
        val result = ActivityFormValidator.validate(
            validState(mode = ActivityFormMode.EDIT, type = ActivityTypeOption.CAMPUS_EVENT),
            fixedNow
        )
        assertTrue(result.isSuccess)
        assertNull(result.getOrThrow().type)
    }

    @Test
    fun `student cannot create campus event`() {
        val result = ActivityFormValidator.validate(
            validState(isOrganizer = false, type = ActivityTypeOption.CAMPUS_EVENT),
            fixedNow
        )
        assertTrue(result.isFailure)
    }

    @Test
    fun `organizer can create campus event`() {
        val result = ActivityFormValidator.validate(
            validState(isOrganizer = true, type = ActivityTypeOption.CAMPUS_EVENT),
            fixedNow
        )
        assertTrue(result.isSuccess)
        assertEquals("campus_event", result.getOrThrow().type)
    }

    @Test
    fun `rejects end time before or equal to start time`() {
        val state = validState().copy(endDateWib = "2026-12-24", endTimeWib = "15:30")
        assertTrue(ActivityFormValidator.validate(state, fixedNow).isFailure)
    }

    @Test
    fun `rejects end time in the past`() {
        val state = validState().copy(
            startDateWib = "2026-12-22",
            startTimeWib = "08:00",
            endDateWib = "2026-12-22",
            endTimeWib = "09:00"
        )
        assertTrue(ActivityFormValidator.validate(state, fixedNow).isFailure)
    }

    @Test
    fun `rejects title longer than 120 chars`() {
        val state = validState().copy(title = "A".repeat(121))
        assertTrue(ActivityFormValidator.validate(state, fixedNow).isFailure)
    }

    @Test
    fun `rejects description longer than 2000 chars`() {
        val state = validState().copy(description = "B".repeat(2001))
        assertTrue(ActivityFormValidator.validate(state, fixedNow).isFailure)
    }

    @Test
    fun `rejects location longer than 200 chars`() {
        val state = validState().copy(location = "C".repeat(201))
        assertTrue(ActivityFormValidator.validate(state, fixedNow).isFailure)
    }

    @Test
    fun `accepts 2000 char description without truncation`() {
        val fullDescription = "D".repeat(2000)
        val state = validState().copy(description = fullDescription)
        val result = ActivityFormValidator.validate(state, fixedNow)
        assertTrue(result.isSuccess)
        assertEquals(2000, result.getOrThrow().description.length)
    }

    @Test
    fun `converts UTC ISO string from server to WIB date and time`() {
        val wib = ActivityFormValidator.fromIsoToWib("2026-12-24T08:30:00Z")
        assertEquals("2026-12-24" to "15:30", wib)
    }

    @Test
    fun `rpc forEdit never includes p_type even if payload has type`() {
        val payload = ActivityFormValidator.validate(
            validState(isOrganizer = true, type = ActivityTypeOption.CAMPUS_EVENT),
            fixedNow
        ).getOrThrow()

        val createJson = ActivityRpcParams.forCreate(payload)
        assertTrue(createJson.containsKey("p_type"))

        val editJson = ActivityRpcParams.forEdit("act-123", payload)
        assertFalse(editJson.containsKey("p_type"))
        assertTrue(editJson.containsKey("p_activity_id"))
        assertFalse(editJson.containsKey("p_poster_path"))
        assertFalse(editJson.containsKey("p_clear_poster"))
    }

    @Test
    fun `rpc forCreate and forEdit include optional poster params only when set`() {
        val basePayload = ActivityFormValidator.validate(validState(), fixedNow).getOrThrow()

        val createNoPoster = ActivityRpcParams.forCreate(basePayload)
        assertFalse(createNoPoster.containsKey("p_poster_path"))

        val withPoster = basePayload.copy(posterPath = "uid-1/poster-1.jpg")
        val createWithPoster = ActivityRpcParams.forCreate(withPoster)
        assertTrue(createWithPoster.containsKey("p_poster_path"))

        val editClearPoster = ActivityRpcParams.forEdit("act-123", basePayload.copy(clearPoster = true))
        assertTrue(editClearPoster.containsKey("p_clear_poster"))
        assertFalse(editClearPoster.containsKey("p_poster_path"))
    }
}
