package cz.jeme.bacache.service

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.config.SchoolsConfig
import cz.jeme.bacache.model.config.parseBakalariUrl
import cz.jeme.bacache.model.config.readSchoolsConfig
import cz.jeme.bacache.model.db.BakalariClientsTable
import cz.jeme.bacache.model.db.SchoolsTable
import cz.jeme.bacache.util.upsertAndGetId
import io.ktor.server.config.*
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insertIgnoreAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import kotlin.uuid.Uuid

class ConfigService(
    private val db: DatabaseRegistry,
    private val cfg: ApplicationConfig,
    private val syncer: Syncer
) {
    fun loadSchools(): SchoolsConfig {
        val schoolsCfg = readSchoolsConfig(cfg.property("config.schools").getString())

        val schoolIds = db.transaction {
            schoolsCfg.schools.map { school ->
                val bakalariUrl = parseBakalariUrl(school.bakalari.url)
                val bakalariClientId = BakalariClientsTable.insertIgnoreAndGetId {
                    it[BakalariClientsTable.url] = bakalariUrl.toString()
                } ?: BakalariClientsTable.select(BakalariClientsTable.id)
                    .where { BakalariClientsTable.url eq bakalariUrl.toString() }
                    .limit(1).single()[BakalariClientsTable.id]

                val schoolId = SchoolsTable.upsertAndGetId(
                    SchoolsTable.bakalariClientId,
                    onUpdateExclude = listOf(SchoolsTable.uuid)
                ) {
                    it[SchoolsTable.bakalariClientId] = bakalariClientId
                    it[SchoolsTable.name] = school.name
                    it[SchoolsTable.uuid] = Uuid.random()
                }

                schoolId.value
            }
        }

        schoolsCfg.schools.zip(schoolIds).forEach { (school, schoolId) ->
            syncer.createClient(
                schoolId = schoolId,
                bakalariUrl = parseBakalariUrl(raw = school.bakalari.url),
                firstRefreshToken = school.bakalari.firstRefreshToken,
                classIds = school.bakalari.classIds
            )
        }

        return schoolsCfg
    }
}