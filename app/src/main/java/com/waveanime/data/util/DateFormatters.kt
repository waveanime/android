package com.waveanime.data.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object DateFormatters {
    private const val RECENT_RELEASE_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L

    private val hourFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)

    private val dayMonthFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)

    fun formatReleaseDayHeader(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val date = Instant.ofEpochMilli(timestampMs).atZone(zoneId).toLocalDate()
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val daysDiff = ChronoUnit.DAYS.between(date, today)
        return when {
            daysDiff <= 0L -> "Aujourd'hui"
            daysDiff == 1L -> "Hier"
            daysDiff == 2L -> "Avant-hier"
            else -> date.format(dayMonthFormatter)
        }
    }

    fun formatReleaseHour(
        timestampMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return Instant.ofEpochMilli(timestampMs)
            .atZone(zoneId)
            .toLocalTime()
            .format(hourFormatter)
    }

    fun formatRelativeAge(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        val weeks = days / 7L
        val months = days / 30L
        val years = days / 365L

        return when {
            minutes < 2L -> "à l'instant"
            minutes < 60L -> "il y a $minutes min"
            hours < 24L -> "il y a $hours h"
            days < 7L -> "il y a $days jour${if (days > 1L) "s" else ""}"
            weeks < 5L -> "il y a $weeks semaine${if (weeks > 1L) "s" else ""}"
            months < 12L -> "il y a $months mois"
            else -> "il y a $years an${if (years > 1L) "s" else ""}"
        }
    }

    fun isRecentRelease(
        timestampMs: Long?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (timestampMs == null) return false
        val diff = nowMs - timestampMs
        return diff in 0L..RECENT_RELEASE_WINDOW_MS
    }
}
