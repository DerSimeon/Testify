package lol.simeon.testify.harness.platform

import lol.simeon.testify.core.annotation.TestifyPreview

public enum class TestifyPlatform {
    PAPER,
    PURPUR,
    @TestifyPreview
    SPIGOT,
    @TestifyPreview
    FOLIA,
    @TestifyPreview
    VELOCITY,
    EXTERNAL,
}
