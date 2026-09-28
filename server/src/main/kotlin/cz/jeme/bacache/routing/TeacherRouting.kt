package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.BacacheTeacher
import cz.jeme.bacache.model.answer.BacacheTeacherTimetable
import cz.jeme.bacache.model.bakalari.BakalariServerException
import cz.jeme.bacache.model.db.ActualLessonsTable
import cz.jeme.bacache.model.db.ActualUpdatesTable
import cz.jeme.bacache.model.db.ClassesTable
import cz.jeme.bacache.model.db.TeachersTable
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.service.sync.SyncerService
import cz.jeme.bacache.util.*
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.datetime.DayOfWeek
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.orWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.koin.ktor.ext.get
import kotlin.time.Clock
import kotlin.time.Instant

fun Routing.teacherRoutes() {
    val db = get<DatabaseRegistry>()
    val syncer = get<SyncerService>()
    val settings = get<SystemSettingsService>()

    authenticate("session-jwt") {
        get("/teachers") {
            val classes: List<BacacheTeacher> = db.transaction {
                TeachersTable.select(
                    TeachersTable.uuid,
                    TeachersTable.abbreviation,
                    TeachersTable.name
                ).map {
                    BacacheTeacher(
                        uuid = it[TeachersTable.uuid],
                        abbreviation = it[TeachersTable.abbreviation],
                        name = it[TeachersTable.name],
                    )
                }
            }

            call.respond(classes)
        }

        get("/teachers/{uuid}") {
            val uuid = parseUuidOrThrow()

            val teacher = TeachersTable.select(
                TeachersTable.uuid,
                TeachersTable.abbreviation,
                TeachersTable.name
            ).where { TeachersTable.uuid eq uuid }.limit(1).firstOrNull()?.let {
                BacacheTeacher(
                    uuid = it[TeachersTable.uuid],
                    abbreviation = it[TeachersTable.abbreviation],
                    name = it[TeachersTable.name]
                )
            } ?: apiException(
                HttpStatusCode.NotFound,
                "Teacher not found"
            )

            call.respond(teacher)
        }

        get("/teachers/{uuid}/timetable/actual/{date}") {
            val teacherUuid = parseUuidOrThrow()
            val date = parseDateOrThrow()

            val monday = getWeekDateByDay(date, DayOfWeek.MONDAY)
            val sunday = getWeekDateByDay(date, DayOfWeek.SUNDAY)

            val updateWantedByClient = call.request.queryParameters["update"] == "true"

            // najdi třídy, pro které nám chybí rozvrh nebo by měly být aktualizovány a dotáhni je
            val classBakaIdsToUpdate = db.transaction {
                ClassesTable.join(
                    ActualUpdatesTable,
                    JoinType.LEFT,
                    ClassesTable.id,
                    ActualUpdatesTable.classId,
                    additionalConstraint = { ActualUpdatesTable.monday eq monday }
                ).select(ClassesTable.bakalariId)
                    .where { ActualUpdatesTable.classId.isNull() }
                    .apply {
                        val updateCutoff = Clock.System.now() - settings.teacherActualTimetableTtl
                        if (updateWantedByClient) orWhere {
                            ActualUpdatesTable.updatedAt lessEq updateCutoff
                        }
                    }
                    .map { it[ClassesTable.bakalariId] }
            }

            var bakalariOnline: Boolean? = null

            try {
                syncer.syncActual(weekDate = monday, classBakaIdsToUpdate)
                bakalariOnline = true
            } catch (_: BakalariServerException) {
                bakalariOnline = false
                // bakaláři nejedou, musíme ověřit, jestli máme dostatek cachovaných dat,
                // abychom vůbec dokázali postavit učitelský rozvrh
                val classCount = ClassesTable
                    .select(ClassesTable.id)
                    .count()

                val updatedClassCount = ActualUpdatesTable
                    .select(ActualUpdatesTable.classId)
                    .where {
                        ActualUpdatesTable.monday eq monday
                    }
                    // .withDistinct() // věříme unique indexu
                    .count()

                val enoughCachedData = classCount == updatedClassCount

                if (!enoughCachedData) apiException(
                    HttpStatusCode.BadGateway,
                    "Bakalari server is not available and no data is cached"
                )
            }

            // najdi nejstarší třídní data a prohlaš je za data tohohle učitele
            // nemůžeme zaručit, že té třídě nepřistála do rozvrhu hodina s tímhle učitelem
            val dataTimestamp: Instant = db.transaction {
                val minUpdatedAt = ActualUpdatesTable.updatedAt.min()

                ActualUpdatesTable.select(minUpdatedAt)
                    .where { ActualUpdatesTable.monday eq monday }
                    .single()[minUpdatedAt] ?: error("No actual updates for any class on '$monday'")
            }

            val teacherRow = db.transaction {
                TimetableUtil.Queries.selectTeacherByUuid(teacherUuid) ?: apiException(
                    HttpStatusCode.NotFound,
                    "Teacher not found"
                )
            }
            val teacherId = teacherRow[TeachersTable.id]

            val timetableResult = TimetableUtil.buildTimetable(
                db = db,
                dayFrom = monday,
                dayTo = sunday,
                timetableRowsWhere = {
                    ActualLessonsTable.teacherId eq teacherId
                }
            )

            call.respond(
                BacacheTeacherTimetable(
                    bakalariOnline = bakalariOnline,
                    teacher = BacacheTeacher(
                        uuid = teacherRow[TeachersTable.uuid],
                        abbreviation = teacherRow[TeachersTable.abbreviation],
                        name = teacherRow[TeachersTable.name],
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