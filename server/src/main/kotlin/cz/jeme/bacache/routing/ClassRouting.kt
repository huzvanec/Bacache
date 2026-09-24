package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.*
import cz.jeme.bacache.model.answer.error.cause.FieldErrorCause
import cz.jeme.bacache.model.bakalari.BakalariServerException
import cz.jeme.bacache.model.db.*
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.service.sync.SyncerService
import cz.jeme.bacache.util.apiException
import cz.jeme.bacache.util.getWeekDate
import cz.jeme.bacache.util.parseDateOrThrow
import cz.jeme.bacache.util.parseUuidOrThrow
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.datetime.DayOfWeek
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.select
import org.koin.ktor.ext.get
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

fun Routing.classRoutes() {
    val db = get<DatabaseRegistry>()
    val settings = get<SystemSettingsService>()
    val syncer = get<SyncerService>()

    authenticate("session-jwt") {
        get("/classes") {
            val classes: List<BacacheClass> = db.transaction {
                ClassesTable.select(
                    ClassesTable.uuid,
                    ClassesTable.abbreviation,
                    ClassesTable.name
                ).map {
                    BacacheClass(
                        uuid = it[ClassesTable.uuid],
                        abbreviation = it[ClassesTable.abbreviation],
                        name = it[ClassesTable.name],
                        classTeacher = null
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
                    classTeacher = null
                )
            } ?: apiException(
                HttpStatusCode.UnprocessableEntity,
                FieldErrorCause("No class with uuid '$uuid' found")
            )
        }

        get("/classes/{uuid}") {
            val uuid = parseUuidOrThrow()

            val studentClass = db.transaction { getClassOrThrow(uuid) }


            call.respond(studentClass)
        }

        get("/classes/{uuid}/timetable/actual/{date}") {
            val classUuid = parseUuidOrThrow()
            val date = parseDateOrThrow()

            val monday = getWeekDate(date, DayOfWeek.MONDAY)
            val sunday = getWeekDate(date, DayOfWeek.SUNDAY)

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

            val dataTimeStamp = if (updatedAt == null || (updateWantedByClient && dataOldEnough)) {
                val classBakalariId = db.transaction {
                    ClassesTable.select(ClassesTable.bakalariId).where {
                        ClassesTable.uuid eq classUuid
                    }.limit(1).firstOrNull()?.get(ClassesTable.bakalariId) ?: apiException(
                        HttpStatusCode.UnprocessableEntity,
                        FieldErrorCause("No class with uuid '$classUuid' found")
                    )
                }

                try {
                    syncer.syncActual(
                        weekDate = monday,
                        listOf(classBakalariId)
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

            val timetable = db.transaction {
                val classRow = ClassesTable.select(
                    ClassesTable.id,
                    ClassesTable.uuid,
                    ClassesTable.abbreviation,
                    ClassesTable.name
                ).where { ClassesTable.uuid eq classUuid }.limit(1).firstOrNull() ?: apiException(
                    HttpStatusCode.UnprocessableEntity,
                    FieldErrorCause("No class with uuid '$classUuid' found")
                )

                val dayRowsWithId = DaysTable.select(
                    DaysTable.id,
                    DaysTable.date,
                    DaysTable.dayOfWeek,
                    DaysTable.dayType,
                    DaysTable.dayDescription
                ).where {
                    DaysTable.date.between(monday, sunday)
                }.orderBy(DaysTable.date).associateBy { it[DaysTable.id] }

                val timetableRows = ActualLessonsTable.join(
                    TeachersTable,
                    JoinType.LEFT,
                    ActualLessonsTable.teacherId,
                    TeachersTable.id
                ).join(
                    SubjectsTable,
                    JoinType.LEFT,
                    ActualLessonsTable.subjectId,
                    SubjectsTable.id
                ).join(
                    RoomsTable,
                    JoinType.LEFT,
                    ActualLessonsTable.roomId,
                    RoomsTable.id
                ).join(
                    GroupsTable,
                    JoinType.LEFT,
                    ActualLessonsTable.singleGroupId,
                    GroupsTable.id
                ).join(
                    DaysTable,
                    JoinType.INNER,
                    ActualLessonsTable.dayId,
                    DaysTable.id
                )
                    .select(
                        ActualLessonsTable.id,
                        ActualLessonsTable.dayId,
                        ActualLessonsTable.hourNumber,
                        ActualLessonsTable.startTime,
                        ActualLessonsTable.endTime,
                        ActualLessonsTable.isLastRoomLesson,
                        ActualLessonsTable.topic,
                        ActualLessonsTable.singleGroupId,
                        SubjectsTable.uuid,
                        SubjectsTable.name,
                        SubjectsTable.abbreviation,
                        TeachersTable.uuid,
                        TeachersTable.name,
                        TeachersTable.abbreviation,
                        RoomsTable.uuid,
                        RoomsTable.name,
                        RoomsTable.abbreviation,
                        GroupsTable.uuid,
                        GroupsTable.name,
                        GroupsTable.abbreviation
                    ).where {
                        (ActualLessonsTable.classId eq classRow[ClassesTable.id]) and
                                (ActualLessonsTable.dayId inList dayRowsWithId.keys)
                    }.orderBy(
                        DaysTable.date to SortOrder.ASC,
                        ActualLessonsTable.startTime to SortOrder.ASC
                    )
                val timetableRowsWithId = timetableRows.associateBy { it[ActualLessonsTable.id] }

                val timetableRowsWithDayId = timetableRows.groupBy { it[ActualLessonsTable.dayId] }

                val multiGroupLessonIds = timetableRowsWithId.filter { (_, timetableRow) ->
                    timetableRow[ActualLessonsTable.singleGroupId] == null
                }.map { it.key }

                val multiGroupRowsWithLessonId = if (multiGroupLessonIds.isNotEmpty()) {
                    ActualLessonMultigroupsTable.join(
                        GroupsTable,
                        JoinType.INNER,
                        ActualLessonMultigroupsTable.groupId,
                        GroupsTable.id
                    ).select(
                        ActualLessonMultigroupsTable.actualLessonId,
                        GroupsTable.uuid,
                        GroupsTable.name,
                        GroupsTable.abbreviation
                    ).where {
                        ActualLessonMultigroupsTable.actualLessonId inList multiGroupLessonIds
                    }.orderBy(GroupsTable.uuid).groupBy { it[ActualLessonMultigroupsTable.actualLessonId] }
                } else emptyMap()

                val lessonList = mutableListOf<BacacheLesson>()

                val days = dayRowsWithId.values.map { dayRow ->
                    val dayLessonRows = timetableRowsWithDayId[dayRow[DaysTable.id]] ?: emptyList()
                    // seznam skupin hodin
                    val lessons = mutableListOf<MutableList<MutableList<BacacheLesson>>>()

                    if (dayLessonRows.isNotEmpty()) {
                        lessons.add(mutableListOf()) // první skupina hodin
                        val currLessonWindowStudentGroups =
                            mutableMapOf<List<BacacheGroup>, MutableList<MutableList<BacacheLesson>>>()

                        var currLessonWindowEnd = dayLessonRows[0][ActualLessonsTable.endTime].toSecondOfDay()
                        var currParallelLessons = lessons[0]

                        for (lessonRow in dayLessonRows) {
                            val lessonGroupUuid = lessonRow.getOrNull(GroupsTable.uuid)
                            val singleGroup = if (lessonGroupUuid != null) {
                                BacacheGroup(
                                    uuid = lessonGroupUuid,
                                    name = lessonRow[GroupsTable.name],
                                    abbreviation = lessonRow[GroupsTable.abbreviation]
                                )
                            } else null

                            val groups: List<BacacheGroup> = if (singleGroup != null) listOf(singleGroup)
                            else (multiGroupRowsWithLessonId[lessonRow[ActualLessonsTable.id]] ?: emptyList()).map {
                                BacacheGroup(
                                    uuid = it[GroupsTable.uuid],
                                    name = it[GroupsTable.name],
                                    abbreviation = it[GroupsTable.abbreviation]
                                )
                            }

                            val startTime = lessonRow[ActualLessonsTable.startTime]
                            val endTime = lessonRow[ActualLessonsTable.endTime]
                            val lesson = BacacheLesson(
                                start = BacacheDayTime.of(startTime),
                                end = BacacheDayTime.of(endTime),
                                isLastRoomLesson = lessonRow[ActualLessonsTable.isLastRoomLesson],
                                teacher = lessonRow.getOrNull(TeachersTable.uuid)?.let { uuid ->
                                    BacacheTeacher(
                                        uuid = uuid,
                                        name = lessonRow[TeachersTable.name],
                                        abbreviation = lessonRow[TeachersTable.abbreviation],
                                    )
                                },
                                room = lessonRow.getOrNull(RoomsTable.uuid)?.let { uuid ->
                                    BacacheRoom(
                                        uuid = uuid,
                                        name = lessonRow[RoomsTable.name],
                                        abbreviation = lessonRow[RoomsTable.abbreviation],
                                    )
                                },
                                subject = lessonRow.getOrNull(SubjectsTable.uuid)?.let { uuid ->
                                    BacacheSubject(
                                        uuid = uuid,
                                        name = lessonRow[SubjectsTable.name],
                                        abbreviation = lessonRow[SubjectsTable.abbreviation],
                                    )
                                },
                                groups = groups,
                                cycles = emptyList()
                            )

                            if (lesson.start.seconds <= currLessonWindowEnd) {
                                // hodina zasahuje do aktuálního časového okna
                                // časové okno rozšíříme o tuhle hodinu
                                currLessonWindowEnd = maxOf(currLessonWindowEnd, lesson.end.seconds)
                            } else {
                                // hodina nezasahuje do aktuálního časového okna
                                // zakládáme nové časové okno
                                currParallelLessons = mutableListOf()
                                currLessonWindowEnd = lesson.end.seconds
                                lessons += currParallelLessons
                                currLessonWindowStudentGroups.clear()
                            }
                            if (lesson.groups.isEmpty()) {
                                // nemá žádné skupiny, přepokládáme, že skupiny byly odlišné
                                currParallelLessons += mutableListOf(mutableListOf(lesson))
                            } else {
                                val lessonGroupsForStudents =
                                    currLessonWindowStudentGroups[lesson.groups] ?: emptyList()
                                // první skupina, ve které hodina následuje na předchozí hodinu se stejnými studenty
                                val followedLessonGroup = lessonGroupsForStudents.firstOrNull {
                                    it.isNotEmpty() && lesson.start.seconds >= it.last().end.seconds
                                }

                                if (followedLessonGroup != null) {
                                    // skupina hodin s těmihle studenty už existuje
                                    // a zároveň tato hodina navazuje (nepřekrývá se) na předchozí hodinu v této skupině
                                    followedLessonGroup += lesson
                                } else {
                                    // skupina hodin s těmito studenty ještě neexistuje
                                    // nebo se tahle hodina kryje s hodinou v existující skupině
                                    // -> zakládáme novou skupinu
                                    val newLessonGroup = mutableListOf(lesson)
                                    currParallelLessons += newLessonGroup
                                    currLessonWindowStudentGroups.getOrPut(
                                        lesson.groups,
                                        ::mutableListOf
                                    ) += newLessonGroup
                                }
                            }

                            lessonList += lesson
                        }
                    }

                    BacacheDay(
                        date = dayRow[DaysTable.date],
                        dayType = dayRow[DaysTable.dayType],
                        dayOfWeek = dayRow[DaysTable.dayOfWeek],
                        dayDescription = dayRow[DaysTable.dayDescription],
                        lessons = lessons
                    )
                }

                BacacheTimetable(
                    bakalariOnline = bakalariOnline,
                    studentClass = BacacheClass(
                        uuid = classUuid,
                        abbreviation = classRow[ClassesTable.abbreviation],
                        name = classRow[ClassesTable.name],
                        classTeacher = null,
                    ),
                    days = days,
                    earliestStart = lessonList.minOf { it.start },
                    latestEnd = lessonList.maxOf { it.end },
                    dataTimeStamp = dataTimeStamp
                )
            }

            call.respond(timetable)
        }
    }
}