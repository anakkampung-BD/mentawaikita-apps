package com.obill.app.data.remote

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/** Menerima string atau number JSON sebagai String. */
object FlexibleStringSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val el = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> el.content.trim().takeIf { it.isNotEmpty() }
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: String?) {
        val jsonEncoder = encoder as? JsonEncoder
        if (jsonEncoder != null) {
            if (value == null) jsonEncoder.encodeJsonElement(JsonNull)
            else jsonEncoder.encodeJsonElement(JsonPrimitive(value))
        } else if (value != null) {
            encoder.encodeString(value)
        }
    }
}

/** Menerima number JSON (int/double) atau string angka. */
object FlexibleDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): Double? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeDouble()
        return when (val el = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> el.doubleOrNull
                ?: el.longOrNull?.toDouble()
                ?: el.content.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: Double?) {
        val jsonEncoder = encoder as? JsonEncoder
        if (jsonEncoder != null) {
            if (value == null) jsonEncoder.encodeJsonElement(JsonNull)
            else jsonEncoder.encodeJsonElement(JsonPrimitive(value))
        } else if (value != null) {
            encoder.encodeDouble(value)
        }
    }
}

/**
 * Menerima number, string angka ("1"), atau boolean (true/false) sebagai Int?.
 * Dipakai untuk flag server yang bisa bertipe `0/1` (paket) atau boolean.
 */
object FlexibleIntSerializer : KSerializer<Int?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeInt()
        return when (val el = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> when {
                el.isString -> {
                    val c = el.content.trim()
                    when {
                        c.equals("true", ignoreCase = true) -> 1
                        c.equals("false", ignoreCase = true) -> 0
                        else -> c.toIntOrNull() ?: c.toDoubleOrNull()?.toInt()
                    }
                }
                else -> el.booleanOrNull?.let { if (it) 1 else 0 }
                    ?: el.longOrNull?.toInt()
                    ?: el.doubleOrNull?.toInt()
            }
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: Int?) {
        val jsonEncoder = encoder as? JsonEncoder
        if (jsonEncoder != null) {
            if (value == null) jsonEncoder.encodeJsonElement(JsonNull)
            else jsonEncoder.encodeJsonElement(JsonPrimitive(value))
        } else if (value != null) {
            encoder.encodeInt(value)
        }
    }
}

/**
 * Menerima boolean JSON (true/false), angka (0/1), atau string sebagai Boolean?.
 * Dipakai untuk `diskon_aktif` / `b1g1` yang di submit_sale bertipe boolean.
 */
object FlexibleBooleanSerializer : KSerializer<Boolean?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleBoolean", PrimitiveKind.BOOLEAN)

    override fun deserialize(decoder: Decoder): Boolean? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeBoolean()
        return when (val el = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> when {
                el.isString -> when (el.content.trim().lowercase()) {
                    "true", "1", "yes", "ya" -> true
                    "false", "0", "no", "tidak" -> false
                    else -> null
                }
                else -> el.booleanOrNull
                    ?: el.longOrNull?.let { it != 0L }
                    ?: el.doubleOrNull?.let { it != 0.0 }
            }
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: Boolean?) {
        val jsonEncoder = encoder as? JsonEncoder
        if (jsonEncoder != null) {
            if (value == null) jsonEncoder.encodeJsonElement(JsonNull)
            else jsonEncoder.encodeJsonElement(JsonPrimitive(value))
        } else if (value != null) {
            encoder.encodeBoolean(value)
        }
    }
}
