package com.uconnect.app.presentation.viewmodel

import org.junit.Assert.assertEquals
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
}
