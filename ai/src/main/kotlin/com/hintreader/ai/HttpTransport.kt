package com.hintreader.ai

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class HttpRequest(val method: String, val url: String, val headers: Map<String, String>, val body: String?)

/** [headers] keys are lowercase. */
data class HttpResponse(val status: Int, val headers: Map<String, String>, val body: String) {
    fun header(name: String): String? = headers[name.lowercase()]
}

/** Sends one HTTP request; throws [IOException] when there is no response at all. */
fun interface HttpTransport {
    fun send(request: HttpRequest): HttpResponse
}

/** [HttpURLConnection]: on the JVM and on Android, no extra library. */
class UrlConnectionTransport(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 60_000,
) : HttpTransport {
    override fun send(request: HttpRequest): HttpResponse {
        val connection = URL(request.url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = request.method
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.instanceFollowRedirects = true
            for ((name, value) in request.headers) connection.setRequestProperty(name, value)
            if (request.body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(request.body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            val body = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            val headers = connection.headerFields.orEmpty()
                .filterKeys { it != null }
                .mapKeys { it.key.lowercase() }
                .mapValues { it.value.joinToString(", ") }
            return HttpResponse(status, headers, body)
        } finally {
            connection.disconnect()
        }
    }
}
