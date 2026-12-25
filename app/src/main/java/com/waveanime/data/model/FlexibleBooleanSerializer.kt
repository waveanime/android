package com.waveanime.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Deserializes boolean flags returned by the API whether encoded as JSON booleans (true/false)
 * or MySQL tinyint integers (1/0).
 */
object FlexibleBooleanSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleBoolean", PrimitiveKind.BOOLEAN)

    override fun deserialize(decoder: Decoder): Boolean {
        val jsonDecoder = decoder as? JsonDecoder
        if (jsonDecoder != null) {
            val element = jsonDecoder.decodeJsonElement()
            val primitive = element as? JsonPrimitive ?: return false
            primitive.booleanOrNull?.let { return it }
            primitive.intOrNull?.let { return it != 0 }
            return primitive.content.equals("true", ignoreCase = true) || primitive.content == "1"
        }
        return decoder.decodeBoolean()
    }

    override fun serialize(encoder: Encoder, value: Boolean) {
        encoder.encodeBoolean(value)
    }
}

fun formatEpisodeNumber(number: Double): String {
    val asLong = number.toLong()
    return if (number == asLong.toDouble()) asLong.toString() else number.toString()
}
