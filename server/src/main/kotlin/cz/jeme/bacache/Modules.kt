package cz.jeme.bacache

import cz.jeme.bacache.repository.SystemSettingsRepository
import cz.jeme.bacache.service.*
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.config.*
import kotlinx.serialization.json.Json
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

fun appModule(app: Application) = module {
    single { app } bind Application::class
    single { app.environment } bind ApplicationEnvironment::class
    single { app.environment.config } bind ApplicationConfig::class
}

val databaseModule = module {
    single {
        val config = get<ApplicationConfig>()
        DatabaseRegistry(
            url = config.property("db.url").getString(),
            driver = config.property("db.driver").getString(),
            user = config.property("db.user").getString(),
            password = config.property("db.password").getString(),
            placeholders = DatabaseRegistry.Placeholders(
                legacySchoolName = config.property("legacy.school_name").getString(),
                legacyBakalariUrl = config.property("legacy.bakalari_base_url").getString(),
                legacyBakalariFirstRefreshToken = config.property("legacy.bakalari_first_refresh_token").getString(),
                legacyBakalariClassIds = config.property("legacy.bakalari_class_ids").getString()
            )
        )
    }
}

val repositoryModule = module {
    singleOf(::SystemSettingsRepository)
}

val serviceModule = module {
    singleOf(::SystemSettingsService)
    singleOf(::TurnstileService)
    singleOf(::SchedulerService)
    singleOf(::JwtService)
    singleOf(::InviteService)
    singleOf(::Syncer)
    singleOf(::ConfigService)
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