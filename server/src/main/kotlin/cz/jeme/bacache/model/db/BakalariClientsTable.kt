package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.datetime.timestamp

object BakalariClientsTable : IntIdTable("bakalari_clients") {
    val url = text("url").uniqueIndex()
    val refreshToken = text("refresh_token").nullable()
    val refreshTokenUpdatedAt = timestamp("refresh_token_updated_at").nullable()
}