package lol.simeon.testify.protocol.exception

import lol.simeon.testify.core.model.DisconnectReason

public class ServerDisconnectException(
    public val reason: DisconnectReason,
) : ProtocolException("Server disconnected the bot: ${reason.message}")
