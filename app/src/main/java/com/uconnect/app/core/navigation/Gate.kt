
package com.uconnect.app.core.navigation

enum class Gate {
    VERIFY_EMAIL,
    PENDING,
    ACTIVE,
    REJECTED,
    RESTRICTED
}

fun gate(confirmed: Boolean, status: String): Gate {
    return when {
        !confirmed -> Gate.VERIFY_EMAIL
        status.equals("pending", ignoreCase = true) -> Gate.PENDING
        status.equals("active", ignoreCase = true) -> Gate.ACTIVE
        status.equals("rejected", ignoreCase = true) -> Gate.REJECTED
        status.equals("restricted", ignoreCase = true) -> Gate.RESTRICTED
        else -> Gate.RESTRICTED
    }
}
