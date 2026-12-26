package com.dailyflow.app.util

data class TagExtractionResult(
    val tags: List<String> = emptyList(),
    val cleanedText: String
)

/**
 * Pure parser and normalizer for lightweight #tags (typed or spoken).
 */
object TagParser {

    private val hashtagRegex = Regex(
        pattern = """(?iu)(?:^|\s)#([\p{L}\p{N}_-]{2,24})(?=\s|$|[,;.!?)])"""
    )

    private val spokenTagRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:[,;—-]\s*)?(?:с\s+тег(?:ом|ами)|тег(?:и)?|with\s+tags?|tags?)\s+([\p{L}\p{N}_-]+(?:\s*(?:,|и|and)\s*[\p{L}\p{N}_-]+){0,3})(?=\s|$|[,;.!?)])"""
    )

    fun normalizeTag(raw: String): String? {
        val cleaned = raw
            .trim()
            .removePrefix("#")
            .replace(Regex("""[^\p{L}\p{N}_-]"""), "")
            .take(24)
        return cleaned.takeIf { it.length >= 2 }
    }

    fun mergeTags(vararg lists: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (list in lists) {
            for (raw in list) {
                val norm = normalizeTag(raw) ?: continue
                val key = norm.lowercase()
                if (seen.add(key)) {
                    result += norm
                }
            }
        }
        return result
    }

    /**
     * Extracts #hashtags and spoken tag phrases ("с тегом звонок", "with tag urgent") from [text].
     */
    fun extract(text: String): TagExtractionResult {
        if (text.isBlank()) return TagExtractionResult(cleanedText = "")

        var working = text
        val found = mutableListOf<String>()

        // 1. Explicit #tags
        val hashMatches = hashtagRegex.findAll(working).toList()
        if (hashMatches.isNotEmpty()) {
            for (m in hashMatches) {
                normalizeTag(m.groupValues[1])?.let { found += it }
            }
            for (m in hashMatches.sortedByDescending { it.range.first }) {
                working = working.removeRange(m.range)
            }
        }

        // 2. Spoken tag clauses ("с тегом звонок", "теги офис и клиент", "with tag urgent")
        val spokenMatches = spokenTagRegex.findAll(working).toList()
        if (spokenMatches.isNotEmpty()) {
            for (m in spokenMatches) {
                val rawGroup = m.groupValues[1]
                rawGroup.split(Regex("""(?iu)\s*(?:,|\s+и\s+|\s+and\s+)\s*"""))
                    .mapNotNull { normalizeTag(it) }
                    .forEach { found += it }
            }
            for (m in spokenMatches.sortedByDescending { it.range.first }) {
                working = working.removeRange(m.range)
            }
        }

        val cleaned = working
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim(',', '-', '—', ':')
            .trim()

        return TagExtractionResult(
            tags = mergeTags(found),
            cleanedText = cleaned.ifBlank { text.trim() }
        )
    }

    /**
     * Builds a frequency-sorted list of previously used tags for quick-pick suggestions.
     */
    fun collectSuggestions(
        tagLists: Iterable<List<String>>,
        limit: Int = 14
    ): List<String> {
        val counts = LinkedHashMap<String, Int>()
        val display = LinkedHashMap<String, String>()
        for (list in tagLists) {
            for (raw in list) {
                val norm = normalizeTag(raw) ?: continue
                val key = norm.lowercase()
                counts[key] = (counts[key] ?: 0) + 1
                display.putIfAbsent(key, norm)
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
            .mapNotNull { display[it.key] }
    }
}
