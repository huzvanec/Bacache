package cz.jeme.bacache.util

import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaZoneOffset
import java.time.OffsetDateTime
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toJavaInstant

fun Instant.atOffset(offset: FixedOffsetTimeZone): OffsetDateTime = toJavaInstant().atOffset(offset.toJavaZoneOffset())
fun Instant.atUTC() = atOffset(TimeZone.UTC)

fun Clock.nowAtOffset(offset: FixedOffsetTimeZone) = now().atOffset(offset)
fun Clock.nowAtUTC() = now().atUTC()