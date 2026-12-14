package io.github.shihabxpro.rootvoice.assistant

import io.github.shihabxpro.rootvoice.root.RootState

/** One completed action, shown as a receipt with an optional undo. */
data class ReceiptUi(
    val id: Long,
    val ok: Boolean,
    val title: String,
    val detail: String? = null,
    val undoLabel: String? = null,
    val mono: Boolean = false,
)

/** A shell command waiting for the user's explicit go-ahead. */
data class PendingShell(
    val command: String,
    val risk: String,
)

data class AssistantState(
    val engineLabel: String = "",
    val configured: Boolean = false,
    val busy: Boolean = false,
    val speaking: Boolean = false,
    val listening: Boolean = false,
    val transcript: String = "",
    val reply: String = "",
    val error: String? = null,
    val pending: PendingShell? = null,
    val receipts: List<ReceiptUi> = emptyList(),
    val rootState: RootState = RootState.UNKNOWN,
    val accessibility: Boolean = false,
    val overlay: Boolean = false,
    val alwaysListening: Boolean = false,
    val wakeWord: String = "",
)
