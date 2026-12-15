plugins {
    alias(libs.plugins.kotlin)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktor)
    application
}

application {
    mainClass = "cz.jeme.bacache.ApplicationKt"
}

kotlin {
    jvmToolchain(25)
}

sourceSets {
    create("migrator") {
        val main = sourceSets["main"].output
        val cfg = configurations.runtimeClasspath.get()
        runtimeClasspath += main + cfg
        compileClasspath += main + cfg
    }
}

repositories {
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    mavenCentral()
}

dependencies {
    // Ktor
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)

    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.auth.jwt)
    implementation(libs.ktor.server.rate.limit)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.cors)

    // Serialization
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.serialization.hocon)
    implementation(libs.ktor.serialization.kotlinx.json)

    // Database
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.kotlin.datetime)

    implementation(libs.flyway)
    implementation(libs.flyway.postgresql)

    implementation(libs.postgresql)
    
    // Koin
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.ktor)
    implementation(libs.koin.logger.slf4j)

    implementation(libs.logback.classic)
    implementation(libs.caffeine)
    implementation(libs.java.jwt)
    implementation(libs.jwks.rsa)
    implementation(libs.fastutil)

    // migrator
    "migratorImplementation"(libs.exposed.migration.core)
    "migratorImplementation"(libs.exposed.migration.jdbc)
}

ktor {
    fatJar {
        archiveFileName = "${rootProject.name}-server-${project.version}.jar"
    }
}

tasks {
    "run"(JavaExec::class) {
        val envVars = provider { parseEnv(file("../.env")) }
        doFirst { loadEnv(envVars.get()) }
    }

    shadowJar {
        // https://github.com/flyway/flyway/issues/4170
        mergeServiceFiles {
            include("META-INF/services/**")
            duplicatesStrategy = DuplicatesStrategy.INCLUDE
        }
    }

    withType<Test> {
        useJUnitPlatform()
        testLogging {
            events("passed", "skipped", "failed")
        }
        jvmArgs("-Xshare:off") // hide classpath append warnings
    }

    register<JavaExec>("generateMigration") {
        classpath = sourceSets["migrator"].runtimeClasspath
        mainClass = "cz.jeme.bacache.migrate.MigrationGeneratorKt"
        val envVars = provider { parseEnv(file("../.env")) }
        fun env(key: String) = environment[key] ?: error("Missing environment variable: $key")
        doFirst {
            loadEnv(envVars.get())
            args(
                "jdbc:postgresql://${env("POSTGRES_HOST")}:${env("POSTGRES_PORT")}/${env("POSTGRES_DB")}",
                env("POSTGRES_USER"),
                env("POSTGRES_PASSWORD")
            )
        }
    }
}
