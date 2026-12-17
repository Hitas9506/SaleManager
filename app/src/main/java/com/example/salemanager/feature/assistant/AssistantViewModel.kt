package com.example.salemanager.feature.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.assistant.AssistantFailure
import com.example.salemanager.domain.assistant.ChatAgent
import com.example.salemanager.domain.assistant.DailyQuota
import com.example.salemanager.domain.assistant.ModelException
import com.example.salemanager.domain.assistant.ModelMessage
import com.example.salemanager.domain.assistant.ModelPart
import com.example.salemanager.domain.assistant.Role
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ChatItem {
    val id: Long

    data class User(
        override val id: Long,
        val text: String,
        val hasImage: Boolean,
        val imageBytes: ByteArray? = null,
    ) : ChatItem

    data class Assistant(
        override val id: Long,
        val text: String,
        val cards: List<SourceCard>,
        val usedFallback: Boolean,
        val failure: AssistantFailure? = null,
    ) : ChatItem
}

data class AssistantUiState(
    val open: Boolean = false,
    val items: List<ChatItem> = emptyList(),
    val loading: Boolean = false,
    val remainingQuota: Int = 0,
    val lastFailure: AssistantFailure? = null,
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val agent: ChatAgent,
    private val cards: SourceCardMapper,
    private val quota: DailyQuota,
) : ViewModel() {

    private var nextId = 1L
    private val history = mutableListOf<ModelMessage>()
    private var activeJob: Job? = null

    private val _state = MutableStateFlow(
        AssistantUiState(remainingQuota = quota.remaining()),
    )
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    fun open() {
        _state.update { it.copy(open = true, remainingQuota = quota.remaining()) }
    }

    fun close() {
        _state.update { it.copy(open = false) }
    }

    fun clear() {
        activeJob?.cancel()
        activeJob = null
        history.clear()
        _state.update {
            it.copy(
                items = emptyList(),
                loading = false,
                lastFailure = null,
                remainingQuota = quota.remaining(),
            )
        }
    }

    fun send(text: String, image: ByteArray?) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && image == null) return
        if (_state.value.loading) return

        val question = trimmed.ifEmpty { IMAGE_ONLY_QUESTION }
        val userItem = ChatItem.User(
            id = nextId++,
            text = question,
            hasImage = image != null,
            imageBytes = image,
        )
        val snapshotHistory = history.takeLast(MAX_HISTORY)

        _state.update { it.copy(items = it.items + userItem, loading = true, lastFailure = null) }

        activeJob = viewModelScope.launch {
            try {
                val answer = agent.ask(question, image, snapshotHistory)
                val mappedCards = answer.sources.mapNotNull { cards.map(it) }
                val assistantItem = ChatItem.Assistant(
                    id = nextId++,
                    text = answer.text,
                    cards = mappedCards,
                    usedFallback = answer.usedFallback,
                    failure = answer.failure,
                )
                history += ModelMessage(Role.USER, listOf(ModelPart.Text(question)))
                history += ModelMessage(Role.MODEL, listOf(ModelPart.Text(answer.text)))
                while (history.size > MAX_HISTORY) {
                    history.removeAt(0)
                }
                _state.update {
                    it.copy(
                        items = it.items + assistantItem,
                        loading = false,
                        remainingQuota = quota.remaining(),
                        lastFailure = answer.failure,
                    )
                }
            } catch (ce: CancellationException) {
                _state.update { it.copy(loading = false, remainingQuota = quota.remaining()) }
                throw ce
            } catch (e: Exception) {
                val failure = (e as? ModelException)?.failure
                val errItem = ChatItem.Assistant(
                    id = nextId++,
                    text = ERROR_TEXT,
                    cards = emptyList(),
                    usedFallback = false,
                    failure = failure,
                )
                _state.update {
                    it.copy(
                        items = it.items + errItem,
                        loading = false,
                        remainingQuota = quota.remaining(),
                        lastFailure = failure,
                    )
                }
            }
        }
    }

    companion object {
        const val IMAGE_ONLY_QUESTION = "Đây là món hàng gì? Tra trong kho giúp tôi."
        const val ERROR_TEXT = "Có lỗi xảy ra, bạn thử lại nhé."
        const val MAX_HISTORY = 10
    }
}
