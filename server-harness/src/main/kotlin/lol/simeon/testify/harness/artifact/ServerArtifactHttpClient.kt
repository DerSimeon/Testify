package lol.simeon.testify.harness.artifact

import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal class ServerArtifactHttpClient {
    fun getJson(uri: URI, userAgent: String): HttpResponse {
        val connection = open(uri, userAgent)
        val statusCode = connection.responseCode
        val stream = if (statusCode in SUCCESS_STATUS_CODES) {
            connection.inputStream
        } else {
            connection.errorStream ?: connection.inputStream
        }
        val body = stream.use { input -> input.readBytes().toString(StandardCharsets.UTF_8) }
        return HttpResponse(statusCode, body)
    }

    fun download(uri: URI, target: Path, userAgent: String) {
        val connection = open(uri, userAgent)
        val statusCode = connection.responseCode
        check(statusCode in SUCCESS_STATUS_CODES) {
            "Download failed with HTTP $statusCode from $uri."
        }
        Files.createDirectories(target.parent)
        val temporary = target.resolveSibling("${target.fileName}.tmp")
        connection.inputStream.use { input ->
            Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING)
        }
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun open(uri: URI, userAgent: String): HttpURLConnection =
        (uri.toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = READ_TIMEOUT_MILLIS
            setRequestProperty("User-Agent", userAgent)
        }

    private companion object {
        private const val CONNECT_TIMEOUT_MILLIS = 10_000
        private const val READ_TIMEOUT_MILLIS = 30_000
        private val SUCCESS_STATUS_CODES = 200..299
    }
}
