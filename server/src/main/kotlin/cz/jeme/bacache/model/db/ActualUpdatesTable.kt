package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.datetime.date
import org.jetbrains.exposed.v1.datetime.timestamp

object ActualUpdatesTable : IntIdTable("actual_updates") {
    val classId = reference(
        "class_id",
        ClassesTable.id,
        onUpdate = ReferenceOption.CASCADE,
        onDelete = ReferenceOption.RESTRICT
    )

    val monday = date("monday")

    val updatedAt = timestamp("updated_at")

    init {
        uniqueIndex("uidx_class_to_week", classId, monday)
    }
}