package cz.jeme.bacache.model

interface NamedTimetableEntity : TimetableEntity {
    val name: String?
    val abbreviation: String?
}
