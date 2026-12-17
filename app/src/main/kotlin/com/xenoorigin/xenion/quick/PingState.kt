package com.xenoorigin.xenion.quick

/** What the Quick join sheet knows about a server right now. Kept only while the sheet is open. */
sealed class PingState {
    data object Loading : PingState()
    data class Done(val status: ServerStatus) : PingState()
    data object Unreachable : PingState()
}
