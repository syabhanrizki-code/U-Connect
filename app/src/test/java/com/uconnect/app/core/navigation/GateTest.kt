
package com.uconnect.app.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class GateTest {

    @Test
    fun unconfirmedEmail_returnsVerifyEmail() {
        assertEquals(Gate.VERIFY_EMAIL, gate(false, "active"))
    }

    @Test
    fun pendingAccount_returnsPending() {
        assertEquals(Gate.PENDING, gate(true, "pending"))
    }

    @Test
    fun activeAccount_returnsActive() {
        assertEquals(Gate.ACTIVE, gate(true, "active"))
    }

    @Test
    fun restrictedAccount_returnsBlocked() {
        assertEquals(Gate.BLOCKED, gate(true, "restricted"))
    }

    @Test
    fun rejectedAccount_returnsBlocked() {
        assertEquals(Gate.BLOCKED, gate(true, "rejected"))
    }

    @Test
    fun unknownStatus_returnsBlocked() {
        assertEquals(Gate.BLOCKED, gate(true, "unknown"))
    }
}
