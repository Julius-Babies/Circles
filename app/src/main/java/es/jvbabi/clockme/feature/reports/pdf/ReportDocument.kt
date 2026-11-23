package es.jvbabi.clockme.feature.reports.pdf

import androidx.annotation.ColorInt
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.time.Duration

/** Everything a report shows, already cut to its span and in the device's time zone. */
data class ReportDocument(
    val from: LocalDateTime,
    val to: LocalDateTime,
    val createdAt: LocalDateTime,
    /** The calendars with time in the span, grouped ones first, each group's together. */
    val calendars: List<ReportCalendar>,
    /** The groups of [calendars], for the bands around the ring. */
    val groups: List<ReportCalendarGroup>,
    /** `null` if the report leaves out the single events. */
    val events: List<ReportEvent>?,
    /** How each calendar's time is split into [ReportCalendar.periods]. */
    val breakdown: ReportBreakdown = ReportBreakdown.NONE,
) {
    val total: Duration get() = calendars.fold(Duration.ZERO) { sum, it -> sum + it.duration }
}

data class ReportCalendar(
    val id: Long,
    val name: String,
    @param:ColorInt val color: Int,
    val duration: Duration,
    val groupId: Long? = null,
    /** Its time by day or week, oldest first; only periods with time, empty without a breakdown. */
    val periods: List<ReportPeriod> = emptyList(),
)

/** A calendar's time from [start] to [end], both inclusive and within the report's span. */
data class ReportPeriod(
    val start: LocalDate,
    val end: LocalDate,
    val duration: Duration,
)

/** How a report splits each calendar's time: not at all, by day, or by week from Monday on. */
enum class ReportBreakdown {
    NONE,
    DAILY,
    WEEKLY;

    /** The first day of the period [date] lies in. */
    fun startOf(date: LocalDate): LocalDate = when (this) {
        WEEKLY -> date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
        else -> date
    }

    /** The last day of the period starting on [start]. */
    fun endOf(start: LocalDate): LocalDate = when (this) {
        WEEKLY -> start.plus(6, DateTimeUnit.DAY)
        else -> start
    }
}

data class ReportCalendarGroup(
    val id: Long,
    val name: String,
    @param:ColorInt val color: Int?,
)

/** The part of an event on one day within the span; an event across midnight has one per day. */
data class ReportEvent(
    val date: LocalDate,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val title: String,
    @param:ColorInt val color: Int,
    val calendarName: String,
    /** Real time between [start] and [end], right across a change of daylight saving time. */
    val duration: Duration,
)
