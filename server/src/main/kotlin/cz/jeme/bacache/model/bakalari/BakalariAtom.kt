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
    val groupBakalariIds: List<String>,
    @SerialName("SubjectId")
    val subjectBakalariId: String?,
    @SerialName("RoomId")
    val roomBakalariId: String?,
    @SerialName("TeacherId")
    val teacherBakalariId: String?,
    @SerialName("IsLastRoomLesson")
    val isLastRoomLesson: Boolean,
    @SerialName("CycleIds")
    val cycleBakalariIds: List<String>,
    @SerialName("Theme")
    val topic: String? = null
) {
    val duration by lazy { durationMinutes.minutes }
}