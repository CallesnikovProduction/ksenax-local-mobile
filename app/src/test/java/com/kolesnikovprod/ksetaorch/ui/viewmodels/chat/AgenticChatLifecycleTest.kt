package com.kolesnikovprod.ksetaorch.ui.viewmodels.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.kolesnikovprod.ksetaorch.communication.tools.policy.KsenaxPolicyContext
import com.kolesnikovprod.ksetaorch.communication.work.turn.*
import com.kolesnikovprod.ksetaorch.ui.controllers.KsenaxAgentRuntimeController
import com.kolesnikovprod.ksetaorch.ui.viewmodels.chat.agentic.KsenaxAgenticChatViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

/** Проверяет допуск, уход с экрана и повторную доставку без Android и моделей.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AgenticChatLifecycleTest {
    private fun checkChat(block: suspend TestScope.(ViewModelStore) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try { block(store) } finally { store.clear(); runCurrent(); Dispatchers.resetMain() }
    }

    private class TestRuntime : KsenaxAgentTurnRuntime {
        val inputs = mutableListOf<String>()
        var result: KsenaxAgentTurnResult = KsenaxAgentTurnResult.Clarification("Готово к уточнению.")
        override suspend fun prepare() = Unit
        override suspend fun handleUserText(text: String, policyContext: KsenaxPolicyContext,
            onStage: suspend (KsenaxAgentTurnStage) -> Unit): KsenaxAgentTurnResult {
            inputs += text
            return result
        }
    }

    private fun vm(store: ViewModelStore, repository: com.kolesnikovprod.ksetaorch.storage.chat.domain.OKxChatRepository, runtime: TestRuntime,
        verifier: com.kolesnikovprod.ksetaorch.ui.controllers.modelvalidation.KsenaxModelIntegrityVerifier = ChatTestVerifier(), saved: SavedStateHandle = SavedStateHandle()): KsenaxAgenticChatViewModel {
        val controller = object : KsenaxAgentRuntimeController {
            override suspend fun initializeWorkspace(workspaceTreeUri: String?, workspaceDisplayPath: String) = Result.success(Unit)
            override suspend fun createCoordinator(workspaceTreeUri: String?, workspaceDisplayPath: String) =
                Result.success<KsenaxAgentTurnRuntime>(runtime)
        }
        return KsenaxAgenticChatViewModel(null, null, "test", saved, repository, controller, verifier, "Test")
            .also { store.put("agentic", it) }
    }

    @Test fun `stop during final persistence retains the already observed tool result`() = checkChat { store ->
        val stored = ChatTestRepository()
        var finalWrites = 0
        val repository = object : com.kolesnikovprod.ksetaorch.storage.chat.domain.OKxChatRepository by stored {
            override suspend fun appendMessage(chatId: Long, message: com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredMessage): Long {
                if (message.isFinalAgenticStep && finalWrites++ == 0) awaitCancellation()
                return stored.appendMessage(chatId, message)
            }
        }
        val runtime = TestRuntime().apply {
            result = KsenaxAgentTurnResult.ToolExecution(emptyList(),
                com.kolesnikovprod.ksetaorch.communication.tools.driver.KsenaxToolOrchestrationResult(
                    listOf(com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolResult.Success("1", "torch_on", "Фонарик включён.")),
                    emptyList(), emptyList()))
        }
        val vm = vm(store, repository, runtime)
        vm.onInputTextChanged("A"); vm.onSendClick(); advanceUntilIdle()
        vm.onStopTurn(); runCurrent()
        assertEquals("Фонарик включён.", stored.chats.value.single().messages.last().text)
        assertFalse(vm.uiState.value.isRunning)
    }

    @Test fun `verification exception becomes visible failure instead of stuck loading`() = checkChat { store ->
        val runtime = TestRuntime()
        val verifier = object : com.kolesnikovprod.ksetaorch.ui.controllers.modelvalidation.KsenaxModelIntegrityVerifier {
            override fun isVerifiedInCurrentSession() = false
            override suspend fun verifyOnce(onStageChanged: (com.kolesnikovprod.ksetaorch.ui.controllers.modelvalidation.KsenaxGemmaVerificationStage) -> Unit):
                com.kolesnikovprod.ksetaorch.ui.controllers.modelvalidation.KsenaxGemmaVerificationResult = error("verification IO failed")
        }
        val vm = vm(store, ChatTestRepository(), runtime, verifier)
        vm.onEnter("A"); advanceUntilIdle()
        assertTrue(vm.uiState.value.modelGateState is com.kolesnikovprod.ksetaorch.ui.viewmodels.chat.basic.KsenaxBasicModelGateState.Failure)
        assertTrue(vm.uiState.value.errorMessage.orEmpty().contains("verification IO failed"))
        assertTrue(runtime.inputs.isEmpty())
    }

    @Test fun `send is reserved before suspended message persistence`() = checkChat { store ->
        val repository = ChatTestRepository().apply { writeBarrier = CompletableDeferred() }
        val runtime = TestRuntime()
        val vm = vm(store, repository, runtime)
        vm.onInputTextChanged("A"); vm.onSendClick(); advanceUntilIdle()
        assertTrue(vm.uiState.value.isRunning)
        vm.onInputTextChanged("B"); vm.onSendClick(); runCurrent()
        assertEquals(1, repository.userWritesStarted)
        repository.writeBarrier!!.complete(Unit); advanceUntilIdle()
        assertEquals(listOf("A"), runtime.inputs)
    }

    @Test fun `new chat cancels a pending verification before navigation`() = checkChat { store ->
        val verifier = ChatTestVerifier().apply { barrier = CompletableDeferred() }
        val runtime = TestRuntime()
        val vm = vm(store, ChatTestRepository(), runtime, verifier)
        vm.onEnter("A"); runCurrent()
        vm.onNewChatClick(); verifier.barrier!!.complete(Unit); advanceUntilIdle()
        assertTrue(runtime.inputs.isEmpty())
        assertNull(vm.uiState.value.transientUserText)
    }

    @Test fun `recreated destination never replays its initial command`() = checkChat { store ->
        val saved = SavedStateHandle()
        val repository = ChatTestRepository()
        val runtime = TestRuntime()
        vm(store, repository, runtime, saved = saved).onEnter("A"); advanceUntilIdle()
        store.clear(); runCurrent()
        vm(store, repository, runtime, saved = saved).onEnter("A"); advanceUntilIdle()
        assertEquals(listOf("A"), runtime.inputs)
    }

    @Test fun `stop during persistence keeps draft and clears unsaved transient`() = checkChat { store ->
        val repository = ChatTestRepository().apply { writeBarrier = CompletableDeferred() }
        val runtime = TestRuntime()
        val vm = vm(store, repository, runtime)
        vm.onInputTextChanged("A"); vm.onSendClick(); advanceUntilIdle()
        vm.onStopTurn(); runCurrent()
        assertFalse(vm.uiState.value.isRunning)
        assertNull(vm.uiState.value.transientUserText)
        assertEquals("A", vm.uiState.value.inputText)
        assertTrue(runtime.inputs.isEmpty())
    }
}
