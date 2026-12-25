package io.github.vidwathnkaranth.songnotes.core.design

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val sameYear = DateTimeFormatter.ofPattern("d MMMM")
private val otherYear = DateTimeFormatter.ofPattern("d MMMM yyyy")

private fun LocalDate.short() = format(if (year == LocalDate.now().year) sameYear else otherYear)

fun day(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().short()

/** `2027-01-14` becomes “Thursday 14 January”. Null when there is no date or it is not one. */
fun setlistDate(date: String?): String? = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    ?.let { it.format(DateTimeFormatter.ofPattern("EEEE ")) + it.short() }

/** 3:05, or 1:03:05 from one hour on. */
fun clock(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}
