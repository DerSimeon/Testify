package lol.simeon.testify.protocol.codec

internal const val BYTE_MASK = 0xFF
internal const val BYTE_BITS = 8
internal const val INT_BYTE_1 = 8
internal const val INT_BYTE_2 = 16
internal const val INT_BYTE_3 = 24
internal const val SEGMENT_BITS = 0x7F
internal const val CONTINUE_BIT = 0x80
internal const val VARINT_SHIFT = 7
internal const val VARINT_MAX_BITS = 35
internal const val VARLONG_MAX_BITS = 70
internal const val MAX_STRING_BYTES = 32767
internal const val POSITION_X_SHIFT = 38
internal const val POSITION_Z_SHIFT = 12
internal const val POSITION_XZ_MASK = 0x3FFFFFFL
internal const val POSITION_Y_MASK = 0xFFFL
internal val LONG_SHIFTS = listOf(56, 48, 40, 32, 24, 16, 8, 0)
