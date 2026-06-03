package lol.simeon.testify.harness.artifact

internal data class HttpResponse(
    val statusCode: Int,
    val body: String,
)
