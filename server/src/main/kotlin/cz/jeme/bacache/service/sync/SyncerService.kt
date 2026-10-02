package cz.jeme.bacache.service.sync

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.bakalari.*
import cz.jeme.bacache.model.db.*
import cz.jeme.bacache.service.Service
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.util.getWeekDateByDay
import cz.jeme.bacache.util.nowAtUTC
import cz.jeme.bacache.util.upsertAndGetId
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.datetime.*
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.*
import org.slf4j.LoggerFactory
import java.time.temporal.IsoFields
import kotlin.time.Clock
import kotlin.uuid.Uuid

class SyncerService(
    private val settings: SystemSettingsService,
    private val db: DatabaseRegistry,
    private val client: HttpClient
) : Service {
    companion object {
        private val logger = LoggerFactory.getLogger(SyncerService::class.java)
    }

    private val bakalari get() = settings.bakalariBaseUrl

    private suspend fun login(): BakalariLogin {
        val refreshToken = db.transaction {
            RefreshTokenTable.select(RefreshTokenTable.refreshToken)
                .where { RefreshTokenTable.id eq 1 }
                .singleOrNull()?.get(RefreshTokenTable.refreshToken)
        } ?: settings.bakalariRefreshToken

        val response = client.submitForm(
            url = "$bakalari/api/login",
            formParameters = Parameters.build {
                append("client_id", "ANDR")
                append("grant_type", "refresh_token")
                append("refresh_token", refreshToken)
            }
        )

        if (response.status != HttpStatusCode.OK) {
            logger.error("Login unsuccessful. Response: [${response.status}] ${response.bodyAsText().take(500)}")
            throw BakalariServerException("Login unsuccessful. Either refreshToken invalid or server down.")
        }

        val loginResponse = try {
            response.body<BakalariLogin>()
        } catch (e: Exception) {
            logger.error(
                "Can not parse login response. Response: [${response.status}] ${
                    response.bodyAsText().take(500)
                }"
            )
            throw BakalariServerException(e)
        }

        db.transaction {
            RefreshTokenTable.upsert {
                it[id] = 1
                it[this.refreshToken] = loginResponse.refreshToken
                it[updatedAt] = Clock.System.nowAtUTC()
            }
        }

        logger.info("Bakaláři login OK")

        return loginResponse
    }

    suspend fun syncActual(
        weekDate: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
        classIds: List<String> = settings.bakalariClassIds
    ) {
        if (classIds.isEmpty()) return
        IdCachingRegistry.flushAll()

        val weekNr = weekDate.toJavaLocalDate()[IsoFields.WEEK_OF_WEEK_BASED_YEAR]
        logger.info("Syncing timetables for week $weekNr (date: $weekDate)")
        val bakalari = settings.bakalariBaseUrl

        val tokens = login()

        val actualTimetables = mutableMapOf<String, BakalariTimetable>()
        for (classId in classIds) {
            logger.info("Fetching actual timetable for class $classId")
            val response = client.get("$bakalari/api/3/timetable/actual/class/$classId") {
                header(HttpHeaders.Authorization, "Bearer ${tokens.accessToken}")
                parameter("date", weekDate.toString())
            }
            if (response.status != HttpStatusCode.OK) {
                logger.error("Actual timetable request failed. Response: [${response.status}] ${response.bodyAsText()}")
            } else {
                val timetable = try {
                    response.body<BakalariTimetable>()
                } catch (e: Exception) {
                    logger.error("Can not parse actual timetable response. Response: [${response.status}] ${response.bodyAsText()}")
                    throw e
                }
                actualTimetables[classId] = timetable
            }
        }

        actualTimetables.forEach { (classBakalariId, timetable) ->
            logger.info("Writing actual timetable for class $classBakalariId to database")

            val classId = updateEntitiesAndGetClassId(timetable)

            val timetableDates = timetable.days.map { it.date }

            db.transaction {
                ActualLessonsTable.join(
                    DaysTable,
                    JoinType.INNER,
                    additionalConstraint = { ActualLessonsTable.dayId eq DaysTable.id }
                ).delete(ActualLessonsTable, where = {
                    (ActualLessonsTable.classId eq classId) and (DaysTable.date inList timetableDates)
                })

                for (day in timetable.days) {
                    val dayId = DaysTable.upsertAndGetId(DaysTable.date) {
                        it[date] = day.date
                        it[dayOfWeek] = day.dayOfWeek
                        it[dayType] = day.dayType
                        it[dayDescription] = day.dayDescription?.trim()?.ifEmpty { null }
                    }

                    for (atom in day.atoms) {
                        val singleGroupBakalariId = if (atom.groupBakalariIds.size == 1) {
                            atom.groupBakalariIds.first()
                        } else null

                        val lessonId = ActualLessonsTable.insertAndGetId {
                            it[hourNumber] = atom.hourId
                            it[this.dayId] = dayId
                            it[this.classId] = classId
                            it[subjectId] = atom.subjectBakalariId?.let { bakId -> subjectBakalariIdToId[bakId]!! }
                            it[roomId] = atom.roomBakalariId?.let { bakId -> roomBakalariIdToId[bakId]!! }
                            it[teacherId] = atom.teacherBakalariId?.let { bakId -> teacherBakalariIdToId[bakId]!! }
                            it[singleGroupId] = singleGroupBakalariId?.let { bakId -> groupBakalariIdToId[bakId]!! }
                            it[startTime] = LocalTime.fromSecondOfDay(
                                atom.minutesFromMidnight * 60
                            )
                            it[endTime] = LocalTime.fromSecondOfDay(
                                (atom.minutesFromMidnight + atom.durationMinutes) * 60
                            )
                            it[isLastRoomLesson] = atom.isLastRoomLesson
                            it[topic] = atom.topic?.trim()?.ifEmpty { null }
//                            it[changeType]
//                            it[changeDescription]
                        }

                        if (singleGroupBakalariId == null) {
                            // multiple groups!
                            for (groupBakalariId in atom.groupBakalariIds) {
                                ActualLessonMultigroupsTable.insert { multi ->
                                    multi[groupId] = groupBakalariIdToId[groupBakalariId]!!
                                    multi[actualLessonId] = lessonId
                                }
                            }
                        }
                    }
                }

                ActualUpdatesTable.upsert(ActualUpdatesTable.classId, ActualUpdatesTable.monday) {
                    it[this.classId] = classId
                    it[this.monday] = getWeekDateByDay(weekDate, DayOfWeek.MONDAY)
                    it[updatedAt] = Clock.System.now()
                }
            }
        }

        logger.info("Actual timetable sync ok")
    }

    private val teacherBakalariIdToId = hashMapOf<String, Int>()

    private fun updateTeachers(teachers: List<BakalariTeacher>) {
        db.transaction {
            for (teacher in teachers) {
                val id = TeachersTable.upsertAndGetId(
                    TeachersTable.bakalariId,
                    onUpdateExclude = listOf(TeachersTable.uuid)
                ) {
                    it[bakalariId] = teacher.bakalariId
                    it[abbreviation] = teacher.abbreviation
                    it[name] = teacher.name

                    it[uuid] = Uuid.random()
                }
                teacherBakalariIdToId[teacher.bakalariId] = id.value
            }
        }
    }

    private val subjectBakalariIdToId = hashMapOf<String, Int>()

    private fun updateSubjects(subjects: List<BakalariSubject>) {
        db.transaction {
            for (subject in subjects) {
                val id = SubjectsTable.upsertAndGetId(
                    SubjectsTable.bakalariId,
                    onUpdateExclude = listOf(SubjectsTable.uuid)
                ) {
                    it[bakalariId] = subject.bakalariId
                    it[abbreviation] = subject.abbreviation
                    it[name] = subject.name

                    it[uuid] = Uuid.random()
                }
                subjectBakalariIdToId[subject.bakalariId] = id.value
            }
        }
    }

    private val roomBakalariIdToId = hashMapOf<String, Int>()

    private fun updateRooms(rooms: List<BakalariRoom>) {
        db.transaction {
            for (room in rooms) {
                val id = RoomsTable.upsertAndGetId(
                    RoomsTable.bakalariId,
                    onUpdateExclude = listOf(RoomsTable.uuid)
                ) {
                    it[bakalariId] = room.bakalariId
                    it[abbreviation] = room.abbreviation
                    it[name] = room.name

                    it[uuid] = Uuid.random()
                }
                roomBakalariIdToId[room.bakalariId] = id.value
            }
        }
    }

    private val classBakalariIdToId = hashMapOf<String, Int>()

    private fun updateClassAndGetId(studentClass: BakalariClass): Int {
        return db.transaction {
            val id = ClassesTable.upsertAndGetId(
                ClassesTable.bakalariId,
                onUpdateExclude = listOf(ClassesTable.uuid)
            ) {
                it[bakalariId] = studentClass.bakalariId
                it[abbreviation] = studentClass.abbreviation
                it[name] = studentClass.name
                // it[classTeacherId]

                it[uuid] = Uuid.random()
            }
            classBakalariIdToId[studentClass.bakalariId] = id.value
            id.value
        }
    }

    private val groupBakalariIdToId = hashMapOf<String, Int>()

    private fun updateGroups(forClassId: Int, groups: List<BakalariGroup>) {
        db.transaction {
            for (group in groups) {
                val id = GroupsTable.upsertAndGetId(
                    GroupsTable.bakalariId,
                    onUpdateExclude = listOf(GroupsTable.uuid)
                ) {
                    it[bakalariId] = group.bakalariId
                    it[name] = group.name
                    it[abbreviation] = group.abbreviation
                    it[this.classId] = forClassId

                    it[uuid] = Uuid.random()
                }
                groupBakalariIdToId[group.bakalariId] = id.value
            }
        }
    }

    private fun updateEntitiesAndGetClassId(timetable: BakalariTimetable): Int {
        updateTeachers(timetable.teachers)
        updateSubjects(timetable.subjects)
        updateRooms(timetable.rooms)

        require(timetable.classes.size == 1) { "More than one class in permanent class timetable" }
        val studentClass = timetable.classes[0]
        val classId = updateClassAndGetId(studentClass)

        updateGroups(forClassId = classId, timetable.groups)

        return classId
    }

    suspend fun syncPermanent(classIds: List<String> = settings.bakalariClassIds) {
        if (classIds.isEmpty()) return
        logger.info("Syncing permanent timetables for classes: $classIds")

        IdCachingRegistry.flushAll()

        val bakalari = settings.bakalariBaseUrl

        val tokens = login()

        val permanentTimetables = mutableMapOf<String, BakalariTimetable>()

        for (classId in classIds) {
            logger.info("Fetching permanent timetable for class $classId")
            val response = client.get("$bakalari/api/3/timetable/permanent/class/$classId") {
                header(HttpHeaders.Authorization, "Bearer ${tokens.accessToken}")
            }
            if (response.status != HttpStatusCode.OK) {
                logger.error("Permanent timetable request failed. Response: [${response.status}] ${response.bodyAsText()}")
            } else {
                val timetable = try {
                    response.body<BakalariTimetable>()
                } catch (e: Exception) {
                    logger.error("Can not parse permanent timetable response. Response: [${response.status}] ${response.bodyAsText()}")
                    throw e
                }
                permanentTimetables[classId] = timetable
            }
        }

        permanentTimetables.forEach { (classBakalariId, timetable) ->
            logger.info("Writing permanent timetable for class $classBakalariId to database")

            val classId = updateEntitiesAndGetClassId(timetable)

            db.transaction {
                PermanentLessonsTable.deleteWhere {
                    PermanentLessonsTable.classId eq classId
                }

                for (day in timetable.days) {
                    for (atom in day.atoms) {
                        val singleGroupBakalariId = if (atom.groupBakalariIds.size == 1) {
                            atom.groupBakalariIds.first()
                        } else null

                        val lessonId = PermanentLessonsTable.insertAndGetId {
                            it[hourNumber] = atom.hourId
                            it[this.classId] = classId
                            it[subjectId] = subjectBakalariIdToId[atom.subjectBakalariId]!!
                            it[roomId] = roomBakalariIdToId[atom.roomBakalariId]!!
                            it[teacherId] = teacherBakalariIdToId[atom.teacherBakalariId]!!
                            it[singleGroupId] = singleGroupBakalariId?.let { bakId -> groupBakalariIdToId[bakId]!! }
                            it[dayOfWeek] = day.dayOfWeek
                            it[startTime] = LocalTime.fromSecondOfDay(
                                atom.minutesFromMidnight * 60
                            )
                            it[endTime] = LocalTime.fromSecondOfDay(
                                (atom.minutesFromMidnight + atom.durationMinutes) * 60
                            )
                            it[cycles] = atom.cycleBakalariIds.map { cycleBakalariId ->
                                IdCachingRegistry.get<String, BakalariCycle>(cycleBakalariId)!!.abbreviation
                            }
                            it[isLastRoomLesson] = atom.isLastRoomLesson
                        }

                        if (singleGroupBakalariId == null) {
                            // multiple groups!
                            for (groupBakalariId in atom.groupBakalariIds) {
                                PermanentLessonMultigroupsTable.insert { multi ->
                                    multi[groupId] = groupBakalariIdToId[groupBakalariId]!!
                                    multi[permanentLessonId] = lessonId
                                }
                            }
                        }
                    }
                }
            }
        }
        logger.info("Sync permanent OK")
    }
}