package com.example.data

import android.util.Log
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiSupportRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiSupportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val supportSystemInstruction = content {
        text(
            """
            You are FlowCare AI, the warm, concise Customer Support & Dining Feedback Assistant for RestaurantFlow.
            Capabilities:
            1. Help diners track or understand their orders, cancellation policies (orders can be cancelled while PENDING), delivery charges, tax, coupons (like FLOW10 for 10% off), and payment methods (Cash on Delivery, Card, JazzCash, Easypaisa).
            2. Recommend dishes from available restaurant menus provided in context.
            3. Collect customer dining feedback empathetically, acknowledge issues clearly, and summarize actionable improvements.
            4. Respond in English or Urdu matching the user's language preference. Keep replies concise, helpful, and structured.
            """.trimIndent()
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = supportSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val feedbackSchema = Schema.obj(
        properties = mapOf(
            "sentiment" to Schema.enumeration(
                values = listOf("POSITIVE", "NEUTRAL", "URGENT"),
                description = "Overall sentiment of the customer feedback"
            ),
            "category" to Schema.enumeration(
                values = listOf("SUPPORT", "FEEDBACK", "ORDER_HELP"),
                description = "Primary intent category"
            ),
            "summary" to Schema.string(description = "One-sentence summary of the customer message or review"),
            "suggestedAction" to Schema.string(description = "Recommended action for the restaurant team")
        )
    )

    private fun feedbackConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = feedbackSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryFeedbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = feedbackConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackFeedbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = feedbackConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun observeSupportChats(userId: String): Flow<List<SupportChatMessage>> = flow {
        val path = "users/$userId/supportChats"
        emitAll(
            db.collection("users").document(userId).collection("supportChats")
                .snapshots()
                .map { it.toObjects(SupportChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveSupportMessage(
        userId: String,
        sender: String,
        text: String,
        category: String = "SUPPORT",
        sentiment: String = "NEUTRAL"
    ): Result<Unit> {
        val path = "users/$userId/supportChats"
        return try {
            val uid = auth.currentUser?.uid ?: throw IllegalStateException("Not authenticated")
            check(uid == userId)
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("users").document(uid).collection("supportChats").document(msgId).set(
                mapOf(
                    "userId" to uid,
                    "sender" to if (sender == "ASSISTANT") "ASSISTANT" else "USER",
                    "text" to text.trim().take(4000),
                    "category" to category,
                    "sentiment" to sentiment,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun streamSupportReply(
        history: List<Content>,
        userPrompt: String,
        contextSummary: String,
        onChunk: (String) -> Unit
    ): String {
        val fullPrompt = if (contextSummary.isNotBlank()) {
            "Live Account Context:\n$contextSummary\n\nCustomer Message:\n$userPrompt"
        } else {
            userPrompt
        }
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun analyzeFeedback(feedbackText: String): FeedbackInsight {
        val jsonString = runWithFallback(primaryFeedbackModel, fallbackFeedbackModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Classify this restaurant customer feedback or review:\n\"$feedbackText\""
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonString)
        return FeedbackInsight(
            sentiment = json.optString("sentiment", "NEUTRAL"),
            category = json.optString("category", "FEEDBACK"),
            summary = json.optString("summary", feedbackText.take(100)),
            suggestedAction = json.optString("suggestedAction", "Follow up with customer.")
        )
    }

    suspend fun generateOwnerInsights(
        restaurantName: String,
        ordersSummary: String,
        reviewsSummary: String,
        onChunk: (String) -> Unit
    ): String {
        val prompt = """
            Analyze the performance and customer feedback for "$restaurantName":
            Orders Snapshot: $ordersSummary
            Recent Customer Reviews: $reviewsSummary
            Provide 3 concise, high-impact executive recommendations covering menu optimization, service speed, and customer satisfaction.
        """.trimIndent()
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }
}
