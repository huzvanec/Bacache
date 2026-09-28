package cz.jeme.bacache.util

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import org.postgresql.util.PGobject

fun getWeekDateByDay(dateInWeek: LocalDate, day: DayOfWeek): LocalDate {
    return dateInWeek.plus(day.isoDayNumber - dateInWeek.dayOfWeek.isoDayNumber, DateTimeUnit.DAY)
}

object DayOfWeekUtil {
    val fromDb = { value: Any ->
        val stringValue: String = when (value) {
            is PGobject -> value.value ?: ""
            else -> value.toString()
        }
        DayOfWeek.valueOf(stringValue)
    }

    val toDb = { value: DayOfWeek ->
        PGobject().apply {
            type = "dayofweek"
            this.value = value.name
        }
    }
}
