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

    // Optional spoken lead-in for title, e.g. "в названии укажи ...", "название задачи ...", "с названием ..."
    private val titleLeadInRegex = Regex(
        pattern = """(?iu)^\s*(?:(?:[вс]\s+)?названи(?:ем|е|и|я|ю)(?:\s+(?:задачи|заметки))?|заголовок(?:\s+(?:задачи|заметки))?|(?:with\s+)?title|name)(?:\s+(?:задачи|заметки|укажи|напиши|отметь|поставь|добавь|будет|сделай|is|set))*\s*[:,-]?\s*"""
    )

    // Natural spoken separator between title and description/body, e.g.
    // "а в описании укажи ...", "в описании ...", "описание ...", "а в тексте ...", "с текстом ...", "текст заметки ...", "description ..."
    private val descriptionSeparatorRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:[,;—-]\s*)?(?:(?:а|и)\s+)?(?:(?:в\s+)?описани[еия](?:\s+(?:задачи|заметки))?|с\s+описанием|в\s+тексте(?:\s+(?:задачи|заметки))?|с\s+текстом|текст\s+(?:задачи|заметки)|(?:а|и)\s+текст|содержани[еия]|комментари[йя]|подробност[иь]|детал[иь]|in\s+(?:the\s+)?description|with\s+description|description|with\s+text|in\s+(?:the\s+)?body|body|content|details|comment)(?:\s+(?:задачи|заметки|укажи|напиши|отметь|добавь|поставь|написать|указать|отметить|добавить|будет|сделай|is|add|put))*\s*[:,-]?\s+"""
    )

    private val noteLeadInStripRegex = Regex(
        pattern = """(?iu)^\s*(?:(?:пожалуйста|хочу|нужно|надо|давай|мне|нужна|нужен|себе|ещё|еще|одну|один|новую|новая|новый|новое|новые|в|во|создай|создать|создадим|добавь|добавить|сделай|сделать|сделаем|запиши|записать|напиши|написать|сохрани|сохранить|зафиксируй|зафиксировать|оставь|оставить|положи|положить|помести|поместить|поставь|поставить|пометь|пометить|отметь|отметить|составь|составить|заведи|завести|открой|открыть|create|add|make|take|write|save|put|keep|jot|down|log|new|a|an|the|my|to|in|into)\s+)*(?:заметк(?:а|у|и|е|ой|ах|ам)?|чек[\s-]?лист(?:а|у|е|ом|ы)?|notes?|checklist|memo)(?:\s*[:,-]\s*|\s+|$)"""
    )

    private val noteVerbOnlyStripRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:запиши|записать|сохрани|сохранить|добавь|добавить|положи|положить|помести|поместить|отметь|отметить|зафиксируй|напиши|написать|add|save|put|write|keep|jot\s+down)\s+(?:мне\s+)?"""
    )

    private val noteInlineMarkerStripRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:[,;—-]\s*)?(?:в\s+заметк(?:и|у|ах|е)|как\s+заметк(?:у|а)|это\s+заметк(?:а|у)|в\s+раздел\s+замет\p{L}*|в\s+чек[\s-]?лист|to\s+(?:my\s+)?notes?|in\s+(?:my\s+)?notes?|into\s+(?:my\s+)?notes?|as\s+a\s+note)(?=\s|$|[,;:.!?)])"""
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

        // 5. Split title and description via explicit spoken keywords or sentence period
        val (rawTitlePart, rawDescriptionPart) = splitTitleAndDescription(working)

        val cleanTitle = cleanSpacing(titleLeadInRegex.replaceFirst(rawTitlePart, ""))
            .ifBlank { cleanSpacing(stripCommandPrefixes(text)) }
        val cleanDescription = rawDescriptionPart?.let { cleanSpacing(it) }?.takeIf { it.isNotEmpty() }

        return ParsedTask(
            title = cleanTitle,
            description = cleanDescription,
            dateTime = resolvedDateTime,
            durationMinutes = durationMinutes,
            priority = priority,
            category = category
        )
    }

    private fun splitTitleAndDescription(text: String): Pair<String, String?> {
        val separatorMatch = descriptionSeparatorRegex.find(text)
        if (separatorMatch != null) {
            val before = text.substring(0, separatorMatch.range.first)
            val after = text.substring(separatorMatch.range.last + 1)
            if (before.isNotBlank() && after.isNotBlank()) {
                return before to after
            }
        }

        val sentences = text.split(".")
        if (sentences.size > 1) {
            val first = sentences.first()
            val rest = sentences.drop(1).joinToString(". ")
            if (first.isNotBlank() && rest.isNotBlank()) {
                return first to rest
            }
        }

        return text to null
    }

    fun parseNoteFromVoice(
        text: String,
        now: LocalDateTime = LocalDateTime.now()
    ): ParsedNote {
        var working = text.trim()

        // 1. Extract optional spoken date ("на завтра", "сегодня", "послезавтра", weekday)
        var targetDate: LocalDate? = null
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

        // 2. Strip note command prefixes and inline/trailing destination markers ("в заметки", "как заметку")
        val beforeLeadStrip = working
        working = noteLeadInStripRegex.replaceFirst(working, "")
        if (working == beforeLeadStrip) {
            working = noteInlineMarkerStripRegex.replace(working, " ")
            working = noteVerbOnlyStripRegex.replaceFirst(working, "")
        } else {
            working = noteInlineMarkerStripRegex.replace(working, " ")
        }
        working = stripCommandPrefixes(working)
        val stripped = cleanSpacing(working).ifBlank { cleanSpacing(stripCommandPrefixes(text)) }

        // 3. Split title and body via explicit keywords, period, or colon
        val (titlePart, bodyPart) = splitTitleAndDescription(stripped)
        val title = cleanSpacing(titleLeadInRegex.replaceFirst(titlePart, "")).ifBlank { stripped }
        val content = bodyPart?.let { cleanSpacing(it) }?.takeIf { it.isNotEmpty() } ?: stripped

        return ParsedNote(
            title = title,
            content = content,
            date = targetDate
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
    val content: String,
    val date: LocalDate? = null
)
