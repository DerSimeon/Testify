package lol.simeon.testify.harness.artifact

import java.net.URI
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.config.ServerDownloadConfig

internal class PaperFillDownloadProvider(
    private val httpClient: ServerArtifactHttpClient = ServerArtifactHttpClient(),
) : ServerDownloadProvider {
    override fun resolve(config: ManagedServerConfig): ResolvedServerArtifact {
        val project = config.platform.paperFillProject()
        val buildsUri = config.artifacts.download.paperBaseUrl.resolve(
            "/v3/projects/$project/versions/${config.version.id}/builds",
        )
        val response = httpClient.getJson(buildsUri, config.artifacts.download.userAgent)
        check(response.statusCode in SUCCESS_STATUS_CODES) {
            "PaperMC Fill returned HTTP ${response.statusCode} for $project ${config.version.id}."
        }
        val builds = parseBuilds(response.body, project, config.version.id)
        val build = selectBuild(builds, config)
        val downloadUrl = build.downloadUrl ?: error(
            "PaperMC Fill build ${build.id} for $project ${config.version.id} has no server:default download.",
        )
        val downloadUri = buildsUri.resolve(downloadUrl)
        return ResolvedServerArtifact(downloadUri, "$project-${config.version.id}-${build.id}.jar")
    }

    private fun parseBuilds(body: String, project: String, version: String): List<PaperBuild> {
        val parsed = json.parseToJsonElement(body)
        if (parsed is JsonObject && parsed["ok"]?.jsonPrimitive?.content == "false") {
            val message = parsed["message"]?.jsonPrimitive?.content ?: "Unknown PaperMC Fill error"
            error("PaperMC Fill failed for $project $version: $message")
        }
        require(parsed is JsonArray) {
            "PaperMC Fill returned an unexpected builds response for $project $version."
        }
        return parsed.map(::parseBuild)
    }

    private fun parseBuild(element: JsonElement): PaperBuild {
        val build = element.jsonObject
        val id = build["id"]?.jsonPrimitive?.content
            ?: build["number"]?.jsonPrimitive?.content
            ?: error("PaperMC Fill build response is missing an id.")
        val channel = build["channel"]?.jsonPrimitive?.content.orEmpty()
        val downloadUrl = build["downloads"]
            ?.jsonObject
            ?.get(SERVER_DOWNLOAD_KEY)
            ?.jsonObject
            ?.get("url")
            ?.jsonPrimitive
            ?.content
        return PaperBuild(id = id, channel = channel, downloadUrl = downloadUrl)
    }

    private fun selectBuild(builds: List<PaperBuild>, config: ManagedServerConfig): PaperBuild =
        if (config.artifacts.download.latestBuildRequested) {
            builds.firstOrNull { it.channel.equals(config.artifacts.download.channel, ignoreCase = true) }
                ?: error(
                    "No ${config.artifacts.download.channel} build exists for " +
                        "${config.platform} ${config.version.id}.",
                )
        } else {
            builds.firstOrNull { it.id == config.artifacts.download.build }
                ?: error(
                    "Build ${config.artifacts.download.build} does not exist for " +
                        "${config.platform} ${config.version.id}.",
                )
        }

    private companion object {
        private const val SERVER_DOWNLOAD_KEY = "server:default"
        private val json = Json { ignoreUnknownKeys = true }
        private val SUCCESS_STATUS_CODES = 200..299
    }
}
