package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.BacacheTeacher
import cz.jeme.bacache.model.answer.BacacheTeacherTimetable
import cz.jeme.bacache.model.db.ActualLessonsTable
import cz.jeme.bacache.model.db.TeachersTable
import cz.jeme.bacache.service.SchoolWeekService
import cz.jeme.bacache.util.*
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.datetime.DayOfWeek
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.select
import org.koin.ktor.ext.get

fun Routing.teacherRoutes() {
    val db = get<DatabaseRegistry>()
    val schoolWeekService = get<SchoolWeekService>()

    authenticate("session-jwt") {
        get("/teachers/{uuid}") {
            val uuid = parseUuidOrThrow()
            val userUuid = requireUserAuthUuid()

            val teacher = db.transaction {
                TeachersTable.select(
                    TeachersTable.schoolId,
                    TeachersTable.uuid,
                    TeachersTable.abbreviation,
                    TeachersTable.name
                ).where { TeachersTable.uuid eq uuid }.limit(1).firstOrNull()?.takeIf {
                    hasSchoolAccess(userUuid, it[TeachersTable.schoolId])
                }?.let {
                    BacacheTeacher(
                        uuid = it[TeachersTable.uuid],
                        abbreviation = it[TeachersTable.abbreviation],
                        name = it[TeachersTable.name]
                    )
                }
            } ?: apiException(
                HttpStatusCode.NotFound,
                "Teacher not found"
            )

            call.respond(teacher)
        }

        get("/teachers/{uuid}/timetable/actual/{date}") {
            val teacherUuid = parseUuidOrThrow()
            val userUuid = requireUserAuthUuid()
            val date = parseDateOrThrow()

            val monday = getWeekDateByDay(date, DayOfWeek.MONDAY)
            val sunday = getWeekDateByDay(date, DayOfWeek.SUNDAY)

            val teacherRow = db.transaction {
                TimetableUtil.Queries.selectTeacherByUuid(teacherUuid)?.takeIf {
                    hasSchoolAccess(userUuid, it[TeachersTable.schoolId])
                } ?: apiException(
                    HttpStatusCode.NotFound,
                    "Teacher not found"
                )
            }
            val teacherId = teacherRow[TeachersTable.id]
            val schoolId = teacherRow[TeachersTable.schoolId]

            val updateWantedByClient = call.request.queryParameters["update"] == "true"

            val schoolWeek = schoolWeekService.ensureWholeSchoolWeek(schoolId, monday, updateWantedByClient)

            val timetableResult = TimetableUtil.buildTimetable(
                db = db,
                schoolId = schoolId,
                dayFrom = monday,
                dayTo = sunday,
                timetableRowsWhere = {
                    ActualLessonsTable.teacherId eq teacherId
                }
            )

            call.respond(
                BacacheTeacherTimetable(
                    bakalariOnline = schoolWeek.bakalariOnline,
                    teacher = BacacheTeacher(
                        uuid = teacherRow[TeachersTable.uuid],
                        abbreviation = teacherRow[TeachersTable.abbreviation],
                        name = teacherRow[TeachersTable.name],
                    ),
                    days = timetableResult.days,
                    earliestStart = timetableResult.lessonList.minOfOrNull { it.start },
                    latestEnd = timetableResult.lessonList.maxOfOrNull { it.end },
                    dataTimestamp = schoolWeek.dataTimestamp
                )
            )
        }
    }
}