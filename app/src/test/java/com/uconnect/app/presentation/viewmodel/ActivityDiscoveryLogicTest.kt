package com.uconnect.app.presentation.viewmodel

import com.uconnect.app.core.components.ActivityStatusUi
import com.uconnect.app.core.components.ActivityTypeUi
import com.uconnect.app.data.repository.ActivityRpcParams
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityDiscoveryLogicTest {

    private fun item(id: String) = DiscoveryActivityItem(
        id = id,
        title = "Kegiatan $id",
        type = ActivityTypeUi.OPEN_ACTIVITY,
        status = ActivityStatusUi.ACTIVE,
        categoryLabel = "Akademik",
        timeWibLabel = "Jum, 25 Des 2026 • 10:00 WIB",
        location = "UIKA"
    )

    @Test
    fun `deduplicateAppend removes duplicate ids across pages while preserving order`() {
        val page1 = listOf(item("a"), item("b"))
        val page2 = listOf(item("b"), item("c"), item("a"), item("d"))

        val merged = ActivityDiscoveryLogic.deduplicateAppend(page1, page2)
        assertEquals(listOf("a", "b", "c", "d"), merged.map { it.id })
    }

    @Test
    fun `shouldContinuePagination stops when page is empty or smaller than pageSize`() {
        assertFalse(ActivityDiscoveryLogic.shouldContinuePagination(0))
        assertFalse(ActivityDiscoveryLogic.shouldContinuePagination(19))
        assertTrue(ActivityDiscoveryLogic.shouldContinuePagination(20))
    }

    @Test
    fun `rpc forList passes literal percent and underscore and null for blank filters`() {
        val params = ActivityRpcParams.forList(
            upcoming = false,
            limit = 20,
            offset = 0,
            search = "50% test_1",
            category = null,
            type = ""
        )
        assertEquals("false", params["p_upcoming"]?.jsonPrimitive?.content)
        assertEquals("20", params["p_limit"]?.jsonPrimitive?.content)
        assertEquals("0", params["p_offset"]?.jsonPrimitive?.content)
        assertEquals("50% test_1", params["p_search"]?.jsonPrimitive?.content)
        assertTrue(params["p_category"] is JsonNull)
        assertTrue(params["p_type"] is JsonNull)
    }

    @Test
    fun `hasActiveFilters distinguishes empty search from filtered empty result`() {
        assertFalse(ActivityDiscoveryUiState().hasActiveFilters)
        assertTrue(ActivityDiscoveryUiState(query = "kotlin").hasActiveFilters)
        assertTrue(ActivityDiscoveryUiState(selectedType = "campus_event").hasActiveFilters)
        assertTrue(ActivityDiscoveryUiState(selectedCategory = "academic").hasActiveFilters)
    }
}
