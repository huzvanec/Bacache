package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import kotlin.uuid.Uuid

object RoomsTable : IntIdTable("rooms") {
    val bakalariId = text("bakalari_id").uniqueIndex()

    val uuid = uuid("uuid").uniqueIndex()

    val abbreviation = text("abbreviation").nullable()

    val name = text("name").nullable().default(null)
}