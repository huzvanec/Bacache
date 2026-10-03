package cz.jeme.bacache.install

import io.ktor.server.application.*
import io.ktor.server.plugins.cors.routing.*
import org.slf4j.LoggerFactory
import java.lang.invoke.MethodHandles

private val logger = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass())

fun Application.configureCors() {
    val hosts = environment.config.property("settings.cors_hosts").getString().split(',')

    install(CORS) {
        parseCorsHosts(hosts).forEach { (host, schemes) ->
            allowHost(host, schemes)
        }

        anyMethod()

        allowCredentials = true
    }
}

/**
 * Converts entry ("https://example.com") to host => list of schemes.
 */
private fun parseCorsHosts(hosts: List<String>): Map<String, List<String>> =
    hosts.mapNotNull {
        if (!it.contains("://")) {
            logger.warn("CORS host missing scheme: '$it', skipping.")
            return@mapNotNull null
        }
        it.split("://")
    }.groupBy(
        keySelector = { it[1] },
        valueTransform = { it[0] }
    )
 