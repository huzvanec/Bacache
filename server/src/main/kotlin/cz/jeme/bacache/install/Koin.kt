package cz.jeme.bacache.install

import cz.jeme.bacache.*
import io.ktor.server.application.*
import org.koin.ktor.plugin.Koin

fun Application.configureKoin() {
    install(Koin) {
        modules(
            appModule(this@configureKoin),
            databaseModule,
            httpModule,
            repositoryModule,
            serviceModule
        )
    }
}