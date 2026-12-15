package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.BacacheClass
import cz.jeme.bacache.model.answer.BacacheClassTimetable
import cz.jeme.bacache.model.answer.error.cause.FieldErrorCause
import cz.jeme.bacache.model.bakalari.BakalariServerException
import cz.jeme.bacache.model.db.ActualLessonsTable
import cz.jeme.bacache.model.db.ActualUpdatesTable
import cz.jeme.bacache.model.db.ClassesTable
import cz.jeme.bacache.service.Syncer
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.util.*
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.koin.ktor.ext.get
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

fun Routing.classRoutes() {
    val db = get<DatabaseRegistry>()
    val settings = get<SystemSettingsService>()
    val syncer = get<Syncer>()

    authenticate("session-jwt") {
        get("/classes/{uuid}") {
            val uuid = parseUuidOrThrow()
            val userUuid = requireUserAuthUuid()

            val studentClass = db.transaction {
                TimetableUtil.Queries.selectClassByUuid(uuid)?.takeIf {
                    hasSchoolAccess(userUuid, it[ClassesTable.schoolId])
                }?.let {
                    BacacheClass(
                        uuid = it[ClassesTable.uuid],
                        abbreviation = it[ClassesTable.abbreviation],
                        name = it[ClassesTable.name],
                    )
                } ?: apiException(
                    HttpStatusCode.NotFound,
                    FieldErrorCause("Class not found")
                )
            }

            call.respond(studentClass)
        }

        get("/classes/{uuid}/timetable/actual/{date}") {
            val classUuid = parseUuidOrThrow()
            val userUuid = requireUserAuthUuid()
            val date: LocalDate = parseDateOrThrow()

            val monday: LocalDate = getWeekDateByDay(date, DayOfWeek.MONDAY)
            val sunday: LocalDate = getWeekDateByDay(date, DayOfWeek.SUNDAY)

            val classRow = db.transaction {
                TimetableUtil.Queries.selectClassByUuid(classUuid)?.takeIf {
                    hasSchoolAccess(userUuid, it[ClassesTable.schoolId])
                } ?: apiException(
                    HttpStatusCode.NotFound,
                    FieldErrorCause("Class not found")
                )
            }

            val classId = classRow[ClassesTable.id]
            val schoolId = classRow[ClassesTable.schoolId]

            val updatedAt: Instant? = db.transaction {
                ActualUpdatesTable.select(ActualUpdatesTable.updatedAt)
                    .where { (ActualUpdatesTable.classId eq classId) and (ActualUpdatesTable.monday eq monday) }
                    .firstOrNull()?.get(ActualUpdatesTable.updatedAt)
            }

            val updateWantedByClient = call.request.queryParameters["update"] == "true"
            val dataOldEnough = updatedAt == null || Clock.System.now() - updatedAt > settings.actualTimetableTtl

            var bakalariOnline: Boolean? = null

            val dataTimestamp: Instant = if (updatedAt == null || (updateWantedByClient && dataOldEnough)) {
                try {
                    syncer.syncActual(
                        schoolId = schoolId.value,
                        weekDate = monday,
                        classBakalariIds = listOf(classRow[ClassesTable.bakalariId])
                    )
                    bakalariOnline = true
                    Clock.System.now()
                } catch (_: BakalariServerException) {
                    bakalariOnline = false
                    updatedAt ?: apiException(
                        HttpStatusCode.BadGateway,
                        "Bakalari server is not available and no data is cached"
                    )
                }
            } else updatedAt

            val timetableResult = TimetableUtil.buildTimetable(
                db = db,
                schoolId = schoolId,
                dayFrom = monday,
                dayTo = sunday,
                timetableRowsWhere = {
                    ActualLessonsTable.classId eq classId
                }
            )

            call.respond(
                BacacheClassTimetable(
                    bakalariOnline = bakalariOnline,
                    studentClass = BacacheClass(
                        uuid = classRow[ClassesTable.uuid],
                        abbreviation = classRow[ClassesTable.abbreviation],
                        name = classRow[ClassesTable.name]
                    ),
                    days = timetableResult.days,
                    earliestStart = timetableResult.lessonList.minOfOrNull { it.start },
                    latestEnd = timetableResult.lessonList.maxOfOrNull { it.end },
                    dataTimestamp = dataTimestamp
                )
            )
        }
    }
}