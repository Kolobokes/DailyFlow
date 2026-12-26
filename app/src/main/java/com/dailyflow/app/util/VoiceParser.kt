package com.dailyflow.app.util

import com.dailyflow.app.data.model.Priority
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object VoiceParser {

    private val prefixRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:создай|добавь|поставь|запланируй|напомни(?:\s+мне)?|запиши|create|add|schedule|remind(?:\s+me)?(?:\s+to)?)\s+(?:новую\s+)?(?:задачу|дело|событие|напоминание|заметку|чек-?лист|task|note|checklist)?\s*"""
    )

    private val bareTypePrefixRegex = Regex(
        pattern = """(?iu)^\s*(?:задача|задачу|заметка|заметку|чек-?лист|task|note|checklist)\s*[:,-]?\s*"""
    )

    private val relativeTimeRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:через|in)\s+(\d{1,2})\s*(час(?:а|ов)?|минут(?:у|ы)?|мин|hours?|hrs?|h|minutes?|mins?|m)(?=\s|$|[,;.!?)])"""
    )

    private val colonTimeRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:в\s+|на\s+|at\s+)?([01]?\d|2[0-3])[:.]([0-5]\d)\s*(утра|дня|вечера|ночи|am|pm)?(?=\s|$|[,;.!?)])"""
    )

    private val spokenHourRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:в\s+|на\s+|at\s+)([01]?\d|2[0-3])\s*(утра|дня|вечера|ночи|час(?:а|ов)?|am|pm)(?=\s|$|[,;.!?)])"""
    )

    private val durationHoursRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:на\s+|for\s+)?(\d+(?:[.,]\d+)?)\s*(?:ч|час(?:а|ов)?|hours?|hrs?|h)(?=\s|$|[,;.!?)])"""
    )

    private val durationMinutesRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:на\s+|for\s+)?(\d{1,3})\s*(?:м|мин|минут(?:у|ы)?|mins?|minutes?)(?=\s|$|[,;.!?)])"""
    )

    private val dayAfterTomorrowRegex = Regex("""(?iu)(?:^|\s)(?:на\s+)?послезавтра(?=\s|$|[,;.!?)])""")
    private val tomorrowRegex = Regex("""(?iu)(?:^|\s)(?:на\s+)?(?:завтра|tomorrow)(?=\s|$|[,;.!?)])""")
    private val todayRegex = Regex("""(?iu)(?:^|\s)(?:на\s+)?(?:сегодня|today)(?=\s|$|[,;.!?)])""")

    private val weekdayRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:в\s+|во\s+|на\s+|on\s+)?(понедельник|вторник|среду|среда|четверг|пятницу|пятница|субботу|суббота|воскресенье|monday|tuesday|wednesday|thursday|friday|saturday|sunday)(?=\s|$|[,;.!?)])"""
    )

    private val highPriorityRegex = Regex("""(?iu)(?:^|\s)(?:срочно|важно|критично|высокий\s+приоритет|urgent|important)(?=\s|$|[,;.!?)])""")

    fun parseTaskFromVoice(
        text: String,
        now: LocalDateTime = LocalDateTime.now()
    ): ParsedTask {
        var working = stripCommandPrefixes(text)

        val priority = extractPriority(text)
        working = highPriorityRegex.replace(working, " ")

        val category = extractCategory(text)

        var targetDate: LocalDate? = null
        var targetTime: LocalTime? = null
        var durationMinutes: Int? = null

        // 1. Relative offset ("через 2 часа", "in 30 minutes")
        relativeTimeRegex.find(working)?.let { match ->
            val amount = match.groupValues[1].toLongOrNull() ?: 0L
            val unit = match.groupValues[2].lowercase()
            if (amount > 0L) {
                val computed = if (unit.startsWith("ч") || unit.startsWith("h")) {
                    now.plusHours(amount)
                } else {
                    now.plusMinutes(amount)
                }
                targetDate = computed.toLocalDate()
                targetTime = computed.toLocalTime().withSecond(0).withNano(0)
                working = working.removeRange(match.range)
            }
        }

        // 2. Date keywords
        if (targetDate == null) {
            when {
                dayAfterTomorrowRegex.containsMatchIn(working) -> {
                    targetDate = now.toLocalDate().plusDays(2)
                    working = dayAfterTomorrowRegex.replaceFirst(working, " ")
                }
                tomorrowRegex.containsMatchIn(working) -> {
                    targetDate = now.toLocalDate().plusDays(1)
                    working = tomorrowRegex.replaceFirst(working, " ")
                }
                todayRegex.containsMatchIn(working) -> {
                    targetDate = now.toLocalDate()
                    working = todayRegex.replaceFirst(working, " ")
                }
                else -> {
                    weekdayRegex.find(working)?.let { match ->
                        val targetDow = parseDayOfWeek(match.groupValues[1])
                        if (targetDow != null) {
                            val currentDow = now.dayOfWeek.value
                            val diff = (targetDow.value - currentDow + 7) % 7
                            val daysToAdd = if (diff == 0) 7L else diff.toLong()
                            targetDate = now.toLocalDate().plusDays(daysToAdd)
                            working = working.removeRange(match.range)
                        }
                    }
                }
            }
        }

        // 3. Explicit HH:mm or spoken hour ("в 10 утра", "в 7 вечера", "at 3 pm")
        if (targetTime == null) {
            colonTimeRegex.find(working)?.let { match ->
                val rawHour = match.groupValues[1].toIntOrNull()
                val minute = match.groupValues[2].toIntOrNull()
                val period = match.groupValues[3].lowercase()
                if (rawHour != null && minute != null) {
                    val hour = adjustHourForPeriod(rawHour, period)
                    if (hour in 0..23 && minute in 0..59) {
                        targetTime = LocalTime.of(hour, minute)
                        working = working.removeRange(match.range)
                    }
                }
            }
        }
        if (targetTime == null) {
            spokenHourRegex.find(working)?.let { match ->
                val rawHour = match.groupValues[1].toIntOrNull()
                val period = match.groupValues[2].lowercase()
                if (rawHour != null) {
                    val hour = adjustHourForPeriod(rawHour, period)
                    if (hour in 0..23) {
                        targetTime = LocalTime.of(hour, 0)
                        working = working.removeRange(match.range)
                    }
                }
            }
        }

        // 4. Optional duration ("на 1.5 часа", "30 мин")
        durationHoursRegex.find(working)?.let { match ->
            val hrs = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (hrs != null && hrs > 0.0 && hrs <= 12.0) {
                durationMinutes = (hrs * 60.0).toInt().coerceIn(15, 720)
                working = working.removeRange(match.range)
            }
        }
        if (durationMinutes == null) {
            durationMinutesRegex.find(working)?.let { match ->
                val mins = match.groupValues[1].toIntOrNull()
                if (mins != null && mins in 5..720) {
                    durationMinutes = mins
                    working = working.removeRange(match.range)
                }
            }
        }

        val resolvedDateTime = when {
            targetDate != null && targetTime != null -> LocalDateTime.of(targetDate, targetTime)
            targetDate != null -> LocalDateTime.of(targetDate, LocalTime.of(9, 0))
            targetTime != null -> {
                val baseDate = if (targetTime!!.isBefore(now.toLocalTime())) {
                    now.toLocalDate().plusDays(1)
                } else {
                    now.toLocalDate()
                }
                LocalDateTime.of(baseDate, targetTime)
            }
            else -> null
        }

        val sentences = working.split(".")
        val cleanTitle = cleanSpacing(sentences.firstOrNull().orEmpty())
            .ifBlank { cleanSpacing(stripCommandPrefixes(text)) }
        val description = if (sentences.size > 1) {
            cleanSpacing(sentences.drop(1).joinToString(". ")).takeIf { it.isNotEmpty() }
        } else {
            null
        }

        return ParsedTask(
            title = cleanTitle,
            description = description,
            dateTime = resolvedDateTime,
            durationMinutes = durationMinutes,
            priority = priority,
            category = category
        )
    }

    fun parseNoteFromVoice(text: String): ParsedNote {
        val stripped = cleanSpacing(stripCommandPrefixes(text))
        val sentences = stripped.split(".")
        val title = cleanSpacing(sentences.firstOrNull().orEmpty()).ifBlank { stripped }
        val content = if (sentences.size > 1) {
            cleanSpacing(sentences.drop(1).joinToString(". "))
        } else {
            stripped
        }

        return ParsedNote(
            title = title,
            content = content
        )
    }

    private fun stripCommandPrefixes(text: String): String {
        var result = text.trim()
        result = prefixRegex.replaceFirst(result, "")
        result = bareTypePrefixRegex.replaceFirst(result, "")
        return result.trim()
    }

    private fun cleanSpacing(value: String): String = value
        .replace(Regex("""\s+"""), " ")
        .trim()
        .trim(',', '-', '—', ':')
        .trim()

    private fun adjustHourForPeriod(hour: Int, period: String): Int {
        return when {
            period.startsWith("вечер") || period == "pm" -> {
                if (hour in 1..11) hour + 12 else hour
            }
            period == "дня" -> {
                if (hour in 1..6) hour + 12 else hour
            }
            period == "ночи" -> {
                if (hour == 12) 0 else hour
            }
            period.startsWith("утр") || period == "am" -> {
                if (hour == 12) 0 else hour
            }
            else -> hour
        }
    }

    private fun parseDayOfWeek(word: String): DayOfWeek? = when (word.lowercase()) {
        "понедельник", "monday" -> DayOfWeek.MONDAY
        "вторник", "tuesday" -> DayOfWeek.TUESDAY
        "среду", "среда", "wednesday" -> DayOfWeek.WEDNESDAY
        "четверг", "thursday" -> DayOfWeek.THURSDAY
        "пятницу", "пятница", "friday" -> DayOfWeek.FRIDAY
        "субботу", "суббота", "saturday" -> DayOfWeek.SATURDAY
        "воскресенье", "sunday" -> DayOfWeek.SUNDAY
        else -> null
    }

    private fun extractPriority(text: String): Priority {
        return when {
            text.contains(Regex("""(?iu)(важно|срочно|высокий|критично|urgent|important)""")) -> Priority.HIGH
            text.contains(Regex("""(?iu)(неважно|низкий|позже|low)""")) -> Priority.LOW
            else -> Priority.MEDIUM
        }
    }

    private fun extractCategory(text: String): String? {
        return when {
            text.contains(Regex("""(?iu)(работа|офис|проект|встреча|созвон|work|meeting)""")) -> "work"
            text.contains(Regex("""(?iu)(дом|семья|личное|home|personal)""")) -> "personal"
            text.contains(Regex("""(?iu)(здоровье|спорт|врач|тренировка|пробежк|health|gym)""")) -> "health"
            text.contains(Regex("""(?iu)(учёба|учеба|образование|курс|study)""")) -> "education"
            text.contains(Regex("""(?iu)(покупки|магазин|купить|деньги|shopping)""")) -> "shopping"
            else -> null
        }
    }
}

data class ParsedTask(
    val title: String,
    val description: String? = null,
    val dateTime: LocalDateTime? = null,
    val durationMinutes: Int? = null,
    val priority: Priority = Priority.MEDIUM,
    val category: String? = null
)

data class ParsedNote(
    val title: String,
    val content: String
)
