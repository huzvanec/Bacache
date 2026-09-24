package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.dao.id.IdTable
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.datetime.timestampWithTimeZone

object RefreshTokenTable : IdTable<Int>("refresh_token") {
    override val id = integer("id").entityId()
        .check("ensure_single_refresh_token") { it eq 1 }

    override val primaryKey = PrimaryKey(id)

    val refreshToken = text("refresh_token")

    val updatedAt = timestampWithTimeZone("updated_at")
}
