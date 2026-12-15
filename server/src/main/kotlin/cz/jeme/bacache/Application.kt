package cz.jeme.bacache

import cz.jeme.bacache.install.installPlugins
import cz.jeme.bacache.model.db.OAuthStateTable
import cz.jeme.bacache.routing.*
import cz.jeme.bacache.service.ConfigService
import cz.jeme.bacache.service.SchedulerService
import cz.jeme.bacache.service.Syncer
import cz.jeme.bacache.service.SystemSettingsService
import io.ktor.server.application.*
import io.ktor.server.netty.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.koin.ktor.ext.get
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

fun main(args: Array<String>) {
    EngineMain.main(args)
}

@Suppress("unused")
fun Application.module() {
    installPlugins()

    get<DatabaseRegistry>().initialize()

    // cache all setting values
    get<SystemSettingsService>().forceFetchAll()

    val configService = get<ConfigService>()
    configService.loadSchools()

    // routing
    routing {
        rootRoutes()
        classRoutes()
        googleAuthRoutes()
        userRoutes()
        teacherRoutes()
        roomRoutes()
        schoolRoutes()
    }

    val scheduler = get<SchedulerService>()
    val syncer = get<Syncer>()

    scheduler.runTaskTimer(runAfter = 5.seconds, runEvery = 24.hours) {
        syncer.syncPermanentAll()
    }

    scheduler.runTaskTimer(runAfter = 1.hours, runEvery = 24.hours) {
        syncer.syncActualAll()
    }

    val db = get<DatabaseRegistry>()
    val settings = get<SystemSettingsService>()

    scheduler.runTaskTimer(runEvery = 25.hours) {
        db.transaction {
            val deleteFromCreatedAt = Clock.System.now() - settings.pendingLoginTtl

            OAuthStateTable.deleteWhere {
                createdAt lessEq deleteFromCreatedAt
            }
        }
    }
}
