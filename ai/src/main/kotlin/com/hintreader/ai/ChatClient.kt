package com.hintreader.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Where to send requests: any server with the OpenAI-style chat-completions API.
 *
 * @property baseUrl as the reader typed it; see [BaseUrl.normalize].
 * @property apiKey sent as a Bearer token; empty for servers without keys (a local model).
 * @property model the model name the server expects.
 */
data class AiEndpoint(val baseUrl: String, val apiKey: String, val model: String) {
    /** Never shows the key (logs, crash reports). */
    override fun toString() = "AiEndpoint(baseUrl=$baseUrl, model=$model, key=${if (apiKey.isEmpty()) "none" else "set"})"
}

data class ChatMessage(val role: Role, val content: String) {
    enum class Role(val wire: String) { System("system"), User("user"), Assistant("assistant") }
}

/** Why a request failed, in terms the settings screen and the sheet can explain. */
sealed interface AiError {
    /** The base URL cannot be used (not http/https, no host). */
    data object InvalidUrl : AiError

    /** HTTP 401/403: wrong or revoked key, or no access to the model. */
    data class Unauthorized(val message: String?) : AiError

    /** HTTP 429: a request or token limit was reached. [retryAfterSeconds] when the server says. */
    data class RateLimited(val retryAfterSeconds: Long?, val message: String?) : AiError

    /** HTTP 404: wrong base URL or unknown model; for the model list, a server without one. */
    data class NotFound(val message: String?) : AiError

    /** Any other HTTP error status. */
    data class Http(val status: Int, val message: String?) : AiError

    /** No connection: no network, unknown host, refused, TLS failure. */
    data class Network(val message: String?) : AiError

    data object Timeout : AiError

    /** The server answered 2xx with something that is not a chat completion (or an empty one). */
    data class BadResponse(val message: String) : AiError
}

sealed interface AiResult<out T> {
    data class Success<T>(val value: T, val elapsedMs: Long) : AiResult<T>
    data class Failure(val error: AiError) : AiResult<Nothing>
}

/**
 * A client for one [AiEndpoint]. Blocking (network): call off the main thread.
 *
 * Requests carry only `model` and `messages`: parameters such as `max_tokens` or `temperature`
 * are named or restricted differently across providers and models, and the defaults suit
 * short answers.
 */
class ChatClient(private val endpoint: AiEndpoint, private val http: HttpTransport = UrlConnectionTransport()) {

    /** Sends [messages] and returns the text of the first choice. */
    fun complete(messages: List<ChatMessage>): AiResult<String> {
        val body = buildJsonObject {
            put("model", endpoint.model)
            putJsonArray("messages") {
                for (m in messages) addJsonObject {
                    put("role", m.role.wire)
                    put("content", m.content)
                }
            }
        }
        return send("POST", "chat/completions", body.toString()) { json -> answerText(json) }
    }

    /** The model names the server offers (`GET /models`), sorted. */
    fun listModels(): AiResult<List<String>> = send("GET", "models", null) { json ->
        val data = (json as? JsonObject)?.get("data") as? JsonArray ?: return@send null
        data.mapNotNull { ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull }
            // Gemini lists "models/gemini-2.5-flash" but documents the bare name for chat.
            .map { it.removePrefix("models/") }
            .distinct()
            .sorted()
    }

    private fun <T> send(method: String, path: String, body: String?, parse: (JsonElement) -> T?): AiResult<T> {
        val base = BaseUrl.normalize(endpoint.baseUrl) ?: return AiResult.Failure(AiError.InvalidUrl)
        val headers = buildMap {
            put("Accept", "application/json")
            if (body != null) put("Content-Type", "application/json")
            if (endpoint.apiKey.isNotEmpty()) put("Authorization", "Bearer ${endpoint.apiKey}")
        }
        val started = System.nanoTime()
        val response = try {
            http.send(HttpRequest(method, "$base/$path", headers, body))
        } catch (e: SocketTimeoutException) {
            return AiResult.Failure(AiError.Timeout)
        } catch (e: IOException) {
            return AiResult.Failure(AiError.Network(redact(e.message)))
        }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        if (response.status !in 200..299) return AiResult.Failure(httpError(response))
        // The parser accepts a bare word as a primitive: an HTML page from a proxy is not JSON.
        val json = runCatching { Json.parseToJsonElement(response.body) }.getOrNull()?.takeIf { it is JsonObject || it is JsonArray }
            ?: return AiResult.Failure(AiError.BadResponse("not JSON"))
        val value = parse(json) ?: return AiResult.Failure(AiError.BadResponse(errorMessage(json) ?: "unexpected answer"))
        return AiResult.Success(value, elapsedMs)
    }

    private fun httpError(response: HttpResponse): AiError {
        val message = runCatching { errorMessage(Json.parseToJsonElement(response.body)) }.getOrNull()
            ?: response.body.trim().take(200).ifEmpty { null }
        val safe = redact(message)
        return when (response.status) {
            401, 403 -> AiError.Unauthorized(safe)
            404 -> AiError.NotFound(safe)
            429 -> AiError.RateLimited(response.header("retry-after")?.trim()?.toLongOrNull(), safe)
            else -> AiError.Http(response.status, safe)
        }
    }

    /**
     * Some providers echo the key in error messages. Real keys are long; a short test key
     * ("limit") would blank ordinary words of the message.
     */
    private fun redact(message: String?): String? =
        if (message == null || endpoint.apiKey.length < 8) message else message.replace(endpoint.apiKey, "•••")

    companion object {
        /** `choices[0].message.content`: a string, or a list of text parts. Null when there is no text. */
        internal fun answerText(json: JsonElement): String? {
            val choice = ((json as? JsonObject)?.get("choices") as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
            val content = (choice["message"] as? JsonObject)?.get("content") ?: return null
            val text = when (content) {
                is JsonPrimitive -> content.contentOrNull
                is JsonArray -> content.mapNotNull { ((it as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull }.joinToString("")
                else -> null
            }
            return text?.trim()?.ifEmpty { null }
        }

        /** The error text of the usual shapes: `{error: {message}}`, `{error: "…"}`, `[{error: …}]`, `{message}`, `{detail}`. */
        internal fun errorMessage(json: JsonElement): String? {
            val obj = when (json) {
                is JsonObject -> json
                is JsonArray -> json.firstOrNull() as? JsonObject
                else -> null
            } ?: return null
            fun text(e: JsonElement?): String? = (e as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            val error = obj["error"]
            return (error as? JsonObject)?.let { text(it["message"]) }
                ?: text(error)
                ?: text(obj["message"])
                ?: text(obj["detail"])
        }
    }
}

object BaseUrl {
    /**
     * The base URL without trailing slashes or a pasted endpoint path (`…/v1/chat/completions` →
     * `…/v1`); null when it is not an http(s) URL with a host.
     */
    fun normalize(input: String): String? {
        var url = input.trim().trimEnd('/')
        for (suffix in listOf("/chat/completions", "/completions", "/models")) {
            if (url.endsWith(suffix, ignoreCase = true)) url = url.dropLast(suffix.length).trimEnd('/')
        }
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.host.isNullOrEmpty()) return null
        return url
    }

    /** True for plain-http URLs: the key and the text travel unencrypted. */
    fun isUnencrypted(input: String): Boolean = input.trim().startsWith("http://", ignoreCase = true)
}

/** Base URLs of well-known OpenAI-compatible services, offered as suggestions only. */
data class KnownServer(val name: String, val baseUrl: String) {
    companion object {
        val ALL = listOf(
            KnownServer("Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai"),
            KnownServer("OpenRouter", "https://openrouter.ai/api/v1"),
            KnownServer("Mistral", "https://api.mistral.ai/v1"),
            KnownServer("Groq", "https://api.groq.com/openai/v1"),
            KnownServer("DeepSeek", "https://api.deepseek.com/v1"),
            KnownServer("OpenAI", "https://api.openai.com/v1"),
        )
    }
}
