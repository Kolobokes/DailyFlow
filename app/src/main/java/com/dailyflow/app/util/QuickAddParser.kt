package com.dailyflow.app.util

import com.dailyflow.app.data.model.Category
import java.time.LocalDate
import java.time.LocalTime

data class QuickAddParseResult(
    val cleanTitle: String,
    val detectedDate: LocalDate? = null,
    val detectedTime: LocalTime? = null,
    val detectedDurationMinutes: Int? = null,
    val detectedCategoryId: String? = null,
    val detectedCategoryName: String? = null,
    val matchedCategoryExplicitly: Boolean = false,
    val detectedTags: List<String> = emptyList()
) {
    val hasAnyDetection: Boolean
        get() = detectedDate != null ||
            detectedTime != null ||
            detectedDurationMinutes != null ||
            detectedCategoryId != null ||
            detectedTags.isNotEmpty()
}

object QuickAddParser {

    private val timeRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:в\s+|at\s+)?([01]?\d|2[0-3])[:.]([0-5]\d)(?=\s|$|[,;!?)])"""
    )

    private val durationHoursRegex = Regex(
        pattern = """(?iu)(?:^|\s)(\d+(?:[.,]\d+)?)\s*(?:ч|час(?:а|ов)?|h|hr|hrs|hour|hours)(?=\s|$|[,;!?)])"""
    )

    private val durationMinutesRegex = Regex(
        pattern = """(?iu)(?:^|\s)(\d{1,3})\s*(?:м|мин|min|mins|minute|minutes)(?=\s|$|[,;!?)])"""
    )

    private val dayAfterTomorrowRegex = Regex(
        pattern = """(?iu)(?:^|\s)(послезавтра)(?=\s|$|[,;!?)])"""
    )

    private val tomorrowRegex = Regex(
        pattern = """(?iu)(?:^|\s)(завтра|tomorrow)(?=\s|$|[,;!?)])"""
    )

    private val todayRegex = Regex(
        pattern = """(?iu)(?:^|\s)(сегодня|today)(?=\s|$|[,;!?)])"""
    )

    fun parse(
        input: String,
        referenceDate: LocalDate = LocalDate.now(),
        categories: List<Category> = emptyList(),
        forTasks: Boolean = true
    ): QuickAddParseResult {
        if (input.isBlank()) {
            return QuickAddParseResult(cleanTitle = "")
        }

        var working = input
        var detectedDate: LocalDate? = null
        var detectedTime: LocalTime? = null
        var detectedDuration: Int? = null

        // 0. Category match (#category, spoken "категория X", custom keywords, or smart synonyms)
        val categoryMatch = if (categories.isNotEmpty()) {
            CategoryMatcher.match(
                text = working,
                categories = categories,
                forTasks = forTasks,
                forNotes = !forTasks
            )
        } else {
            null
        }
        if (categoryMatch != null && categoryMatch.matchedExplicitly) {
            working = categoryMatch.cleanedText
        }

        // 0b. Extract remaining #hashtags as lightweight tags
        val tagExtraction = TagParser.extract(working)
        val detectedTags = tagExtraction.tags
        if (detectedTags.isNotEmpty()) {
            working = tagExtraction.cleanedText
        }

        // 1. Date keywords (check "послезавтра" before "завтра")
        when {
            dayAfterTomorrowRegex.containsMatchIn(working) -> {
                detectedDate = referenceDate.plusDays(2)
                working = dayAfterTomorrowRegex.replaceFirst(working, " ")
            }
            tomorrowRegex.containsMatchIn(working) -> {
                detectedDate = referenceDate.plusDays(1)
                working = tomorrowRegex.replaceFirst(working, " ")
            }
            todayRegex.containsMatchIn(working) -> {
                detectedDate = referenceDate
                working = todayRegex.replaceFirst(working, " ")
            }
        }

        // 2. Time HH:mm or HH.mm
        timeRegex.find(working)?.let { match ->
            val hour = match.groupValues[1].toIntOrNull()
            val minute = match.groupValues[2].toIntOrNull()
            if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
                detectedTime = LocalTime.of(hour, minute)
                working = working.removeRange(match.range)
            }
        }

        // 3. Duration (hours or minutes)
        durationHoursRegex.find(working)?.let { match ->
            val rawHours = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (rawHours != null && rawHours > 0.0 && rawHours <= 12.0) {
                detectedDuration = (rawHours * 60.0).toInt().coerceIn(15, 720)
                working = working.removeRange(match.range)
            }
        }
        if (detectedDuration == null) {
            durationMinutesRegex.find(working)?.let { match ->
                val mins = match.groupValues[1].toIntOrNull()
                if (mins != null && mins in 5..720) {
                    detectedDuration = mins
                    working = working.removeRange(match.range)
                }
            }
        }

        val cleaned = working
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim(',', '-', '—')
            .trim()

        return QuickAddParseResult(
            cleanTitle = cleaned.ifBlank { input.trim() },
            detectedDate = detectedDate,
            detectedTime = detectedTime,
            detectedDurationMinutes = detectedDuration,
            detectedCategoryId = categoryMatch?.category?.id,
            detectedCategoryName = categoryMatch?.category?.name,
            matchedCategoryExplicitly = categoryMatch?.matchedExplicitly == true,
            detectedTags = detectedTags
        )
    }
}
