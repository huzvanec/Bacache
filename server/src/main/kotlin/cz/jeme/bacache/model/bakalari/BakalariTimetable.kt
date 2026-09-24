package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariTimetable(
    @SerialName("Hours")
    @Serializable(with = BakalariHour.Serializer.List::class)
    val hours: List<BakalariHour>,
    @SerialName("Cycles")
    @Serializable(with = BakalariCycle.Serializer.List::class)
    val cycles: List<BakalariCycle>,
    @SerialName("Rooms")
    @Serializable(with = BakalariRoom.Serializer.List::class)
    val rooms: List<BakalariRoom>,
    @SerialName("Teachers")
    @Serializable(with = BakalariTeacher.Serializer.List::class)
    val teachers: List<BakalariTeacher>,
    @SerialName("Subjects")
    @Serializable(with = BakalariSubject.Serializer.List::class)
    val subjects: List<BakalariSubject>,
    @SerialName("Groups")
    @Serializable(with = BakalariGroup.Serializer.List::class)
    val groups: List<BakalariGroup>,
    @SerialName("Classes")
    @Serializable(with = BakalariClass.Serializer.List::class)
    val classes: List<BakalariClass>,
    @SerialName("Days")
    val days: List<BakalariDay>
)