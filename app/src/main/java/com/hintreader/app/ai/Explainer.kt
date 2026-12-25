package com.hintreader.app.ai

import android.util.Log
import android.util.LruCache
import com.hintreader.ai.AiEndpoint
import com.hintreader.ai.AiError
import com.hintreader.ai.AiResult
import com.hintreader.ai.ChatClient
import com.hintreader.ai.ExplainPrompt
import com.hintreader.app.settings.isSetUp
import com.hintreader.dict.SentenceContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** An AI explanation of a word in its sentence, and the model that gave it. */
data class Explanation(val text: String, val model: String)

/** What the dictionary sheet shows for "Translate" (B-61). */
sealed interface ExplainState {
    data object Ready : ExplainState
    data object Loading : ExplainState
    data class Answered(val explanation: Explanation) : ExplainState
    data class Failed(val error: AiError) : ExplainState
}

/**
 * Asks the AI server set up in Settings to translate and explain a word in its sentence
 * ([ExplainPrompt]). Answers are cached for the process by word, sentence and model, so
 * reopening a word costs no request; the history keeps them across runs.
 */
class Explainer(
    private val endpoint: Flow<AiEndpoint>,
    private val clientFor: (AiEndpoint) -> ChatClient = { ChatClient(it) },
) {
    private val cache = LruCache<String, Explanation>(100)

    /** Whether a server is set up: without one "Translate" is not offered. */
    val available: Flow<Boolean> = endpoint.map { it.isSetUp }.distinctUntilChanged()

    suspend fun explain(context: SentenceContext, title: String, authors: String): AiResult<Explanation> {
        val server = endpoint.first()
        if (!server.isSetUp) return AiResult.Failure(AiError.InvalidUrl)
        val key = "${server.model}\u0000${context.word}\u0000${context.text}"
        cache.get(key)?.let { return AiResult.Success(it, 0) }
        val messages = ExplainPrompt.messages(context.text, context.wordStart, context.wordEnd, title, authors)
        val result = withContext(Dispatchers.IO) { clientFor(server).complete(messages) }
        // Status and timing only: the sentence and the answer are the reader's.
        Log.i(TAG, if (result is AiResult.Success) "Explained in ${result.elapsedMs} ms" else "Explain failed: ${(result as AiResult.Failure).error::class.simpleName}")
        return when (result) {
            is AiResult.Success -> {
                val explanation = Explanation(ExplainPrompt.clean(result.value), server.model)
                if (explanation.text.isEmpty()) return AiResult.Failure(AiError.BadResponse("empty answer"))
                cache.put(key, explanation)
                AiResult.Success(explanation, result.elapsedMs)
            }
            is AiResult.Failure -> result
        }
    }

    private companion object {
        const val TAG = "Explain"
    }
}
