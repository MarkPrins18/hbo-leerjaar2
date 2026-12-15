package nl.carsharing.app.ui.util

import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Contract times are [Instant]s; the UI shows them in the time zone of the device. */
fun Instant.toLocal(zone: TimeZone = TimeZone.currentSystemDefault()): LocalDateTime = toLocalDateTime(zone)
