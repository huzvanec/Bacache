@file:OptIn(ExperimentalSerializationApi::class)

package cz.jeme.bacache.model.config

import com.typesafe.config.ConfigFactory
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.hocon.Hocon
import kotlinx.serialization.hocon.decodeFromConfig
import java.net.URI
import java.net.URISyntaxException
import kotlin.io.path.Path

fun parseBakalariUrl(raw: String): URI {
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

fun readSchoolsConfig(path: String): SchoolsConfig {
    val cfgPath = Path(path)
    val cfgFile = cfgPath.toFile()

    if (!cfgFile.isFile)
        throw IllegalArgumentException("Config file not found: ./$cfgPath\nAbs: ${cfgFile.absolutePath}")

    val config = ConfigFactory.parseFile(cfgFile).resolve()
    val schoolsCfg = try {
        Hocon.decodeFromConfig<SchoolsConfig>(config)
    } catch (e: SerializationException) {
        throw IllegalArgumentException("Failed to parse schools config (${cfgFile.absolutePath})", e)
    }

    val legacySchools = schoolsCfg.schools.filter { it.legacy }
    require(legacySchools.size <= 1) {
        "At most one school may have legacy = true, found ${legacySchools.size}: " +
                legacySchools.joinToString { "'${it.name}'" }
    }

    return schoolsCfg
}
