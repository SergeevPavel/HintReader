package com.hintreader.ai

import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

/** The client against a local HTTP server: requests as sent, answers and errors as parsed. */
class ChatClientTest {
    private lateinit var server: HttpServer
    private var status = 200
    private var responseBody = ""
    private var responseHeaders = mapOf<String, String>()
    private var delayMs = 0L
    private val requests = mutableListOf<Recorded>()

    private data class Recorded(val method: String, val path: String, val authorization: String?, val contentType: String?, val body: String)

    private val base get() = "http://127.0.0.1:${server.address.port}/v1"

    @Before
    fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests += Recorded(
                exchange.requestMethod,
                exchange.requestURI.path,
                exchange.requestHeaders.getFirst("Authorization"),
                exchange.requestHeaders.getFirst("Content-Type"),
                exchange.requestBody.readBytes().toString(Charsets.UTF_8),
            )
            if (delayMs > 0) Thread.sleep(delayMs)
            responseHeaders.forEach { (k, v) -> exchange.responseHeaders.add(k, v) }
            val bytes = responseBody.toByteArray()
            exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            if (bytes.isNotEmpty()) exchange.responseBody.use { it.write(bytes) }
            exchange.close()
        }
        server.start()
    }

    @After
    fun stop() = server.stop(0)

    private fun client(key: String = "sk-secret-key", model: String = "test-model", baseUrl: String = base, transport: HttpTransport = UrlConnectionTransport()) =
        ChatClient(AiEndpoint(baseUrl, key, model), transport)

    private val hello = listOf(ChatMessage(ChatMessage.Role.System, "Be brief."), ChatMessage(ChatMessage.Role.User, "Привет?"))

    @Test
    fun completionSendsModelMessagesAndKey() {
        responseBody = """{"choices":[{"index":0,"message":{"role":"assistant","content":" привет \n"}}]}"""
        val result = client().complete(hello)
        assertEquals("привет", (result as AiResult.Success).value)
        val request = requests.single()
        assertEquals("POST", request.method)
        assertEquals("/v1/chat/completions", request.path)
        assertEquals("Bearer sk-secret-key", request.authorization)
        assertEquals("application/json", request.contentType)
        val json = Json.parseToJsonElement(request.body) as JsonObject
        assertEquals(setOf("model", "messages"), json.keys)
        assertEquals("test-model", json["model"]!!.jsonPrimitive.content)
        val messages = json["messages"] as JsonArray
        assertEquals(listOf("system", "user"), messages.map { (it as JsonObject)["role"]!!.jsonPrimitive.content })
        assertEquals("Привет?", (messages[1] as JsonObject)["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun noAuthorizationHeaderWithoutKey() {
        responseBody = """{"choices":[{"message":{"content":"ok"}}]}"""
        client(key = "").complete(hello)
        assertNull(requests.single().authorization)
    }

    @Test
    fun contentAsListOfParts() {
        responseBody = """{"choices":[{"message":{"content":[{"type":"text","text":"при"},{"type":"text","text":"вет"}]}}]}"""
        assertEquals("привет", (client().complete(hello) as AiResult.Success).value)
    }

    @Test
    fun emptyOrMissingContentIsBadResponse() {
        responseBody = """{"choices":[{"message":{"content":null}}]}"""
        assertTrue((client().complete(hello) as AiResult.Failure).error is AiError.BadResponse)
        responseBody = """{"choices":[]}"""
        assertTrue((client().complete(hello) as AiResult.Failure).error is AiError.BadResponse)
        responseBody = "<html>proxy</html>"
        assertEquals(AiError.BadResponse("not JSON"), (client().complete(hello) as AiResult.Failure).error)
    }

    @Test
    fun wrongKeyIsUnauthorizedWithTheServersMessageAndNoKey() {
        status = 401
        responseBody = """{"error":{"message":"Incorrect API key provided: sk-secret-key","type":"invalid_request_error"}}"""
        val error = (client().complete(hello) as AiResult.Failure).error
        assertEquals(AiError.Unauthorized("Incorrect API key provided: •••"), error)
    }

    @Test
    fun shortKeyDoesNotBlankWordsOfTheMessage() {
        status = 429
        responseBody = """{"error":{"message":"Rate limit reached"}}"""
        assertEquals(AiError.RateLimited(null, "Rate limit reached"), (client(key = "limit").complete(hello) as AiResult.Failure).error)
    }

    @Test
    fun limitReachedIsRateLimitedWithRetryAfter() {
        status = 429
        responseHeaders = mapOf("Retry-After" to "37")
        responseBody = """[{"error":{"code":429,"message":"Quota exceeded","status":"RESOURCE_EXHAUSTED"}}]"""
        assertEquals(AiError.RateLimited(37, "Quota exceeded"), (client().complete(hello) as AiResult.Failure).error)
    }

    @Test
    fun otherStatusesKeepStatusAndMessage() {
        status = 404
        responseBody = """{"error":"model not found"}"""
        assertEquals(AiError.NotFound("model not found"), (client().complete(hello) as AiResult.Failure).error)
        status = 500
        responseBody = "upstream failed"
        assertEquals(AiError.Http(500, "upstream failed"), (client().complete(hello) as AiResult.Failure).error)
        status = 400
        responseBody = """{"detail":"bad model"}"""
        assertEquals(AiError.Http(400, "bad model"), (client().complete(hello) as AiResult.Failure).error)
    }

    @Test
    fun slowServerIsTimeout() {
        delayMs = 1_500
        responseBody = """{"choices":[{"message":{"content":"late"}}]}"""
        val result = client(transport = UrlConnectionTransport(readTimeoutMs = 300)).complete(hello)
        assertEquals(AiError.Timeout, (result as AiResult.Failure).error)
    }

    @Test
    fun noServerIsNetworkError() {
        val port = server.address.port
        server.stop(0)
        val result = client(baseUrl = "http://127.0.0.1:$port/v1").complete(hello)
        assertTrue((result as AiResult.Failure).error is AiError.Network)
    }

    @Test
    fun invalidUrlIsNotSent() {
        assertEquals(AiError.InvalidUrl, (client(baseUrl = "api.example.com/v1").complete(hello) as AiResult.Failure).error)
        assertEquals(AiError.InvalidUrl, (client(baseUrl = "").listModels() as AiResult.Failure).error)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun modelListIsSortedWithoutGeminiPrefix() {
        responseBody = """{"object":"list","data":[{"id":"models/gemini-2.5-flash","object":"model"},{"id":"alpha"},{"id":"alpha"},{"object":"model"}]}"""
        val result = client().listModels()
        assertEquals(listOf("alpha", "gemini-2.5-flash"), (result as AiResult.Success).value)
        assertEquals("GET", requests.single().method)
        assertEquals("/v1/models", requests.single().path)
        assertNull(requests.single().contentType)
    }

    @Test
    fun baseUrlNormalisation() {
        assertEquals("https://api.example.com/v1", BaseUrl.normalize("  https://api.example.com/v1/ "))
        assertEquals("https://api.example.com/v1", BaseUrl.normalize("https://api.example.com/v1/chat/completions"))
        assertEquals("https://api.example.com/v1", BaseUrl.normalize("https://api.example.com/v1/models/"))
        assertEquals("http://192.168.1.5:11434/v1", BaseUrl.normalize("http://192.168.1.5:11434/v1"))
        assertNull(BaseUrl.normalize("api.example.com/v1"))
        assertNull(BaseUrl.normalize("ftp://example.com"))
        assertNull(BaseUrl.normalize("https://"))
        assertTrue(BaseUrl.isUnencrypted("HTTP://host/v1"))
        assertFalse(BaseUrl.isUnencrypted("https://host/v1"))
    }

    @Test
    fun endpointToStringHidesTheKey() {
        assertFalse(AiEndpoint("https://x/v1", "sk-secret-key", "m").toString().contains("secret"))
    }
}
