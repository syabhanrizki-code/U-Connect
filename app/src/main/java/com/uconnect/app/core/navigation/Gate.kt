package com.uconnect.app.core.navigation

enum class Gate {
    VERIFY_EMAIL,
    PENDING,
    ACTIVE,
    BLOCKED
}

fun gate(confirmed: Boolean, status: String): Gate {
    return when {
        status == "restricted" || status == "rejected" -> Gate.BLOCKED
        !confirmed -> Gate.VERIFY_EMAIL
        status == "pending" -> Gate.PENDING
        status == "active" -> Gate.ACTIVE
        else -> Gate.BLOCKED
    }
}
