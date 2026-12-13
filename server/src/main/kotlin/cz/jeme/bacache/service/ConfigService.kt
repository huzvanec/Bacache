@file:OptIn(ExperimentalSerializationApi::class)

package cz.jeme.bacache.service

import com.typesafe.config.ConfigFactory
import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.config.SchoolsConfig
import cz.jeme.bacache.model.db.BakalariClientsTable
import cz.jeme.bacache.model.db.SchoolsTable
import cz.jeme.bacache.util.upsertAndGetId
import io.ktor.server.config.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.hocon.Hocon
import kotlinx.serialization.hocon.decodeFromConfig
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insertIgnoreAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import java.net.URI
import java.net.URISyntaxException
import kotlin.io.path.Path
import kotlin.uuid.Uuid

private fun parseBakalariUrl(raw: String): URI {
    val uri = try {
        URI(raw)
    } catch (e: URISyntaxException) {
        throw IllegalArgumentException("Invalid Bakalari URL syntax: '$raw'", e)
    }

    require(uri.scheme.equals("https", ignoreCase = true)) { "Bakalari URL must use HTTPs" }
    require(!uri.host.isNullOrBlank()) { "Bakalari URL must contain a host" }
    require(uri.userInfo == null) { "URL must not contain username and password: '$raw'" }
    require(uri.rawQuery == null && uri.rawFragment == null) { "URL must not contain query: '$raw'" }

    return uri
}

class ConfigService(
    private val db: DatabaseRegistry,
    private val cfg: ApplicationConfig,
    private val syncer: Syncer
) {
    fun loadSchools(): SchoolsConfig {
        val cfgPath = Path(cfg.property("config.schools").getString())
        val cfgFile = cfgPath.toFile()

        if (!cfgFile.isFile)
            throw IllegalArgumentException("Config file not found: ./$cfgPath\nAbs: ${cfgFile.absolutePath}")

        val config = ConfigFactory.parseFile(cfgFile).resolve()
        val schoolsCfg = try {
            Hocon.decodeFromConfig<SchoolsConfig>(config)
        } catch (e: SerializationException) {
            throw IllegalArgumentException("Failed to parse schools config (${cfgFile.absolutePath})", e)
        }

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