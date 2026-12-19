package com.gharledger.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object Dates {
    private val dayFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val shortFmt = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val headerFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
    private val dateTimeFmt = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)
    private val fileFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)

    fun today(): Long = LocalDate.now().toEpochDay()
    fun day(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(dayFmt)
    fun short(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(shortFmt)
    fun month(ym: YearMonth): String = ym.format(monthFmt)
    fun fileStamp(): String = LocalDate.now().format(fileFmt)

    fun header(epochDay: Long): String {
        val d = LocalDate.ofEpochDay(epochDay)
        val today = LocalDate.now()
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> if (d.year == today.year) d.format(headerFmt) else d.format(dayFmt)
        }
    }

    fun dateTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateTimeFmt)

    fun monthStart(ym: YearMonth): Long = ym.atDay(1).toEpochDay()
    fun monthEnd(ym: YearMonth): Long = ym.atEndOfMonth().toEpochDay()

    /** Material date pickers use UTC midnight millis. */
    fun epochDayToUtcMillis(epochDay: Long): Long = epochDay * 86_400_000L
    fun utcMillisToEpochDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
}
