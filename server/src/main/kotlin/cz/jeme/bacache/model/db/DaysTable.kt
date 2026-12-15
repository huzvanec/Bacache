package cz.jeme.bacache.model.db

import cz.jeme.bacache.model.bakalari.DayType
import cz.jeme.bacache.util.DayOfWeekUtil
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.datetime.date

object DaysTable : IntIdTable("days") {
    val schoolId = reference(
        "school_id", SchoolsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val date = date("date")

    val dayOfWeek = customEnumeration(
        name = "day_of_week", sql = "dayofweek",
        fromDb = DayOfWeekUtil.fromDb,
        toDb = DayOfWeekUtil.toDb
    )

    val dayType = customEnumeration(
        "day_type",
        "daytype",
        fromDb = DayType.fromDb,
        toDb = DayType.toDb
    )

    val dayDescription = text("day_description").nullable().default(null)

    init {
        uniqueIndex("uidx_days_school_date", schoolId, date)
    }
}
