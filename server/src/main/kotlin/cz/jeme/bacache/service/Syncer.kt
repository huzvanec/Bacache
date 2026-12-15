package cz.jeme.bacache.service

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.bakalari.*
import cz.jeme.bacache.model.db.*
import cz.jeme.bacache.util.getWeekDateByDay
import cz.jeme.bacache.util.upsertAndGetId
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.*
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.*
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.time.temporal.IsoFields
import kotlin.time.Clock
import kotlin.uuid.Uuid

private fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

class Syncer(
    private val db: DatabaseRegistry,
    private val client: HttpClient
) {
    companion object {
        val logger: Logger = LoggerFactory.getLogger(Syncer::class.java)
    }

    private val clients: MutableMap<Int, BakalariClient> = ConcurrentHashMap()

    // IdCachingRegistry is global and not thread-safe, and every login rotates the refresh token,
    // so only one client may be synchronized at a time
    private val mutex = Mutex()

    fun createClient(schoolId: Int, bakalariUrl: URI, firstRefreshToken: String, classIds: List<String>) {
        clients[schoolId] = BakalariClient(schoolId, bakalariUrl, firstRefreshToken, classIds)
    }

    suspend fun syncPermanentAll() {
        for (bakalariClient in clients.values.toList()) {
            try {
                mutex.withLock { bakalariClient.syncPermanent(bakalariClient.classIds) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.error("Permanent sync failed for school ${bakalariClient.schoolId}", e)
            }
        }
    }

    suspend fun syncActualAll(weekDate: LocalDate = today()) {
        for (bakalariClient in clients.values.toList()) {
            try {
                mutex.withLock { bakalariClient.syncActual(weekDate, bakalariClient.classIds) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.error("Actual sync failed for school ${bakalariClient.schoolId}", e)
            }
        }
    }

    suspend fun syncActual(schoolId: Int, weekDate: LocalDate, classBakalariIds: List<String>) {
        val bakalariClient = clients[schoolId]
            ?: throw IllegalArgumentException("No Bakalari client for school $schoolId")
        mutex.withLock { bakalariClient.syncActual(weekDate, classBakalariIds) }
    }

    private inner class BakalariClient(
        val schoolId: Int,
        val bakalariUrl: URI,
        val firstRefreshToken: String,
        val classIds: List<String>
    ) {
        private suspend fun login(): BakalariLogin {
            val bakalariClientRow = db.transaction {
                BakalariClientsTable.select(
                    BakalariClientsTable.id,
                    BakalariClientsTable.refreshToken
                ).where {
                    BakalariClientsTable.url eq bakalariUrl.toString()
                }.limit(1).singleOrNull() ?: throw IllegalArgumentException(
                    "Bakalari client with url '$bakalariUrl' not found"
                )
            }
            val bakalariClientId = bakalariClientRow[BakalariClientsTable.id]
            val refreshToken = bakalariClientRow[BakalariClientsTable.refreshToken] ?: firstRefreshToken

            val response = client.submitForm(
                url = "$bakalariUrl/api/login",
                formParameters = Parameters.build {
                    append("client_id", "ANDR")
                    append("grant_type", "refresh_token")
                    append("refresh_token", refreshToken)
                }
            )

            if (response.status != HttpStatusCode.OK) {
                logger.error(
                    "Login unsuccessful. Response: [${response.status}] ${
                        response.bodyAsText().take(500)
                    }"
                )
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
                BakalariClientsTable.update(
                    where = { BakalariClientsTable.id eq bakalariClientId }
                ) {
                    it[this.refreshToken] = loginResponse.refreshToken
                    it[refreshTokenUpdatedAt] = Clock.System.now()
                }
            }

            logger.info("Bakaláři login OK")

            return loginResponse
        }

        suspend fun syncActual(
            weekDate: LocalDate,
            classIds: List<String>
        ) {
            if (classIds.isEmpty()) return
            IdCachingRegistry.flushAll()

            val weekNr = weekDate.toJavaLocalDate()[IsoFields.WEEK_OF_WEEK_BASED_YEAR]
            logger.info("Syncing timetables for week $weekNr (date: $weekDate)")

            val tokens = login()

            val actualTimetables = mutableMapOf<String, BakalariTimetable>()
            for (classId in classIds) {
                logger.info("Fetching actual timetable for class $classId")
                val response = client.get("$bakalariUrl/api/3/timetable/actual/class/$classId") {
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

                val classId = updateEntitiesAndGetClassId(classBakalariId, timetable) ?: return@forEach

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
                        val dayId = DaysTable.upsertAndGetId(DaysTable.schoolId, DaysTable.date) {
                            it[schoolId] = this@BakalariClient.schoolId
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
                                it[ActualLessonsTable.schoolId] = this@BakalariClient.schoolId
                                it[hourNumber] = atom.hourId
                                it[this.dayId] = dayId
                                it[this.classId] = classId
                                it[subjectId] = atom.subjectBakalariId
                                    ?.let { bakId -> subjectBakalariIdToId[bakId]!! }
                                it[roomId] = atom.roomBakalariId
                                    ?.let { bakId -> roomBakalariIdToId[bakId]!! }
                                it[teacherId] = atom.teacherBakalariId
                                    ?.let { bakId -> teacherBakalariIdToId[bakId]!! }
                                it[singleGroupId] = singleGroupBakalariId
                                    ?.let { bakId -> groupBakalariIdToId[bakId]!! }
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

        private val teacherBakalariIdToId = hashMapOf<BakalariId, Int>()

        private fun updateTeachers(teachers: List<BakalariTeacher>) {
            db.transaction {
                for (teacher in teachers) {
                    val id = TeachersTable.upsertAndGetId(
                        TeachersTable.schoolId,
                        TeachersTable.bakalariId,
                        onUpdateExclude = listOf(TeachersTable.uuid)
                    ) {
                        it[TeachersTable.schoolId] = this@BakalariClient.schoolId
                        it[bakalariId] = teacher.bakalariId.string
                        it[abbreviation] = teacher.abbreviation
                        it[name] = teacher.name

                        it[uuid] = Uuid.random()
                    }
                    teacherBakalariIdToId[teacher.bakalariId] = id.value
                }
            }
        }

        private val subjectBakalariIdToId = hashMapOf<BakalariId, Int>()

        private fun updateSubjects(subjects: List<BakalariSubject>) {
            db.transaction {
                for (subject in subjects) {
                    val id = SubjectsTable.upsertAndGetId(
                        SubjectsTable.schoolId,
                        SubjectsTable.bakalariId,
                        onUpdateExclude = listOf(SubjectsTable.uuid)
                    ) {
                        it[SubjectsTable.schoolId] = this@BakalariClient.schoolId
                        it[bakalariId] = subject.bakalariId.string
                        it[abbreviation] = subject.abbreviation
                        it[name] = subject.name

                        it[uuid] = Uuid.random()
                    }
                    subjectBakalariIdToId[subject.bakalariId] = id.value
                }
            }
        }

        private val roomBakalariIdToId = hashMapOf<BakalariId, Int>()

        private fun updateRooms(rooms: List<BakalariRoom>) {
            db.transaction {
                for (room in rooms) {
                    val id = RoomsTable.upsertAndGetId(
                        RoomsTable.schoolId,
                        RoomsTable.bakalariId,
                        onUpdateExclude = listOf(RoomsTable.uuid)
                    ) {
                        it[RoomsTable.schoolId] = this@BakalariClient.schoolId
                        it[bakalariId] = room.bakalariId.string
                        it[abbreviation] = room.abbreviation
                        it[name] = room.name

                        it[uuid] = Uuid.random()
                    }
                    roomBakalariIdToId[room.bakalariId] = id.value
                }
            }
        }

        private val classBakalariIdToId = hashMapOf<BakalariId, Int>()

        private fun updateClassAndGetId(studentClass: BakalariClass): Int {
            return db.transaction {
                val id = ClassesTable.upsertAndGetId(
                    ClassesTable.schoolId,
                    ClassesTable.bakalariId,
                    onUpdateExclude = listOf(ClassesTable.uuid)
                ) {
                    it[ClassesTable.schoolId] = this@BakalariClient.schoolId
                    it[bakalariId] = studentClass.bakalariId.string
                    it[abbreviation] = studentClass.abbreviation
                    it[name] = studentClass.name
                    // it[classTeacherId]

                    it[uuid] = Uuid.random()
                }
                classBakalariIdToId[studentClass.bakalariId] = id.value
                id.value
            }
        }

        private val groupBakalariIdToId = hashMapOf<BakalariId, Int>()

        private fun updateGroups(forClassId: Int, groups: List<BakalariGroup>) {
            db.transaction {
                for (group in groups) {
                    val id = GroupsTable.upsertAndGetId(
                        GroupsTable.schoolId,
                        GroupsTable.bakalariId,
                        onUpdateExclude = listOf(GroupsTable.uuid)
                    ) {
                        it[GroupsTable.schoolId] = this@BakalariClient.schoolId
                        it[bakalariId] = group.bakalariId.string
                        it[name] = group.name
                        it[abbreviation] = group.abbreviation
                        it[this.classId] = forClassId

                        it[uuid] = Uuid.random()
                    }
                    groupBakalariIdToId[group.bakalariId] = id.value
                }
            }
        }

        private fun updateEntitiesAndGetClassId(classBakalariId: String, timetable: BakalariTimetable): Int? {
            updateTeachers(timetable.teachers)
            updateSubjects(timetable.subjects)
            updateRooms(timetable.rooms)

            if (timetable.classes.size > 1) {
                logger.info(
                    "Timetable for class $classBakalariId contains ${timetable.classes.size} classes: " +
                            timetable.classes.joinToString { it.bakalariId.string }
                )
            }

            val studentClass = timetable.classes.firstOrNull { it.bakalariId.string == classBakalariId }
            val classId = if (studentClass != null) {
                updateClassAndGetId(studentClass)
            } else {
                // e.g. a week without lessons has no classes in the response
                db.transaction {
                    ClassesTable.select(ClassesTable.id).where {
                        (ClassesTable.schoolId eq this@BakalariClient.schoolId) and
                                (ClassesTable.bakalariId eq classBakalariId)
                    }.limit(1).singleOrNull()?.get(ClassesTable.id)?.value
                }
            }

            if (classId == null) {
                logger.warn("Class $classBakalariId not in the timetable response and not in the database, skipping")
                return null
            }

            updateGroups(forClassId = classId, timetable.groups)

            return classId
        }

        suspend fun syncPermanent(classIds: List<String>) {
            if (classIds.isEmpty()) return
            logger.info("Syncing permanent timetables for classes: $classIds")

            IdCachingRegistry.flushAll()

            val tokens = login()

            val permanentTimetables = mutableMapOf<String, BakalariTimetable>()

            for (classId in classIds) {
                logger.info("Fetching permanent timetable for class $classId")
                val response = client.get("$bakalariUrl/api/3/timetable/permanent/class/$classId") {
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

                val classId = updateEntitiesAndGetClassId(classBakalariId, timetable) ?: return@forEach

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
                                it[PermanentLessonsTable.schoolId] = this@BakalariClient.schoolId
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
                                    IdCachingRegistry.get<BakalariId, BakalariCycle>(cycleBakalariId)!!.abbreviation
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
}