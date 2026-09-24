package cz.jeme.bacache

import cz.jeme.bacache.repository.SystemSettingsRepository
import cz.jeme.bacache.service.InviteService
import cz.jeme.bacache.service.JwtService
import cz.jeme.bacache.service.SchedulerService
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.service.TurnstileService
import cz.jeme.bacache.service.sync.SyncerService
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val repositoryModule = module {
    singleOf(::SystemSettingsRepository)
}

val serviceModule = module {
    singleOf(::SystemSettingsService)
    singleOf(::TurnstileService)
    singleOf(::SyncerService)
    singleOf(::SchedulerService)
    singleOf(::JwtService)
    singleOf(::InviteService)
}

val httpModule = module {
    single {
        HttpClient(CIO) {
            install(ContentNegotiation) {
                json(Json {
                    encodeDefaults = true
                    ignoreUnknownKeys = true
                })
            }
        }
    } bind HttpClient::class
}