package cz.jeme.bacache.install

import io.ktor.server.application.*


fun Application.installPlugins() {
    configureKoin()

    configureSerialization()
    configureRateLimit()
    configureAuth()
    configureCors()
    configureStatusPages()
}