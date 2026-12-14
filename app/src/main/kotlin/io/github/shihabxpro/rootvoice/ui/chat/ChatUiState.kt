package io.github.shihabxpro.rootvoice.ui.chat

import io.github.shihabxpro.rootvoice.data.AppSettings
import io.github.shihabxpro.rootvoice.root.CommandGuard
import io.github.shihabxpro.rootvoice.root.RootState

enum class Author { USER, ASSISTANT, SYSTEM }

enum class CommandStatus { PROPOSED, RUNNING, DONE, FAILED, BLOCKED, DISMISSED }

data class CommandUi(
    val script: String,
    val status: CommandStatus,
    val risk: CommandGuard.Risk,
    val output: String? = null,
)

data class ChatMessageUi(
    val id: Long,
    val author: Author,
    val text: String,
    val command: CommandUi? = null,
    val spokenBy: String? = null,
)

data class ChatUiState(
    val messages: List<ChatMessageUi> = emptyList(),
    val input: String = "",
    val busy: Boolean = false,
    val listening: Boolean = false,
    val partial: String = "",
    val rootState: RootState = RootState.UNKNOWN,
    val settings: AppSettings = AppSettings(),
    val sttReady: Boolean = false,
    val piperReady: Boolean = false,
    val banner: String? = null,
    val speaking: Boolean = false,
)
