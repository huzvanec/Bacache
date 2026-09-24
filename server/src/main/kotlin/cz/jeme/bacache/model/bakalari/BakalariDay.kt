package cz.jeme.bacache.model.bakalari

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariDay(
    @SerialName("DayOfWeek")
    val dayOfWeekNumber: Int,
    @SerialName("DayType")
    val dayType: DayType,
    @SerialName("DayDescription")
    val dayDescription: String?,
    @SerialName("Date")
    @Serializable(with = OffsetDateTimeToLocalDateSerializer::class)
    val date: LocalDate,
    @SerialName("Atoms")
    val atoms: List<BakalariAtom>
) {
    val dayOfWeek by lazy { DayOfWeek(dayOfWeekNumber) }
}