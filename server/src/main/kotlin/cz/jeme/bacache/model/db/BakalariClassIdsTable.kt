package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.Table

object BakalariClassIdsTable : Table("bakalari_class_ids") {
    val bakalariId = text("bakalari_id").uniqueIndex()

    override val primaryKey = PrimaryKey(bakalariId)
}