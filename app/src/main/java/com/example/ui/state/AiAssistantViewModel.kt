package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiSupportRepository
import com.example.data.FeedbackInsight
import com.example.data.OperationsRepository
import com.example.data.SupportChatMessage
import com.example.data.UiState
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AiAssistantVM"

class AiAssistantViewModel(
    private val aiRepo: AiSupportRepository,
    private val opsRepo: OperationsRepository,
    private val currentUserId: String,
    private val currentUserName: String
) : ViewModel() {

    val chatHistoryState: StateFlow<UiState<List<SupportChatMessage>>> =
        aiRepo.observeSupportChats(currentUserId)
            .map<List<SupportChatMessage>, UiState<List<SupportChatMessage>>> { list ->
                UiState.Success(list.sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE })
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing support chats", root)
                emit(UiState.Error(root.message ?: "Failed to load chat history"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _aiCallState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val aiCallState: StateFlow<UiState<String>> = _aiCallState.asStateFlow()

    private val _lastFeedbackInsight = MutableStateFlow<FeedbackInsight?>(null)
    val lastFeedbackInsight: StateFlow<FeedbackInsight?> = _lastFeedbackInsight.asStateFlow()

    private val _ownerInsightsState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val ownerInsightsState: StateFlow<UiState<String>> = _ownerInsightsState.asStateFlow()

    private val _reviewSubmissionStatus = MutableStateFlow<String?>(null)
    val reviewSubmissionStatus: StateFlow<String?> = _reviewSubmissionStatus.asStateFlow()

    fun clearReviewStatus() {
        _reviewSubmissionStatus.value = null
    }

    fun sendSupportPrompt(
        userText: String,
        contextSummary: String,
        existingMessages: List<SupportChatMessage>
    ) {
        val trimmed = userText.trim()
        if (trimmed.isBlank()) return

        viewModelScope.launch {
            _aiCallState.value = UiState.Loading
            _streamingReply.value = null
            try {
                // Persist user turn first
                aiRepo.saveSupportMessage(
                    userId = currentUserId,
                    sender = "USER",
                    text = trimmed,
                    category = "SUPPORT",
                    sentiment = "NEUTRAL"
                )

                val history = existingMessages.takeLast(12).map { msg ->
                    content(if (msg.sender == "ASSISTANT") "model" else "user") {
                        text(msg.text)
                    }
                }

                val fullReply = aiRepo.streamSupportReply(
                    history = history,
                    userPrompt = trimmed,
                    contextSummary = contextSummary,
                    onChunk = { partial ->
                        _streamingReply.value = partial
                    }
                )

                if (fullReply.isBlank()) {
                    _aiCallState.value = UiState.Error("FlowCare AI returned an empty response.")
                    _streamingReply.value = null
                    return@launch
                }

                // Classify customer feedback/support intent asynchronously using structured JSON
                val insight = try {
                    aiRepo.analyzeFeedback(trimmed)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (insight != null) {
                    _lastFeedbackInsight.value = insight
                }

                aiRepo.saveSupportMessage(
                    userId = currentUserId,
                    sender = "ASSISTANT",
                    text = fullReply,
                    category = insight?.category ?: "SUPPORT",
                    sentiment = insight?.sentiment ?: "NEUTRAL"
                )

                _streamingReply.value = null
                _aiCallState.value = UiState.Success(fullReply)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI support timed out", e)
                _streamingReply.value = null
                _aiCallState.value = UiState.Error("AI response timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI support error", e)
                _streamingReply.value = null
                _aiCallState.value = UiState.Error(e.localizedMessage ?: "AI Assistant unavailable.")
            }
        }
    }

    fun submitReviewWithAiTag(
        restaurantId: String,
        rating: Int,
        comment: String
    ) {
        val trimmed = comment.trim()
        if (trimmed.length < 2) {
            _reviewSubmissionStatus.value = "Please enter at least 2 characters."
            return
        }
        viewModelScope.launch {
            _aiCallState.value = UiState.Loading
            try {
                val insight = try {
                    aiRepo.analyzeFeedback(trimmed)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Sentiment tag fallback due to AI error: ${e.message}")
                    null
                }
                if (insight != null) {
                    _lastFeedbackInsight.value = insight
                }
                val sentimentTag = insight?.sentiment ?: if (rating >= 4) "POSITIVE" else "NEUTRAL"
                val res = opsRepo.submitReview(
                    restaurantId = restaurantId,
                    authorName = currentUserName,
                    rating = rating,
                    comment = trimmed,
                    aiSentimentTag = sentimentTag
                )
                _aiCallState.value = UiState.Success("")
                _reviewSubmissionStatus.value = res.fold(
                    onSuccess = {
                        if (insight != null) {
                            "Review posted • AI classified as ${insight.sentiment}: ${insight.summary}"
                        } else {
                            "Review posted!"
                        }
                    },
                    onFailure = { it.localizedMessage ?: "Failed to submit review" }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun generateOwnerInsights(
        restaurantName: String,
        ordersSummary: String,
        reviewsSummary: String
    ) {
        viewModelScope.launch {
            _ownerInsightsState.value = UiState.Loading
            try {
                val full = aiRepo.generateOwnerInsights(
                    restaurantName = restaurantName,
                    ordersSummary = ordersSummary,
                    reviewsSummary = reviewsSummary,
                    onChunk = { partial ->
                        _ownerInsightsState.value = UiState.Success(partial)
                    }
                )
                if (full.isBlank()) {
                    _ownerInsightsState.value = UiState.Error("No insights generated.")
                } else {
                    _ownerInsightsState.value = UiState.Success(full)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Owner insights timed out", e)
                _ownerInsightsState.value = UiState.Error("Insights timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Owner insights failed", e)
                _ownerInsightsState.value = UiState.Error(e.localizedMessage ?: "Failed to generate AI insights.")
            }
        }
    }
}
