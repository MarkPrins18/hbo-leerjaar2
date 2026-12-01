package nl.carsharing.app.ui

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.datetime.LocalTime

/**
 * Formats [value] with exactly [decimals] decimals and the given decimal [separator];
 * a non-empty [grouping] is put between every three digits (1.190). A negative value gets a leading `-`.
 */
fun formatDecimal(value: Double, decimals: Int, separator: String, grouping: String = ""): String {
    var factor = 1L
    repeat(decimals) { factor *= 10 }
    val scaled = (value * factor).roundToLong()
    val sign = if (scaled < 0) "-" else ""
    val absolute = abs(scaled)
    val whole = (absolute / factor).toString()
    val grouped = if (grouping.isEmpty()) whole else whole.reversed().chunked(3).joinToString(grouping).reversed()
    if (decimals == 0) return sign + grouped
    val fraction = (absolute % factor).toString().padStart(decimals, '0')
    return "$sign$grouped$separator$fraction"
}

/** Formats [value] as `HH:mm`, without seconds. */
fun formatTime(value: LocalTime): String =
    "${value.hour.toString().padStart(2, '0')}:${value.minute.toString().padStart(2, '0')}"
