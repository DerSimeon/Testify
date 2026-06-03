package lol.simeon.testify.core.serialization

import java.util.UUID
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

public object UuidAsStringSerializer : KSerializer<UUID> {
    public override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("java.util.UUID", PrimitiveKind.STRING)

    public override fun serialize(encoder: Encoder, value: UUID): Unit {
        encoder.encodeString(value.toString())
    }

    public override fun deserialize(decoder: Decoder): UUID = UUID.fromString(decoder.decodeString())
}
