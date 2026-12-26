package com.dailyflow.app.util

import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.min

sealed interface VoiceCommand {
    data class CompleteTask(val query: String) : VoiceCommand
    data class StartFocus(val query: String) : VoiceCommand
    data class ShiftSchedule(val shiftMinutes: Int) : VoiceCommand
    data class RescheduleTomorrow(val query: String) : VoiceCommand
    data class CreateNote(val parsedNote: ParsedNote, val isChecklist: Boolean) : VoiceCommand
    data class CreateTask(val parsedTask: ParsedTask, val rawText: String) : VoiceCommand
}

object VoiceCommandRouter {

    private val completePrefixRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:выполни|закрой|заверши|отметь(?:\s+выполненной)?|сделал[ао]?|готово|complete|finish|close|done|check\s+off)\s*(?:задачу|дело|task)?\s*(.*)$"""
    )

    private val focusPrefixRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:начни|запусти|включи|стартуй|старт|фокус|start(?:\s+focus)?|focus(?:\s+on)?|begin)\s*(?:фокус(?:\s+на)?|таймер(?:\s+на)?|выполнение|задачу|на|on|task)?\s*(.*)$"""
    )

    private val shiftRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:сдвинь|сдвинуть|отложи|передвинь|shift|push|delay)\s+.*?(?:на|by)?\s*(\d{1,3})\s*(мин(?:ут[уы]?)?|час(?:а|ов)?|m|min|mins|minutes?|h|hr|hours?).*$"""
    )

    private val shiftDefaultRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:сдвинь|отложи|передвинь)\s+(?:расписание|текущую|день|задачи).*$"""
    )

    private val rescheduleTomorrowRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:перенеси|передвинь|move|reschedule)\s+(?:задачу\s+)?(.+?)\s+(?:на\s+завтра|to\s+tomorrow)\s*$"""
    )

    private val explicitTaskPrefixRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:(?:хочу|нужно|надо|давай)\s+)?(?:создай|создать|добавь|добавить|сделай|сделать|поставь|поставить|запланируй|create|add|make|new|schedule)?\s*(?:мне\s+|пожалуйста\s+)?(?:новую\s+|новая\s+|a\s+|an\s+|the\s+)?(?:задач[ау]|дело|task)(?=\s|$|[,;:.!?)])"""
    )

    private val explicitActionGuardRegex = Regex(
        pattern = """(?iu)^\s*(?:пожалуйста\s+)?(?:выполни|закрой|заверши|сделал[ао]?|готово|complete|finish|close|done|check\s+off|фокус|focus(?:\s+on)?|запусти\s+фокус|начни\s+фокус|start\s+focus)(?=\s|$|[,;:.!?)])"""
    )

    private val noteLeadInRegex = Regex(
        pattern = """(?iu)^\s*(?:(?:пожалуйста|хочу|нужно|надо|давай|мне|нужна|нужен|себе|ещё|еще|одну|один|новую|новая|новый|новое|новые|на\s+сегодня|на\s+завтра|на\s+послезавтра|в|во|создай|создать|создадим|добавь|добавить|сделай|сделать|сделаем|запиши|записать|напиши|написать|сохрани|сохранить|зафиксируй|зафиксировать|оставь|оставить|положи|положить|помести|поместить|поставь|поставить|пометь|пометить|отметь|отметить|составь|составить|заведи|завести|открой|открыть|create|add|make|take|write|save|put|keep|jot|down|log|new|a|an|the|my|to|in|into)\s+)*(заметк(?:а|у|и|е|ой|ах|ам)?|чек[\s-]?лист(?:а|у|е|ом|ы)?|список(?:\s+(?:покупок|продуктов|дел|вещей|книг|фильмов|идей))?|notes?|checklist|shopping\s+list|memo)(?=\s|$|[,;:.!?)]).*$"""
    )

    private val noteInlineMarkerRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:в\s+заметк(?:и|у|ах|е)|как\s+заметк(?:у|а)|это\s+заметк(?:а|у)|в\s+раздел\s+замет\p{L}*|в\s+чек[\s-]?лист|to\s+(?:my\s+)?notes?|in\s+(?:my\s+)?notes?|into\s+(?:my\s+)?notes?|as\s+a\s+note)(?=\s|$|[,;:.!?)])"""
    )

    private val checklistKeywordRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:чек[\s-]?лист\p{L}*|список(?:\s+(?:покупок|продуктов|дел|вещей|книг|фильмов|идей))?|checklist|shopping\s+list)(?=\s|$|[,;:.!?)])"""
    )

    fun parseCommand(
        utterance: String,
        now: LocalDateTime = LocalDateTime.now()
    ): VoiceCommand {
        val trimmed = utterance.trim()

        // 1. Shift schedule ("сдвинь расписание на 15 минут")
        shiftRegex.matchEntire(trimmed)?.let { match ->
            val rawNum = match.groupValues[1].toIntOrNull() ?: 15
            val unit = match.groupValues[2].lowercase()
            val minutes = if (unit.startsWith("ч") || unit.startsWith("h")) rawNum * 60 else rawNum
            return VoiceCommand.ShiftSchedule(minutes.coerceIn(5, 240))
        }
        if (shiftDefaultRegex.matches(trimmed)) {
            return VoiceCommand.ShiftSchedule(15)
        }

        // 2. Reschedule task to tomorrow ("перенеси созвон на завтра")
        rescheduleTomorrowRegex.matchEntire(trimmed)?.let { match ->
            val query = match.groupValues[1].trim()
            if (query.isNotEmpty()) {
                return VoiceCommand.RescheduleTomorrow(query)
            }
        }

        // 3. Create Note / Checklist — checked before "отметь..." so "отметь в заметках ..." creates a note,
        //    while explicit task / complete / focus commands remain unaffected.
        if (!explicitTaskPrefixRegex.containsMatchIn(trimmed) &&
            !explicitActionGuardRegex.containsMatchIn(trimmed) &&
            (noteLeadInRegex.matches(trimmed) || noteInlineMarkerRegex.containsMatchIn(trimmed))
        ) {
            val isChecklist = checklistKeywordRegex.containsMatchIn(trimmed)
            val parsedNote = VoiceParser.parseNoteFromVoice(trimmed, now)
            return VoiceCommand.CreateNote(parsedNote, isChecklist)
        }

        // 4. Complete / close task ("выполни задачу пробежка", "закрой отчёт")
        completePrefixRegex.matchEntire(trimmed)?.let { match ->
            val query = match.groupValues[1].trim()
            if (query.isNotEmpty()) {
                return VoiceCommand.CompleteTask(query)
            }
        }

        // 5. Start Focus ("начни фокус на дизайн", "запусти задачу отчёт")
        focusPrefixRegex.matchEntire(trimmed)?.let { match ->
            val query = match.groupValues[1].trim()
            return VoiceCommand.StartFocus(query)
        }

        // 6. Default: Create Task
        return VoiceCommand.CreateTask(
            parsedTask = VoiceParser.parseTaskFromVoice(trimmed, now),
            rawText = trimmed
        )
    }

    /**
     * Fuzzy matches a spoken Russian/English [query] against active [candidates].
     * Returns either:
     * - emptyList() if nothing matches well enough
     * - a 1-element list if there is a clear winner
     * - up to 4 candidates if multiple tasks have close scores (for 1-tap user disambiguation)
     */
    fun findMatchingTasks(
        query: String,
        candidates: List<Task>,
        onlyPending: Boolean = true
    ): List<Task> {
        val filtered = if (onlyPending) {
            candidates.filter { it.status == TaskStatus.PENDING }
        } else {
            candidates.filter { it.status != TaskStatus.CANCELLED }
        }
        if (filtered.isEmpty()) return emptyList()

        val normQuery = normalize(query)
        if (normQuery.isBlank()) return emptyList()
        val queryTokens = tokenizeAndStem(normQuery)
        if (queryTokens.isEmpty()) return emptyList()

        val scored = filtered.mapNotNull { task ->
            val score = scoreMatch(normQuery, queryTokens, task.title)
            if (score >= 0.45) task to score else null
        }.sortedByDescending { it.second }

        if (scored.isEmpty()) return emptyList()
        if (scored.size == 1) return listOf(scored[0].first)

        val bestScore = scored[0].second
        val secondScore = scored[1].second
        if (bestScore >= 0.85 && (bestScore - secondScore) >= 0.18) {
            return listOf(scored[0].first)
        }

        return scored
            .filter { bestScore - it.second <= 0.2 }
            .take(4)
            .map { it.first }
    }

    private fun scoreMatch(normQuery: String, queryTokens: List<String>, title: String): Double {
        val normTitle = normalize(title)
        if (normTitle == normQuery) return 1.0
        if (normTitle.contains(normQuery) || normQuery.contains(normTitle)) return 0.92

        val titleTokens = tokenizeAndStem(normTitle)
        if (titleTokens.isEmpty()) return 0.0

        var matchedScore = 0.0
        for (qt in queryTokens) {
            val bestTokenSim = titleTokens.maxOfOrNull { tt -> tokenSimilarity(qt, tt) } ?: 0.0
            matchedScore += bestTokenSim
        }
        return matchedScore / queryTokens.size.toDouble()
    }

    private fun tokenSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.length >= 3 && b.length >= 3 && (a.startsWith(b) || b.startsWith(a))) return 0.9
        if (a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a))) return 0.82
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 0.0
        val dist = levenshtein(a, b)
        val sim = 1.0 - dist.toDouble() / maxLen.toDouble()
        return if (sim >= 0.65) sim else 0.0
    }

    private fun normalize(text: String): String = text
        .lowercase()
        .replace('ё', 'е')
        .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun tokenizeAndStem(normalized: String): List<String> {
        val stopWords = setOf("задача", "задачу", "дело", "на", "по", "в", "во", "к", "с", "the", "a", "to", "on", "task")
        return normalized.split(" ")
            .filter { it.length >= 2 && it !in stopWords }
            .map { stemRussianToken(it) }
    }

    private fun stemRussianToken(word: String): String {
        if (word.length < 5) return word
        val suffixes = listOf(
            "ами", "ями", "ому", "ему", "ого", "его", "ими", "ыми",
            "ой", "ей", "ом", "ем", "ах", "ях", "ую", "юю", "ия", "ие", "ий", "ый",
            "а", "я", "у", "ю", "е", "и", "ы", "о"
        )
        for (suffix in suffixes) {
            if (word.endsWith(suffix) && word.length - suffix.length >= 3) {
                return word.dropLast(suffix.length)
            }
        }
        return word
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }
}
