package com.dailyflow.app.util

import com.dailyflow.app.data.model.ChecklistItem
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

data class FormattedTextEdit(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int
)

enum class DetectedLinkType {
    URL,
    PHONE,
    EMAIL
}

data class DetectedActionLink(
    val type: DetectedLinkType,
    val label: String,
    val uri: String
)

data class NoteTemplate(
    val id: String,
    val emoji: String,
    val chipLabel: String,
    val title: String,
    val content: String,
    val isChecklist: Boolean,
    val checklistItems: List<ChecklistItem> = emptyList(),
    val defaultTag: String
)

/**
 * Pure JVM helper for lightweight text formatting, clickable URL/phone/email extraction,
 * and quick note templates.
 */
object NoteFormattingHelper {

    private val urlRegex = Regex(
        pattern = """(?iu)\b((?:https?://|www\.)[^\s<>"')\]}]+)"""
    )

    private val emailRegex = Regex(
        pattern = """(?iu)\b([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,})\b"""
    )

    private val phoneRegex = Regex(
        pattern = """(?<!\w)(\+?\d[\d\s().-]{7,18}\d)(?!\w)"""
    )

    fun wrapSelection(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        wrapper: String = "**"
    ): FormattedTextEdit {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        return if (start == end) {
            val inserted = "$wrapper$wrapper"
            val next = text.substring(0, start) + inserted + text.substring(end)
            val cursor = start + wrapper.length
            FormattedTextEdit(next, cursor, cursor)
        } else {
            val selected = text.substring(start, end)
            val alreadyWrapped = selected.startsWith(wrapper) &&
                selected.endsWith(wrapper) &&
                selected.length >= wrapper.length * 2
            if (alreadyWrapped) {
                val unwrapped = selected.removePrefix(wrapper).removeSuffix(wrapper)
                val next = text.substring(0, start) + unwrapped + text.substring(end)
                FormattedTextEdit(next, start, start + unwrapped.length)
            } else {
                val wrapped = "$wrapper$selected$wrapper"
                val next = text.substring(0, start) + wrapped + text.substring(end)
                FormattedTextEdit(next, start + wrapper.length, start + wrapper.length + selected.length)
            }
        }
    }

    fun toggleLinePrefix(
        text: String,
        cursorPos: Int,
        prefix: String
    ): FormattedTextEdit {
        val safeCursor = cursorPos.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (safeCursor - 1).coerceAtLeast(0))
            .let { if (it == -1 || safeCursor == 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', lineStart).let { if (it == -1) text.length else it }
        val line = text.substring(lineStart, lineEnd)

        return if (line.startsWith(prefix)) {
            val updated = text.substring(0, lineStart) + line.removePrefix(prefix) + text.substring(lineEnd)
            val nextCursor = (safeCursor - prefix.length).coerceAtLeast(lineStart)
            FormattedTextEdit(updated, nextCursor, nextCursor)
        } else {
            val updated = text.substring(0, lineStart) + prefix + line + text.substring(lineEnd)
            val nextCursor = safeCursor + prefix.length
            FormattedTextEdit(updated, nextCursor, nextCursor)
        }
    }

    fun insertTimestamp(
        text: String,
        cursorPos: Int,
        now: LocalDateTime = LocalDateTime.now()
    ): FormattedTextEdit {
        val safeCursor = cursorPos.coerceIn(0, text.length)
        val stamp = now.format(DateTimeFormatter.ofPattern("HH:mm"))
        val needsLeadingSpace = safeCursor > 0 && !text[safeCursor - 1].isWhitespace()
        val insertion = (if (needsLeadingSpace) " " else "") + "[$stamp] "
        val updated = text.substring(0, safeCursor) + insertion + text.substring(safeCursor)
        val nextCursor = safeCursor + insertion.length
        return FormattedTextEdit(updated, nextCursor, nextCursor)
    }

    fun insertDivider(
        text: String,
        cursorPos: Int
    ): FormattedTextEdit {
        val safeCursor = cursorPos.coerceIn(0, text.length)
        val prefix = if (safeCursor > 0 && text[safeCursor - 1] != '\n') "\n" else ""
        val insertion = "${prefix}───\n"
        val updated = text.substring(0, safeCursor) + insertion + text.substring(safeCursor)
        val nextCursor = safeCursor + insertion.length
        return FormattedTextEdit(updated, nextCursor, nextCursor)
    }

    /**
     * Extracts clickable web URLs, email addresses, and phone numbers from free-form text.
     */
    fun extractLinks(text: String): List<DetectedActionLink> {
        if (text.isBlank()) return emptyList()
        val results = mutableListOf<DetectedActionLink>()
        val seenUris = LinkedHashSet<String>()

        urlRegex.findAll(text).forEach { m ->
            val raw = m.groupValues[1].trimEnd('.', ',', ';', ':', '!', '?')
            val uri = if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                raw
            } else {
                "https://$raw"
            }
            val label = raw.removePrefix("https://").removePrefix("http://").removePrefix("www.").take(28)
            if (seenUris.add(uri.lowercase())) {
                results += DetectedActionLink(DetectedLinkType.URL, label, uri)
            }
        }

        emailRegex.findAll(text).forEach { m ->
            val email = m.groupValues[1]
            val uri = "mailto:$email"
            if (seenUris.add(uri.lowercase())) {
                results += DetectedActionLink(DetectedLinkType.EMAIL, email, uri)
            }
        }

        phoneRegex.findAll(text).forEach { m ->
            val raw = m.groupValues[1].trim()
            val digitsOnly = raw.filter { it.isDigit() }
            // Ignore date-like strings (e.g. 27.12.2026) and very short numbers
            val looksLikeDate = Regex("""^\d{2}\.\d{2}\.\d{4}$""").matches(raw)
            if (!looksLikeDate && digitsOnly.length in 9..15) {
                val dialable = if (raw.startsWith("+")) "+$digitsOnly" else digitsOnly
                val uri = "tel:$dialable"
                if (seenUris.add(uri)) {
                    results += DetectedActionLink(DetectedLinkType.PHONE, raw, uri)
                }
            }
        }

        return results.take(6)
    }

    fun buildTemplates(
        isRussian: Boolean,
        now: LocalDateTime = LocalDateTime.now()
    ): List<NoteTemplate> {
        val dateText = now.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        return if (isRussian) {
            listOf(
                NoteTemplate(
                    id = "tpl_meeting",
                    emoji = "🤝",
                    chipLabel = "Встреча",
                    title = "Итоги встречи · $dateText",
                    content = "## Участники\n• \n\n## Обсудили\n• \n\n## Решения и шаги\n• ",
                    isChecklist = false,
                    defaultTag = "встреча"
                ),
                NoteTemplate(
                    id = "tpl_shopping",
                    emoji = "🛒",
                    chipLabel = "Покупки",
                    title = "Список покупок",
                    content = "",
                    isChecklist = true,
                    checklistItems = listOf(
                        ChecklistItem(UUID.randomUUID().toString(), "Молоко", false),
                        ChecklistItem(UUID.randomUUID().toString(), "Хлеб", false),
                        ChecklistItem(UUID.randomUUID().toString(), "Овощи и фрукты", false)
                    ),
                    defaultTag = "покупки"
                ),
                NoteTemplate(
                    id = "tpl_idea",
                    emoji = "💡",
                    chipLabel = "Идея",
                    title = "Новая идея",
                    content = "## Суть идеи\n\n## Зачем это важно\n\n## Первые шаги\n• ",
                    isChecklist = false,
                    defaultTag = "идея"
                ),
                NoteTemplate(
                    id = "tpl_daily",
                    emoji = "☀️",
                    chipLabel = "План дня",
                    title = "Фокус дня · $dateText",
                    content = "## 3 главных приоритета\n• \n• \n• \n\n## Заметки и мысли\n",
                    isChecklist = false,
                    defaultTag = "день"
                )
            )
        } else {
            listOf(
                NoteTemplate(
                    id = "tpl_meeting",
                    emoji = "🤝",
                    chipLabel = "Meeting",
                    title = "Meeting notes · $dateText",
                    content = "## Attendees\n• \n\n## Key points\n• \n\n## Action items\n• ",
                    isChecklist = false,
                    defaultTag = "meeting"
                ),
                NoteTemplate(
                    id = "tpl_shopping",
                    emoji = "🛒",
                    chipLabel = "Shopping",
                    title = "Shopping list",
                    content = "",
                    isChecklist = true,
                    checklistItems = listOf(
                        ChecklistItem(UUID.randomUUID().toString(), "Milk", false),
                        ChecklistItem(UUID.randomUUID().toString(), "Bread", false),
                        ChecklistItem(UUID.randomUUID().toString(), "Fruits & vegetables", false)
                    ),
                    defaultTag = "shopping"
                ),
                NoteTemplate(
                    id = "tpl_idea",
                    emoji = "💡",
                    chipLabel = "Idea",
                    title = "New idea",
                    content = "## Core idea\n\n## Why it matters\n\n## First steps\n• ",
                    isChecklist = false,
                    defaultTag = "idea"
                ),
                NoteTemplate(
                    id = "tpl_daily",
                    emoji = "☀️",
                    chipLabel = "Daily plan",
                    title = "Daily focus · $dateText",
                    content = "## Top 3 priorities\n• \n• \n• \n\n## Notes & reflections\n",
                    isChecklist = false,
                    defaultTag = "daily"
                )
            )
        }
    }
}
