package lol.simeon.testify.harness.artifact

import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.harness.platform.TestifyPlatform

@OptIn(TestifyPreview::class)
internal fun TestifyPlatform.paperFillProject(): String =
    when (this) {
        TestifyPlatform.PAPER -> "paper"
        TestifyPlatform.FOLIA -> "folia"
        TestifyPlatform.VELOCITY -> "velocity"
        TestifyPlatform.PURPUR,
        TestifyPlatform.SPIGOT,
        TestifyPlatform.EXTERNAL,
        -> error("$this is not distributed through PaperMC Fill.")
    }
