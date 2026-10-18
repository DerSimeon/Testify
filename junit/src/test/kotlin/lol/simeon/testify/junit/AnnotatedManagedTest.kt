package lol.simeon.testify.junit

import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.platform.TestifyPlatform

@TestifyServer(
    lifecycle = ServerLifecycle.MANAGED,
    platform = TestifyPlatform.PURPUR,
    version = "26.1.2",
    plugins = ["Plugin.jar"],
    downloadServer = false,
    serverBuild = "42",
    userAgent = "TestifyTests/1.0",
    runOnce = true,
    workDir = "build/testify-server/shared-fixture",
    minRam = "256M",
    maxRam = "768M",
    aikarFlags = false,
    javaArgs = ["-Dtestify.test=true"],
    resetActions = [ResetAction.DELETE_WORLD, ResetAction.DELETE_PLAYER_DATA],
    serverProperties = ["level-type=minecraft:flat", "motd=a=b"],
)
class AnnotatedManagedTest
