package mobile.caloriecounter.data.remote.off

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class ProductResponseDto(
    val status: Int = 0,
    val product: ProductDto? = null,
)

@Serializable
data class SearchResponseDto(
    val count: Int = 0,
    val hits: List<ProductDto> = emptyList(),
)

@Serializable
data class ProductDto(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @Serializable(with = BrandsSerializer::class)
    val brands: String? = null,
    val nutriments: NutrimentsDto? = null,
    @SerialName("image_front_url") val imageFrontUrl: String? = null,
)

@Serializable
data class NutrimentsDto(
    @SerialName("energy-kcal_100g")
    @Serializable(with = LenientDoubleSerializer::class)
    val energyKcal100g: Double? = null,
    @SerialName("energy-kj_100g")
    @Serializable(with = LenientDoubleSerializer::class)
    val energyKj100g: Double? = null,
    @SerialName("proteins_100g")
    @Serializable(with = LenientDoubleSerializer::class)
    val proteins100g: Double? = null,
    @SerialName("carbohydrates_100g")
    @Serializable(with = LenientDoubleSerializer::class)
    val carbohydrates100g: Double? = null,
    @SerialName("fat_100g")
    @Serializable(with = LenientDoubleSerializer::class)
    val fat100g: Double? = null,
)

object BrandsSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Brands", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String? {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeString()
        return when (element) {
            is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
                .joinToString(",")
            is JsonPrimitive -> element.takeIf { it.isString }?.content
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: String?) {
        val jsonEncoder = encoder as? JsonEncoder
        when {
            jsonEncoder != null -> jsonEncoder.encodeJsonElement(JsonPrimitive(value))
            value != null -> encoder.encodeString(value)
            else -> throw IllegalArgumentException("BrandsSerializer cannot write null outside JSON")
        }
    }
}

object LenientDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LenientDouble", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): Double? {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeDouble()
        if (element is JsonNull || element !is JsonPrimitive) return null
        return element.content.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    override fun serialize(encoder: Encoder, value: Double?) {
        val jsonEncoder = encoder as? JsonEncoder
        when {
            jsonEncoder != null -> jsonEncoder.encodeJsonElement(JsonPrimitive(value))
            value != null -> encoder.encodeDouble(value)
            else -> throw IllegalArgumentException("LenientDoubleSerializer cannot write null outside JSON")
        }
    }
}
