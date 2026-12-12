package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.LongIdTable
import org.jetbrains.exposed.v1.datetime.time
import org.postgresql.util.PGobject

enum class ChangeType {
    CANCELLED,
    ADDED,
    REMOVED,
    ROOM_CHANGED,
    SUBSTITUTION;

    companion object {
        val fromDb = { value: Any ->
            val stringValue: String = when (value) {
                is PGobject -> value.value ?: ""
                else -> value.toString()
            }
            valueOf(stringValue)
        }

        val toDb = { value: ChangeType ->
            PGobject().apply {
                type = "changetype"
                this.value = value.name
            }
        }
    }
}

object ActualLessonsTable : LongIdTable("actual_lessons") {
    val hourNumber = integer("hour_number")

    val schoolId = reference(
        "school_id", SchoolsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val dayId = reference(
        "day_id", DaysTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val classId = reference(
        "class_id", ClassesTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val subjectId = reference(
        "subject_id", SubjectsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    ).nullable()

    val roomId = reference(
        "room_id", RoomsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    ).nullable()

    val teacherId = reference(
        "teacher_id",
        TeachersTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    ).nullable()

    val singleGroupId = reference(
        "single_group_id",
        GroupsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    ).nullable()

    val startTime = time("start_time")
    val endTime = time("end_time")

    val isLastRoomLesson = bool("is_last_room_lesson")

    val topic = text("topic").nullable().default(null)

    val changeType = customEnumeration(
        "change_type",
        "changetype",
        fromDb = ChangeType.fromDb,
        toDb = ChangeType.toDb
    ).nullable().default(null)

    val changeDescription = text("change_description").nullable().default(null)
}
