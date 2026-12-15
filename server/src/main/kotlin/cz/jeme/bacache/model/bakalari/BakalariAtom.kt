package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.minutes

@Serializable
data class BakalariAtom(
    @SerialName("HourId")
    val hourId: Int,
    @SerialName("Start")
    val minutesFromMidnight: Int,
    @SerialName("Duration")
    val durationMinutes: Int,
    @SerialName("GroupIds")
    val groupBakalariIds: List<BakalariId>,
    @SerialName("SubjectId")
    val subjectBakalariId: BakalariId?,
    @SerialName("RoomId")
    val roomBakalariId: BakalariId?,
    @SerialName("TeacherId")
    val teacherBakalariId: BakalariId?,
    @SerialName("IsLastRoomLesson")
    val isLastRoomLesson: Boolean,
    @SerialName("CycleIds")
    val cycleBakalariIds: List<BakalariId>,
    @SerialName("Theme")
    val topic: String? = null
) {
    val duration by lazy { durationMinutes.minutes }
}