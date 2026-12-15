package cz.jeme.bacache.util

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.*
import cz.jeme.bacache.model.db.*
import kotlinx.datetime.LocalDate
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.select
import kotlin.uuid.Uuid

object TimetableUtil {
    object Queries {
        context(_: JdbcTransaction)
        fun selectClassByUuid(classUuid: Uuid): ResultRow? {
            return ClassesTable.select(
                ClassesTable.id,
                ClassesTable.schoolId,
                ClassesTable.bakalariId,
                ClassesTable.uuid,
                ClassesTable.abbreviation,
                ClassesTable.name
            ).where { ClassesTable.uuid eq classUuid }.limit(1).firstOrNull()
        }

        context(_: JdbcTransaction)
        fun selectTeacherByUuid(teacherUuid: Uuid): ResultRow? {
            return TeachersTable.select(
                TeachersTable.id,
                TeachersTable.schoolId,
                TeachersTable.uuid,
                TeachersTable.abbreviation,
                TeachersTable.name
            ).where { TeachersTable.uuid eq teacherUuid }.limit(1).firstOrNull()
        }

        context(_: JdbcTransaction)
        fun selectRoomByUuid(roomUuid: Uuid): ResultRow? {
            return RoomsTable.select(
                RoomsTable.id,
                RoomsTable.schoolId,
                RoomsTable.uuid,
                RoomsTable.abbreviation,
                RoomsTable.name
            ).where { RoomsTable.uuid eq roomUuid }.limit(1).firstOrNull()
        }

        context(_: JdbcTransaction)
        fun selectDayRowsByIdBetween(
            schoolId: EntityID<Int>,
            dayFrom: LocalDate,
            dayTo: LocalDate
        ): Map<EntityID<Int>, ResultRow> {
            require(dayFrom <= dayTo) { "dayFrom must be before or equal to dayTo" }
            return DaysTable.select(
                DaysTable.id,
                DaysTable.date,
                DaysTable.dayOfWeek,
                DaysTable.dayType,
                DaysTable.dayDescription
            ).where {
                (DaysTable.schoolId eq schoolId) and DaysTable.date.between(dayFrom, dayTo)
            }.orderBy(DaysTable.date).associateBy { it[DaysTable.id] }
        }

        context(_: JdbcTransaction)
        fun getMultiGroupRowsByLessonId(timetableRows: Query): Map<EntityID<Long>, List<ResultRow>> {
            val multiGroupLessonIds = timetableRows
                .filter { it[ActualLessonsTable.singleGroupId] == null }
                .map { it[ActualLessonsTable.id] }

            if (multiGroupLessonIds.isEmpty()) return emptyMap()

            return ActualLessonMultigroupsTable.join(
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
        }

        context(_: JdbcTransaction)
        fun selectActualLessonsBuilder() = ActualLessonsTable.join(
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
                SubjectsTable.id,
                SubjectsTable.uuid,
                SubjectsTable.name,
                SubjectsTable.abbreviation,
                TeachersTable.id,
                TeachersTable.uuid,
                TeachersTable.name,
                TeachersTable.abbreviation,
                RoomsTable.id,
                RoomsTable.uuid,
                RoomsTable.name,
                RoomsTable.abbreviation,
                GroupsTable.uuid,
                GroupsTable.name,
                GroupsTable.abbreviation
            ).orderBy(
                DaysTable.date to SortOrder.ASC,
                ActualLessonsTable.startTime to SortOrder.ASC,
                ActualLessonsTable.endTime to SortOrder.ASC
            )
    }

    data class TimetableResult(
        val lessonList: List<BacacheLesson>,
        val days: List<BacacheDay>
    )

    private fun groupsOfLessonRow(
        lessonRow: ResultRow,
        multiGroupRowsByLessonId: Map<EntityID<Long>, List<ResultRow>>
    ): MutableSet<BacacheGroup> {
        val lessonGroupUuid = lessonRow.getOrNull(GroupsTable.uuid)
        val singleGroup = if (lessonGroupUuid != null) {
            BacacheGroup(
                uuid = lessonGroupUuid,
                name = lessonRow[GroupsTable.name],
                abbreviation = lessonRow[GroupsTable.abbreviation]
            )
        } else null

        return if (singleGroup != null) mutableSetOf(singleGroup)
        else multiGroupRowsByLessonId[lessonRow[ActualLessonsTable.id]]?.mapTo(HashSet()) {
            BacacheGroup(
                uuid = it[GroupsTable.uuid],
                name = it[GroupsTable.name],
                abbreviation = it[GroupsTable.abbreviation]
            )
        } ?: HashSet()
    }

    fun buildTimetable(
        db: DatabaseRegistry,
        schoolId: EntityID<Int>,
        dayFrom: LocalDate,
        dayTo: LocalDate,
        timetableRowsWhere: () -> Op<Boolean>
    ): TimetableResult {
        lateinit var dayRowsById: Map<EntityID<Int>, ResultRow>

        lateinit var timetableRows: Query
        lateinit var timetableRowsByDayId: Map<EntityID<Int>, List<ResultRow>>
        lateinit var multiGroupRowsByLessonId: Map<EntityID<Long>, List<ResultRow>>

        db.transaction {
            dayRowsById = Queries.selectDayRowsByIdBetween(
                schoolId,
                dayFrom,
                dayTo
            )

            timetableRows = Queries.selectActualLessonsBuilder()
                .where { (ActualLessonsTable.dayId inList dayRowsById.keys) and (timetableRowsWhere()) }

            timetableRowsByDayId = timetableRows.groupBy { it[ActualLessonsTable.dayId] }

            multiGroupRowsByLessonId = Queries.getMultiGroupRowsByLessonId(timetableRows)
        }
        val dayRows = dayRowsById.values

        // list of all lessons
        val lessonList = mutableListOf<BacacheLesson>()

        val days = dayRows.map { dayRow ->
            val dayLessonRows = timetableRowsByDayId[dayRow[DaysTable.id]] ?: emptyList()
            val lessons = mutableListOf<MutableList<MutableList<BacacheLesson>>>()

            if (dayLessonRows.isNotEmpty()) {
                lessons.add(mutableListOf()) // první skupina hodin
                val currLessonWindowStudentGroups =
                    mutableMapOf<Set<Uuid /* skupiny studentů */>, MutableList<MutableList<BacacheLesson>>>()

                var currLessonWindowEnd = dayLessonRows[0][ActualLessonsTable.endTime].toSecondOfDay()
                var currParallelLessons = lessons[0]

                var lessonIdx = 0
                while (lessonIdx < dayLessonRows.size) {
                    val lessonRow = dayLessonRows[lessonIdx]

                    val groups: MutableSet<BacacheGroup> = groupsOfLessonRow(
                        lessonRow = lessonRow,
                        multiGroupRowsByLessonId = multiGroupRowsByLessonId
                    )

                    val startTime = lessonRow[ActualLessonsTable.startTime]
                    val endTime = lessonRow[ActualLessonsTable.endTime]

                    // peek na nadcházející hodiny a merge
                    while (lessonIdx < dayLessonRows.size - 1) {
                        val nextLessonRow = dayLessonRows[lessonIdx + 1]
                        if (
                            nextLessonRow[ActualLessonsTable.dayId] == lessonRow[ActualLessonsTable.dayId]
                            && nextLessonRow[ActualLessonsTable.startTime] == startTime
                            && nextLessonRow[ActualLessonsTable.endTime] == endTime
                            && nextLessonRow[TeachersTable.id] == lessonRow[TeachersTable.id]
                            && nextLessonRow[SubjectsTable.id] == lessonRow[SubjectsTable.id]
                            && nextLessonRow[RoomsTable.id] == lessonRow[RoomsTable.id]
                        ) {
                            // hodina je ve stejný den, čas, se stejným vyučujícím a stejným předmětem
                            // = učí se pouze jiná třída
                            groups += groupsOfLessonRow(
                                lessonRow = nextLessonRow,
                                multiGroupRowsByLessonId = multiGroupRowsByLessonId
                            )
                            lessonIdx++
                        } else break
                    }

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
                        groups = groups.sortedWith { g1, g2 ->
                            g1.abbreviation?.let { a1 ->
                                g2.abbreviation?.let { a2 ->
                                    a1.compareTo(a2)
                                }
                            } ?: 0
                        },
                        cycles = emptyList() // FIXME!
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
                        val studentGroupUuids = lesson.groups.mapTo(HashSet()) { it.uuid }
                        val lessonGroupsForStudents =
                            currLessonWindowStudentGroups[studentGroupUuids] ?: emptyList()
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
                                studentGroupUuids,
                                ::mutableListOf
                            ) += newLessonGroup
                        }
                    }

                    lessonList += lesson
                    lessonIdx++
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

        return TimetableResult(
            lessonList = lessonList,
            days = days
        )
    }
}