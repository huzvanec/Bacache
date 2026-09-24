package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object PermanentLessonMultigroupsTable : IntIdTable("permanent_lesson_multigroups") {
    val groupId = reference(
        "group_id",
        GroupsTable,
        onDelete = ReferenceOption.CASCADE,
        onUpdate = ReferenceOption.CASCADE
    )

    val permanentLessonId = reference(
        "permanent_lesson_id",
        PermanentLessonsTable,
        onDelete = ReferenceOption.CASCADE,
        onUpdate = ReferenceOption.CASCADE
    )
}