package cz.jeme.bacache.model.answer

import cz.jeme.bacache.model.bakalari.DayType
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BacacheDay(
    val date: LocalDate,
    @SerialName("day_type")
    @Serializable(with = DayType.BacacheSerializer::class)
    val dayType: DayType,
    @SerialName("day_description")
    val dayDescription: String?,
    @SerialName("day_of_week")
    val dayOfWeek: DayOfWeek,
    val lessons: Collection<Collection<Collection<BacacheLesson>>>
)