package io.github.shihabxpro.rootvoice.ui.home

import androidx.lifecycle.ViewModel
import io.github.shihabxpro.rootvoice.AppContainer
import io.github.shihabxpro.rootvoice.assistant.AssistantState
import kotlinx.coroutines.flow.StateFlow

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    val state: StateFlow<AssistantState> = container.engine.state

    fun send(text: String) = container.engine.submit(text)

    fun retry() = container.engine.retry()

    fun undo(id: Long) = container.engine.undo(id)

    fun confirmShell() = container.engine.confirmShell()

    fun cancelShell() = container.engine.cancelShell()

    fun stopSpeaking() = container.engine.stopSpeaking()

    fun report(message: String) = container.engine.report(message)
}
