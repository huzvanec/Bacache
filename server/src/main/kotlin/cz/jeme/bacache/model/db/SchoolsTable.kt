package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object SchoolsTable : IntIdTable("schools") {
    val bakalariClientId = reference(
        "bakalari_client_id",
        BakalariClientsTable.id,
        onUpdate = ReferenceOption.CASCADE,
        onDelete = ReferenceOption.RESTRICT
    ).uniqueIndex()
    val name = text("name")
    val uuid = uuid("uuid").uniqueIndex()
}