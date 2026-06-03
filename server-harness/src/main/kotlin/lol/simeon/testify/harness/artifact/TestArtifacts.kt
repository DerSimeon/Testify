package lol.simeon.testify.harness.artifact

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Per-test artifact writer used for logs, transcripts, traces, and diagnostic metadata.
 */
public class TestArtifacts(
    /** Root directory for this test's artifacts. */
    public val root: Path,
) {
    init {
        Files.createDirectories(root)
    }

    /** Resolves [name] under [root]. */
    public fun path(name: String): Path = root.resolve(name)

    /** Appends [line] to a UTF-8 artifact file named [name]. */
    public fun append(name: String, line: String): Unit {
        Files.createDirectories(root)
        Files.writeString(
            path(name),
            "$line${System.lineSeparator()}",
            StandardCharsets.UTF_8,
            java.nio.file.StandardOpenOption.CREATE,
            java.nio.file.StandardOpenOption.APPEND,
        )
    }
}
