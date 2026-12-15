package cz.jeme.bacache.service

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.bakalari.BakalariServerException
import cz.jeme.bacache.model.db.ActualUpdatesTable
import cz.jeme.bacache.model.db.ClassesTable
import cz.jeme.bacache.util.apiException
import io.ktor.http.*
import kotlinx.datetime.LocalDate
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.jdbc.select
import kotlin.time.Clock
import kotlin.time.Instant

class SchoolWeekService(
    private val db: DatabaseRegistry,
    private val syncer: Syncer,
    private val settings: SystemSettingsService
) : Service {
    data class SchoolWeekData(val bakalariOnline: Boolean?, val dataTimestamp: Instant)

    /** Makes sure the actual timetables of all classes of the school are cached for the week starting on [monday]. */
    suspend fun ensureWholeSchoolWeek(schoolId: EntityID<Int>, monday: LocalDate, update: Boolean): SchoolWeekData {
        // najdi třídy školy, pro které nám chybí rozvrh nebo by měly být aktualizovány a dotáhni je
        val classBakaIdsToUpdate = db.transaction {
            val updateCutoff = Clock.System.now() - settings.teacherActualTimetableTtl
            ClassesTable.join(
                ActualUpdatesTable,
                JoinType.LEFT,
                ClassesTable.id,
                ActualUpdatesTable.classId,
                additionalConstraint = { ActualUpdatesTable.monday eq monday }
            ).select(ClassesTable.bakalariId)
                .where {
                    (ClassesTable.schoolId eq schoolId) and (
                            ActualUpdatesTable.classId.isNull() or (
                                    if (update) ActualUpdatesTable.updatedAt lessEq updateCutoff
                                    else Op.FALSE
                                    )
                            )
                }
                .map { it[ClassesTable.bakalariId] }
        }

        var bakalariOnline: Boolean? = null

        // nic k synchronizaci = bakaláře jsme vůbec nekontaktovali
        if (classBakaIdsToUpdate.isNotEmpty()) {
            try {
                syncer.syncActual(schoolId.value, monday, classBakaIdsToUpdate)
                bakalariOnline = true
            } catch (_: BakalariServerException) {
                bakalariOnline = false
                // bakaláři nejedou, musíme ověřit, jestli máme dostatek cachovaných dat,
                // abychom vůbec dokázali postavit celoškolní rozvrh
                val enoughCachedData = db.transaction {
                    val classCount = ClassesTable
                        .select(ClassesTable.id)
                        .where { ClassesTable.schoolId eq schoolId }
                        .count()

                    val updatedClassCount = ActualUpdatesTable.join(
                        ClassesTable,
                        JoinType.INNER,
                        ActualUpdatesTable.classId,
                        ClassesTable.id
                    ).select(ActualUpdatesTable.classId)
                        .where {
                            (ClassesTable.schoolId eq schoolId) and (ActualUpdatesTable.monday eq monday)
                        }
                        // .withDistinct() // věříme unique indexu
                        .count()

                    classCount == updatedClassCount
                }

                if (!enoughCachedData) apiException(
                    HttpStatusCode.BadGateway,
                    "Bakalari server is not available and no data is cached"
                )
            }
        }

        // najdi nejstarší třídní data školy a prohlaš je za data celoškolního rozvrhu
        // nemůžeme zaručit, že té třídě nepřistála do rozvrhu hodina s hledaným učitelem / v hledané místnosti
        val dataTimestamp: Instant = db.transaction {
            val minUpdatedAt = ActualUpdatesTable.updatedAt.min()

            ActualUpdatesTable.join(
                ClassesTable,
                JoinType.INNER,
                ActualUpdatesTable.classId,
                ClassesTable.id
            ).select(minUpdatedAt)
                .where { (ClassesTable.schoolId eq schoolId) and (ActualUpdatesTable.monday eq monday) }
                .single()[minUpdatedAt]
        } ?: apiException(HttpStatusCode.BadGateway, "No timetable data available")

        return SchoolWeekData(bakalariOnline = bakalariOnline, dataTimestamp = dataTimestamp)
    }
}
