package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.BacacheRoom
import cz.jeme.bacache.model.answer.BacacheRoomTimetable
import cz.jeme.bacache.model.db.ActualLessonsTable
import cz.jeme.bacache.model.db.RoomsTable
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

fun Routing.roomRoutes() {
    val db = get<DatabaseRegistry>()
    val schoolWeekService = get<SchoolWeekService>()

    authenticate("session-jwt") {
        get("/rooms/{uuid}") {
            val uuid = parseUuidOrThrow()
            val userUuid = requireUserAuthUuid()

            val room = db.transaction {
                RoomsTable.select(
                    RoomsTable.schoolId,
                    RoomsTable.uuid,
                    RoomsTable.abbreviation,
                    RoomsTable.name
                ).where { RoomsTable.uuid eq uuid }.limit(1).firstOrNull()?.takeIf {
                    hasSchoolAccess(userUuid, it[RoomsTable.schoolId])
                }?.let {
                    BacacheRoom(
                        uuid = it[RoomsTable.uuid],
                        abbreviation = it[RoomsTable.abbreviation],
                        name = it[RoomsTable.name]
                    )
                }
            } ?: apiException(
                HttpStatusCode.NotFound,
                "Room not found"
            )

            call.respond(room)
        }

        get("/rooms/{uuid}/timetable/actual/{date}") {
            val roomUuid = parseUuidOrThrow()
            val userUuid = requireUserAuthUuid()
            val date = parseDateOrThrow()

            val monday = getWeekDateByDay(date, DayOfWeek.MONDAY)
            val sunday = getWeekDateByDay(date, DayOfWeek.SUNDAY)

            val roomRow = db.transaction {
                TimetableUtil.Queries.selectRoomByUuid(roomUuid)?.takeIf {
                    hasSchoolAccess(userUuid, it[RoomsTable.schoolId])
                } ?: apiException(
                    HttpStatusCode.NotFound,
                    "Room not found"
                )
            }
            val roomId = roomRow[RoomsTable.id]
            val schoolId = roomRow[RoomsTable.schoolId]

            val updateWantedByClient = call.request.queryParameters["update"] == "true"

            val schoolWeek = schoolWeekService.ensureWholeSchoolWeek(schoolId, monday, updateWantedByClient)

            val timetableResult = TimetableUtil.buildTimetable(
                db = db,
                schoolId = schoolId,
                dayFrom = monday,
                dayTo = sunday,
                timetableRowsWhere = {
                    ActualLessonsTable.roomId eq roomId
                }
            )

            call.respond(
                BacacheRoomTimetable(
                    bakalariOnline = schoolWeek.bakalariOnline,
                    room = BacacheRoom(
                        uuid = roomRow[RoomsTable.uuid],
                        abbreviation = roomRow[RoomsTable.abbreviation],
                        name = roomRow[RoomsTable.name],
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