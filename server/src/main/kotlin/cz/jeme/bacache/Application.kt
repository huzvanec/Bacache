package cz.jeme.bacache

import cz.jeme.bacache.model.db.OAuthStateTable
import cz.jeme.bacache.routing.classRoutes
import cz.jeme.bacache.routing.googleAuthRoutes
import cz.jeme.bacache.routing.rootRoutes
import cz.jeme.bacache.routing.userRoutes
import cz.jeme.bacache.service.SchedulerService
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.service.sync.SyncerService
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

fun Application.module() {
    installPlugins()

    get<DatabaseRegistry>().initialize()

    // cache all setting values
    get<SystemSettingsService>().forceFetchAll()

    // routing
    routing {
        rootRoutes()
        classRoutes()
        googleAuthRoutes()
        userRoutes()
    }

    val scheduler = get<SchedulerService>()
    val syncer = get<SyncerService>()

    scheduler.runTaskTimer(runAfter = 5.seconds, runEvery = 24.hours) {
        syncer.syncPermanent()
    }

    scheduler.runTaskTimer(runAfter = 1.hours, runEvery = 24.hours) {
        syncer.syncActual()
    }

//    scheduler.runTask(runAfter = 1.seconds) {
//        syncer.syncActual(
//            classIds = listOf("04", "ZQ")
//        )
//    }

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

//    get<InviteService>().generateInviteToken(
//        "javorekl@ceskolipska.cz",
//        settings.invitationTokenTtl
//    )
//    get<InviteService>().generateInviteToken(
//        "kutinovaa@ceskolipska.cz",
//        settings.invitationTokenTtl
//    )
//    get<InviteService>().generateInviteToken(
//        "stritezskyj@ceskolipska.cz",
//        settings.invitationTokenTtl
//    )
//        get<InviteService>().generateInviteToken(
//        "lukas.xdcz@gmail.com",
//        settings.invitationTokenTtl
//    )
}
