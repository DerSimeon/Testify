package lol.simeon.testify.protocol.exception

public class UnsupportedOnlineModeException :
    ProtocolException("The server requested online-mode encryption. Testify v1 supports offline/local servers only.")
