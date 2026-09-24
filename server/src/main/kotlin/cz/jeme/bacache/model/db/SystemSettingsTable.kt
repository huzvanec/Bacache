package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object SystemSettingsTable : IntIdTable("system_settings") {
    val key = text("key").uniqueIndex()
    val value = text("value")
}
