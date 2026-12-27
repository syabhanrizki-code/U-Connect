package com.uconnect.app.presentation.viewmodel

import com.uconnect.app.core.components.ActivityStatusUi
import com.uconnect.app.data.model.ActivityDto
import com.uconnect.app.data.repository.ActivityRpcParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityDetailLogicTest {

    private fun sampleActivity(
        createdBy: String = "user-1",
        status: String = "published",
        isHidden: Boolean = false,
        endAt: String = "2026-12-26T10:00:00+07:00",
        effectiveStatus: String? = null
    ) = ActivityDto(
        id = "act-1",
        createdBy = createdBy,
        title = "Belajar Bareng Kotlin",
        description = "Diskusi Compose",
        type = "open_activity",
        category = "academic",
        startAt = "2026-12-26T08:00:00+07:00",
        endAt = endAt,
        location = "Perpustakaan UIKA",
        status = status,
        isHidden = isHidden,
        effectiveStatus = effectiveStatus
    )

    @Test
    fun `null response from empty array is treated as unavailable without crash`() {
        assertTrue(ActivityDetailLogic.isUnavailable(null))
    }

    @Test
    fun `hidden activity is treated as unavailable`() {
        assertTrue(ActivityDetailLogic.isUnavailable(sampleActivity(isHidden = true)))
        assertTrue(ActivityDetailLogic.isUnavailable(sampleActivity(effectiveStatus = "hidden")))
        assertFalse(ActivityDetailLogic.isUnavailable(sampleActivity()))
    }

    @Test
    fun `ended is computed against server_now not device clock`() {
        val activity = sampleActivity(endAt = "2026-12-25T12:00:00+07:00")
        assertEquals(
            ActivityStatusUi.ACTIVE,
            ActivityDetailLogic.resolveStatus(activity, "2026-12-25T11:59:00+07:00")
        )
        assertEquals(
            ActivityStatusUi.ENDED,
            ActivityDetailLogic.resolveStatus(activity, "2026-12-25T12:00:00+07:00")
        )
        assertEquals(
            ActivityStatusUi.ENDED,
            ActivityDetailLogic.resolveStatus(activity, "2026-12-25T13:00:00+07:00")
        )
    }

    @Test
    fun `cancelled status overrides time check`() {
        val activity = sampleActivity(status = "cancelled", endAt = "2026-12-30T12:00:00+07:00")
        assertEquals(
            ActivityStatusUi.CANCELLED,
            ActivityDetailLogic.resolveStatus(activity, "2026-12-25T10:00:00+07:00")
        )
    }

    @Test
    fun `owner menu only shown for owner when published and not ended`() {
        val act = sampleActivity(createdBy = "user-1")
        assertTrue(ActivityDetailLogic.canShowOwnerMenu(act, "user-1", ActivityStatusUi.ACTIVE))
        assertFalse(ActivityDetailLogic.canShowOwnerMenu(act, "user-2", ActivityStatusUi.ACTIVE))
        assertFalse(ActivityDetailLogic.canShowOwnerMenu(act, "user-1", ActivityStatusUi.ENDED))
        assertFalse(ActivityDetailLogic.canShowOwnerMenu(act, "user-1", ActivityStatusUi.CANCELLED))
    }

    @Test
    fun `rpc forCancel sends only p_activity_id`() {
        val json = ActivityRpcParams.forCancel("act-123")
        assertTrue(json.containsKey("p_activity_id"))
        assertEquals(1, json.size)
    }

    @Test
    fun `rpc forParticipation sends only p_activity_id and never user_id`() {
        val json = ActivityRpcParams.forParticipation("act-123")
        assertTrue(json.containsKey("p_activity_id"))
        assertFalse(json.containsKey("user_id"))
        assertFalse(json.containsKey("p_user_id"))
        assertEquals(1, json.size)
    }

    @Test
    fun `canParticipate is true only when published and active`() {
        assertTrue(ActivityDetailLogic.canParticipate(sampleActivity(), ActivityStatusUi.ACTIVE))
        assertFalse(ActivityDetailLogic.canParticipate(sampleActivity(), ActivityStatusUi.ENDED))
        assertFalse(ActivityDetailLogic.canParticipate(sampleActivity(status = "cancelled"), ActivityStatusUi.CANCELLED))
        assertFalse(ActivityDetailLogic.canParticipate(sampleActivity(isHidden = true), ActivityStatusUi.ACTIVE))
    }

    @Test
    fun `409 participation conflicts trigger refresh instead of blind retry`() {
        assertTrue(ActivityDetailLogic.isParticipationConflict(409, null))
        assertTrue(ActivityDetailLogic.isParticipationConflict(null, "ALREADY_JOINED"))
        assertTrue(ActivityDetailLogic.isParticipationConflict(null, "NOT_JOINED"))
        assertTrue(ActivityDetailLogic.isParticipationConflict(null, "ACTIVITY_CLOSED"))
        assertFalse(ActivityDetailLogic.isParticipationConflict(500, "INTERNAL"))
    }
}
