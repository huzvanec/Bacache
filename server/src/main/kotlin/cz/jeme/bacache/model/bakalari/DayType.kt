package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.postgresql.util.PGobject

@Serializable(with = DayType.BakalariSerializer::class)
enum class DayType(val bakalariName: String) {
    WORK_DAY("WorkDay"),
    WEEKEND("Weekend"),
    CELEBRATION("Celebration"),
    HOLIDAY("Holiday"),
    DIRECTOR_DAY("DirectorDay"),
    UNDEFINED("Undefined");

    companion object {
        val fromDb = { value: Any ->
            val stringValue: String = when (value) {
                is PGobject -> value.value ?: ""
                else -> value.toString()
            }
            DayType.valueOf(stringValue)
        }

        val toDb = { value: DayType ->
            PGobject().apply {
                type = "daytype"
                this.value = value.name
            }
        }
    }

    object BakalariSerializer : KSerializer<DayType> {
        override val descriptor = PrimitiveSerialDescriptor("DayType", PrimitiveKind.STRING)

        override fun serialize(encoder: Encoder, value: DayType) {
            encoder.encodeString(value.bakalariName)
        }

        override fun deserialize(decoder: Decoder): DayType {
            val name = decoder.decodeString()
            return entries.firstOrNull { it.bakalariName == name } ?: UNDEFINED
        }
    }

    object BacacheSerializer : KSerializer<DayType> {
        override val descriptor = PrimitiveSerialDescriptor("DayType", PrimitiveKind.STRING)

        override fun serialize(encoder: Encoder, value: DayType) {
            encoder.encodeString(value.name)
        }

        override fun deserialize(decoder: Decoder): DayType {
            val name = decoder.decodeString()
            return entries.firstOrNull { it.name == name } ?: UNDEFINED
        }
    }
}