package com.example.features.schedule.model

import com.example.core.model.WeekdayArabic
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure-Kotlin RFC 5545 (.ics) calendar exporter for weekly academic schedules
 * and one-off published schedule exceptions (makeup lectures / cancellations).
 * Safe to unit-test in plain local JVM tests.
 */
object ScheduleCalendarExporter {

    private const val DEFAULT_WEEKLY_COUNT = 16

    fun escapeIcsText(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
        .replace("\r", "\\n")
        .replace(",", "\\,")
        .replace(";", "\\;")

    fun weekdayToIcsByDay(day: WeekdayArabic): String = when (day) {
        WeekdayArabic.SATURDAY -> "SA"
        WeekdayArabic.SUNDAY -> "SU"
        WeekdayArabic.MONDAY -> "MO"
        WeekdayArabic.TUESDAY -> "TU"
        WeekdayArabic.WEDNESDAY -> "WE"
        WeekdayArabic.THURSDAY -> "TH"
    }

    private fun weekdayToCalendarDay(day: WeekdayArabic): Int = when (day) {
        WeekdayArabic.SATURDAY -> Calendar.SATURDAY
        WeekdayArabic.SUNDAY -> Calendar.SUNDAY
        WeekdayArabic.MONDAY -> Calendar.MONDAY
        WeekdayArabic.TUESDAY -> Calendar.TUESDAY
        WeekdayArabic.WEDNESDAY -> Calendar.WEDNESDAY
        WeekdayArabic.THURSDAY -> Calendar.THURSDAY
    }

    fun parseHourMinute(raw: String): Pair<Int, Int>? {
        val normalized = raw.trim()
            .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
            .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
            .replace("ص", "AM")
            .replace("م", "PM")
        val match = Regex("""(\d{1,2})\s*:\s*(\d{2})\s*(AM|PM)?""", RegexOption.IGNORE_CASE)
            .find(normalized) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val amPm = match.groupValues[3].uppercase()
        if (minute !in 0..59) return null
        if (amPm == "PM" && hour in 1..11) hour += 12
        if (amPm == "AM" && hour == 12) hour = 0
        if (hour !in 0..23) return null
        return hour to minute
    }

    private fun formatIcsLocalDateTime(cal: Calendar): String {
        return "%04d%02d%02dT%02d%02d00".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }

    private fun formatIcsUtcTimestamp(millis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        return "%04d%02d%02dT%02d%02d%02dZ".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND)
        )
    }

    private fun nextOccurrenceCalendar(
        referenceMillis: Long,
        targetDay: WeekdayArabic,
        hour: Int,
        minute: Int,
        timeZone: TimeZone
    ): Calendar {
        val targetDow = weekdayToCalendarDay(targetDay)
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
            val currentDow = get(Calendar.DAY_OF_WEEK)
            var deltaDays = targetDow - currentDow
            if (deltaDays < 0) deltaDays += 7
            add(Calendar.DAY_OF_YEAR, deltaDays)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun buildCalendarIcs(
        entries: List<CourseScheduleEntry>,
        exceptions: List<ScheduleException>,
        calendarName: String,
        referenceMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        weeklyRepeatCount: Int = DEFAULT_WEEKLY_COUNT
    ): String {
        val dtStamp = formatIcsUtcTimestamp(referenceMillis)
        val lines = mutableListOf<String>()
        lines += "BEGIN:VCALENDAR"
        lines += "VERSION:2.0"
        lines += "PRODID:-//Academic Department Portal//Schedule Exporter//AR"
        lines += "CALSCALE:GREGORIAN"
        lines += "METHOD:PUBLISH"
        lines += "X-WR-CALNAME:${escapeIcsText(calendarName.ifBlank { "جدول المحاضرات" })}"

        entries.sortedWith(compareBy({ it.dayOfWeek.sortOrder }, { it.startTime }, { it.courseCode }))
            .forEach { entry ->
                val startPair = parseHourMinute(entry.startTime) ?: (8 to 0)
                val endPair = parseHourMinute(entry.endTime) ?: ((startPair.first + 1).coerceAtMost(23) to startPair.second)
                val startCal = nextOccurrenceCalendar(referenceMillis, entry.dayOfWeek, startPair.first, startPair.second, timeZone)
                val endCal = (startCal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, endPair.first)
                    set(Calendar.MINUTE, endPair.second)
                    if (!after(startCal)) add(Calendar.HOUR_OF_DAY, 1)
                }
                val summary = buildString {
                    append(entry.courseName)
                    if (entry.courseCode.isNotBlank()) append(" (${entry.courseCode})")
                    append(" - ${entry.sessionType.arabicLabel}")
                }
                val description = buildList {
                    if (entry.instructorName.isNotBlank()) add("الأستاذ: ${entry.instructorName}")
                    if (entry.academicTerm.isNotBlank()) add("الفصل: ${entry.academicTerm}")
                    if (entry.notes.isNotBlank()) add("ملاحظات: ${entry.notes}")
                }.joinToString("\n")

                lines += "BEGIN:VEVENT"
                lines += "UID:sched-${entry.id.ifBlank { "${entry.courseCode}_${entry.dayOfWeek.name}" }}@academic-dept.local"
                lines += "DTSTAMP:$dtStamp"
                lines += "DTSTART:${formatIcsLocalDateTime(startCal)}"
                lines += "DTEND:${formatIcsLocalDateTime(endCal)}"
                lines += "RRULE:FREQ=WEEKLY;COUNT=$weeklyRepeatCount;BYDAY=${weekdayToIcsByDay(entry.dayOfWeek)}"
                lines += "SUMMARY:${escapeIcsText(summary)}"
                if (entry.room.isNotBlank()) lines += "LOCATION:${escapeIcsText(entry.room)}"
                if (description.isNotBlank()) lines += "DESCRIPTION:${escapeIcsText(description)}"
                lines += "END:VEVENT"
            }

        exceptions
            .filter { it.status == ScheduleChangeStatus.PUBLISHED || it.status == ScheduleChangeStatus.CANCELLED }
            .sortedBy { it.eventDateMillis }
            .forEach { ex ->
                val startPair = parseHourMinute(ex.newStartTime)
                    ?: parseHourMinute(ex.originalTimeRange.substringBefore("-"))
                    ?: (8 to 0)
                val endPair = parseHourMinute(ex.newEndTime)
                    ?: parseHourMinute(ex.originalTimeRange.substringAfter("-", ""))
                    ?: ((startPair.first + 1).coerceAtMost(23) to startPair.second)

                val baseMillis = if (ex.eventDateMillis > 0L) ex.eventDateMillis else referenceMillis
                val startCal = Calendar.getInstance(timeZone).apply {
                    timeInMillis = baseMillis
                    set(Calendar.HOUR_OF_DAY, startPair.first)
                    set(Calendar.MINUTE, startPair.second)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val endCal = (startCal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, endPair.first)
                    set(Calendar.MINUTE, endPair.second)
                    if (!after(startCal)) add(Calendar.HOUR_OF_DAY, 1)
                }

                val isCancelled = ex.changeType == ScheduleChangeType.CANCELLATION || ex.status == ScheduleChangeStatus.CANCELLED
                val prefix = if (isCancelled) "[ملغاة] " else "[${ex.changeType.arabicLabel}] "
                val summary = buildString {
                    append(prefix)
                    append(ex.courseName)
                    if (ex.courseCode.isNotBlank()) append(" (${ex.courseCode})")
                }
                val location = when {
                    ex.deliveryMode == ScheduleDeliveryMode.ONLINE && ex.onlineMeetingUrl.isNotBlank() -> ex.onlineMeetingUrl
                    ex.newRoom.isNotBlank() -> ex.newRoom
                    ex.originalRoom.isNotBlank() -> ex.originalRoom
                    else -> ""
                }
                val description = buildList {
                    if (ex.instructorName.isNotBlank()) add("الأستاذ: ${ex.instructorName}")
                    add("نوع التغيير: ${ex.changeType.arabicLabel}")
                    if (ex.deliveryMode == ScheduleDeliveryMode.ONLINE && ex.onlineMeetingUrl.isNotBlank()) {
                        add("رابط المحاضرة: ${ex.onlineMeetingUrl}")
                    }
                    if (ex.reason.isNotBlank()) add("السبب: ${ex.reason}")
                }.joinToString("\n")

                lines += "BEGIN:VEVENT"
                lines += "UID:exc-${ex.id.ifBlank { "${ex.courseCode}_${ex.eventDateMillis}" }}@academic-dept.local"
                lines += "DTSTAMP:$dtStamp"
                lines += "DTSTART:${formatIcsLocalDateTime(startCal)}"
                lines += "DTEND:${formatIcsLocalDateTime(endCal)}"
                lines += "STATUS:${if (isCancelled) "CANCELLED" else "CONFIRMED"}"
                lines += "SUMMARY:${escapeIcsText(summary)}"
                if (location.isNotBlank()) lines += "LOCATION:${escapeIcsText(location)}"
                if (ex.deliveryMode == ScheduleDeliveryMode.ONLINE && ex.onlineMeetingUrl.startsWith("http", ignoreCase = true)) {
                    lines += "URL:${ex.onlineMeetingUrl.trim()}"
                }
                if (description.isNotBlank()) lines += "DESCRIPTION:${escapeIcsText(description)}"
                lines += "END:VEVENT"
            }

        lines += "END:VCALENDAR"
        return lines.joinToString("\r\n") + "\r\n"
    }
}
