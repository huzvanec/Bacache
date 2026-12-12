package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.BacacheClass
import cz.jeme.bacache.model.answer.BacacheClassTimetable
import cz.jeme.bacache.model.answer.error.cause.FieldErrorCause
import cz.jeme.bacache.model.bakalari.BakalariServerException
import cz.jeme.bacache.model.db.ActualLessonsTable
import cz.jeme.bacache.model.db.ActualUpdatesTable
import cz.jeme.bacache.model.db.ClassesTable
import cz.jeme.bacache.model.db.SchoolAccessTable
import cz.jeme.bacache.model.db.SchoolsTable
import cz.jeme.bacache.model.db.UsersTable
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.util.*
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.jetbrains.exposed.v1.core.JoinType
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
//    val syncer = get<SyncerService>()

    authenticate("session-jwt") {
        get("/school/{schoolUuid}/classes") {
            val schoolUuid = parseUuidOrThrow("schoolUuid")
            val userUuid = requireUserAuthUuid()

            val classes: List<BacacheClass> = db.transaction {
                ClassesTable.join(
                    SchoolsTable,
                    JoinType.INNER,
                    ClassesTable.schoolId,
                    SchoolsTable.id
                ).join(
                    SchoolAccessTable,
                    JoinType.INNER,
                    SchoolAccessTable.schoolId,
                    SchoolsTable.id
                ).join(
                    UsersTable,
                    JoinType.INNER,
                    SchoolAccessTable.userId,
                    UsersTable.id
                ).select(
                    ClassesTable.uuid,
                    ClassesTable.abbreviation,
                    ClassesTable.name
                ).where {
                    (UsersTable.uuid eq userUuid) and (SchoolsTable.uuid eq schoolUuid)
                }.map {
                    BacacheClass(
                        uuid = it[ClassesTable.uuid],
                        abbreviation = it[ClassesTable.abbreviation],
                        name = it[ClassesTable.name],
                    )
                }
            }

            call.respond(classes)
        }

        fun getClassOrThrow(uuid: Uuid): BacacheClass {
            return ClassesTable.select(
                ClassesTable.uuid,
                ClassesTable.abbreviation,
                ClassesTable.name
            ).where { ClassesTable.uuid eq uuid }.limit(1).firstOrNull()?.let {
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

        get("/classes/{uuid}") {
            val uuid = parseUuidOrThrow()

            val studentClass = db.transaction { getClassOrThrow(uuid) }


            call.respond(studentClass)
        }

        get("/classes/{uuid}/timetable/actual/{date}") {
            val classUuid = parseUuidOrThrow()
            val date: LocalDate = parseDateOrThrow()

            val monday: LocalDate = getWeekDateByDay(date, DayOfWeek.MONDAY)
            val sunday: LocalDate = getWeekDateByDay(date, DayOfWeek.SUNDAY)

            val updatedAt: Instant? = db.transaction {
                ActualUpdatesTable.join(
                    ClassesTable,
                    JoinType.INNER,
                    ActualUpdatesTable.classId,
                    ClassesTable.id
                ).select(ActualUpdatesTable.updatedAt)
                    .where { ClassesTable.uuid eq classUuid and (ActualUpdatesTable.monday eq monday) }
                    .firstOrNull()?.get(ActualUpdatesTable.updatedAt)
            }

            val updateWantedByClient = call.request.queryParameters["update"] == "true"
            val dataOldEnough = updatedAt == null || Clock.System.now() - updatedAt > settings.actualTimetableTtl

            var bakalariOnline: Boolean? = null

            val dataTimestamp: Instant = if (updatedAt == null || (updateWantedByClient && dataOldEnough)) {
                val classBakalariId = db.transaction {
                    ClassesTable.select(ClassesTable.bakalariId).where {
                        ClassesTable.uuid eq classUuid
                    }.limit(1).firstOrNull()?.get(ClassesTable.bakalariId) ?: apiException(
                        HttpStatusCode.UnprocessableEntity,
                        FieldErrorCause("No class with uuid '$classUuid' found")
                    )
                }

                try {
//                    syncer.syncActual(
//                        weekDate = monday,
//                        listOf(classBakalariId)
//                    )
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

            val classRow = db.transaction {
                TimetableUtil.Queries.selectClassByUuid(classUuid) ?: apiException(
                    HttpStatusCode.NotFound,
                    FieldErrorCause("Class not found")
                )
            }

            val classId = classRow[ClassesTable.id]

            val timetableResult = TimetableUtil.buildTimetable(
                db = db,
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