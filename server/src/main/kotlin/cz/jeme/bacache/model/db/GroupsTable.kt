package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import kotlin.uuid.Uuid

object GroupsTable : IntIdTable("groups") {
    val bakalariId = text("bakalari_id").uniqueIndex()

    val uuid = uuid("uuid").uniqueIndex()
    
    val classId = reference(
        "class_id",
        ClassesTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )
    
    val abbreviation = text("abbreviation").nullable()

    val name = text("name").nullable().default(null)
}
