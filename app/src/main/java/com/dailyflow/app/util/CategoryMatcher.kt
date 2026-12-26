package com.dailyflow.app.util

import com.dailyflow.app.data.model.Category

data class CategoryMatchResult(
    val category: Category? = null,
    val cleanedText: String,
    val matchedExplicitly: Boolean = false,
    val unmatchedHashtags: List<String> = emptyList()
)

/**
 * Matches user tasks/notes (typed or spoken) to the user's real [Category] list via:
 * 1. Explicit #hashtag syntax ("#работа", "#спорт", "#work")
 * 2. Explicit spoken category phrase ("категория Работа", "в категорию Спорт", "category Work")
 * 3. User-defined category keywords (comma-separated in Category.keywords)
 * 4. Built-in RU/EN synonym dictionary mapped to the user's existing categories
 */
object CategoryMatcher {

    private val hashtagRegex = Regex("""(?iu)(?:^|\s)#([\p{L}\p{N}_-]{2,32})(?=\s|$|[,;.!?)])""")

    private val spokenCategoryRegex = Regex(
        pattern = """(?iu)(?:^|\s)(?:[,;—-]\s*)?(?:в\s+)?(?:категори[яию]|сфер[ау]|раздел|in\s+category|category)\s+([\p{L}\p{N}_-]{2,32})(?=\s|$|[,;.!?)])"""
    )

    private enum class BuiltinBucket(
        val categoryHints: Set<String>,
        val iconHints: Set<String>,
        val triggers: Set<String>
    ) {
        WORK(
            categoryHints = setOf("работа", "рабоч", "офис", "проект", "карьер", "work", "office", "job", "business"),
            iconHints = setOf("work", "computer", "videocam", "campaign", "rocket_launch"),
            triggers = setOf(
                "работа", "работ", "офис", "проект", "созвон", "встреч", "митинг", "отчет", "отчёт",
                "презентац", "клиент", "команд", "релиз", "дедлайн", "коллег", "договор", "резюме",
                "work", "office", "meeting", "sync", "client", "report", "release", "project", "slides"
            )
        ),
        HEALTH(
            categoryHints = setOf("здоров", "спорт", "фитнес", "трениров", "health", "sport", "fitness", "gym"),
            iconHints = setOf("health", "fitness_center", "sport", "spa"),
            triggers = setOf(
                "врач", "доктор", "клиник", "стоматолог", "анализ", "лекарств", "аптек", "витамин",
                "спорт", "трениров", "пробежк", "бег", "зал", "фитнес", "йог", "бассейн", "зарядк", "массаж",
                "doctor", "dentist", "clinic", "gym", "workout", "run", "yoga", "fitness", "health", "medicine"
            )
        ),
        SHOPPING(
            categoryHints = setOf("покупк", "магазин", "продукт", "шопинг", "shopping", "groceries", "buy"),
            iconHints = setOf("shopping", "local_shipping"),
            triggers = setOf(
                "купить", "покупк", "магазин", "продукт", "молоко", "хлеб", "сыр", "овощ", "фрукт",
                "заказать", "доставк", "посылк", "озон", "вайлдберриз", "маркет",
                "buy", "shopping", "grocery", "groceries", "milk", "bread", "store", "order"
            )
        ),
        FINANCE(
            categoryHints = setOf("финанс", "деньг", "бюджет", "счета", "finance", "money", "budget", "bills"),
            iconHints = setOf("finance", "savings", "paid", "account_balance"),
            triggers = setOf(
                "оплат", "налог", "банк", "перевод", "счет", "счёт", "коммуналк", "ипотек", "кредит",
                "зарплат", "бюджет", "инвестиц", "страховк", "квитанц",
                "pay", "payment", "bill", "tax", "bank", "budget", "salary", "invoice", "finance"
            )
        ),
        LEARNING(
            categoryHints = setOf("учеб", "учёб", "обучен", "курс", "образован", "learning", "study", "education"),
            iconHints = setOf("education", "science", "lightbulb"),
            triggers = setOf(
                "учеб", "учёб", "курс", "урок", "лекц", "экзамен", "зачет", "зачёт", "домашк",
                "английск", "учить", "прочитать", "книг", "конспект", "семинар", "вебинар",
                "study", "course", "lesson", "lecture", "exam", "book", "read", "learn", "homework"
            )
        ),
        PERSONAL(
            categoryHints = setOf("личн", "дом", "семья", "быт", "personal", "home", "family", "life"),
            iconHints = setOf("home", "person", "group", "child_care", "pets"),
            triggers = setOf(
                "дом", "уборк", "стирк", "готовк", "ремонт", "семья", "мам", "пап", "ребен", "ребён",
                "подарок", "праздник", "день рождения", "питом", "собак", "кот", "отпуск",
                "home", "clean", "laundry", "family", "mom", "dad", "gift", "birthday", "pet", "vacation"
            )
        )
    }

    /**
     * Parses [keywords] stored as comma/semicolon/newline-separated terms into normalized tokens.
     */
    fun parseKeywords(keywords: String?): List<String> {
        if (keywords.isNullOrBlank()) return emptyList()
        return keywords.split(",", ";", "\n")
            .map { normalize(it) }
            .filter { it.length >= 2 }
            .distinct()
    }

    /**
     * Resolves a [Category] from [text] against active [categories].
     * Cleans explicit markers (#category or "категория X") from [CategoryMatchResult.cleanedText],
     * while preserving normal task words when matched implicitly via keywords or synonyms.
     */
    fun match(
        text: String,
        categories: List<Category>,
        forTasks: Boolean = true,
        forNotes: Boolean = false
    ): CategoryMatchResult {
        if (text.isBlank()) return CategoryMatchResult(cleanedText = "")

        val eligible = categories.filter { cat ->
            !cat.isArchived && ((forTasks && cat.forTasks) || (forNotes && cat.forNotes))
        }

        var working = text
        var matchedCategory: Category? = null
        var matchedExplicitly = false
        val unmatchedHashtags = mutableListOf<String>()

        // 1. Explicit #hashtags ("#работа", "#work", "#спорт")
        val hashtagMatches = hashtagRegex.findAll(working).toList()
        val rangesToRemove = mutableListOf<IntRange>()
        for (m in hashtagMatches) {
            val rawToken = m.groupValues[1]
            val found = if (matchedCategory == null) findCategoryByDirectToken(rawToken, eligible) else null
            if (found != null) {
                matchedCategory = found
                matchedExplicitly = true
                rangesToRemove += m.range
            } else {
                unmatchedHashtags += rawToken
            }
        }
        if (rangesToRemove.isNotEmpty()) {
            for (range in rangesToRemove.sortedByDescending { it.first }) {
                working = working.removeRange(range)
            }
        }

        // 2. Explicit spoken category phrase ("категория Работа", "в категорию Спорт", "category Work")
        if (matchedCategory == null) {
            spokenCategoryRegex.find(working)?.let { m ->
                val rawToken = m.groupValues[1]
                val found = findCategoryByDirectToken(rawToken, eligible)
                if (found != null) {
                    matchedCategory = found
                    matchedExplicitly = true
                    working = working.removeRange(m.range)
                }
            }
        }

        // 3. Implicit match via user-defined Category.keywords
        val textTokens = tokenize(working)
        if (matchedCategory == null && textTokens.isNotEmpty()) {
            matchedCategory = findByCustomKeywords(working, textTokens, eligible)
        }

        // 4. Implicit match via built-in synonym dictionary -> user's existing categories
        if (matchedCategory == null && textTokens.isNotEmpty()) {
            matchedCategory = findByBuiltinSynonyms(textTokens, eligible)
        }

        val cleaned = working
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim(',', '-', '—', ':')
            .trim()

        return CategoryMatchResult(
            category = matchedCategory,
            cleanedText = cleaned.ifBlank { text.trim() },
            matchedExplicitly = matchedExplicitly,
            unmatchedHashtags = unmatchedHashtags
        )
    }

    private fun findCategoryByDirectToken(rawToken: String, categories: List<Category>): Category? {
        val normToken = normalize(rawToken)
        if (normToken.length < 2) return null
        val stemmedToken = stemRussian(normToken)

        // Exact name match
        categories.firstOrNull { normalize(it.name) == normToken }?.let { return it }

        // Stem / prefix match on category name (e.g. "работу" -> "работа", "здоровью" -> "здоровье")
        categories.firstOrNull { cat ->
            val catNorm = normalize(cat.name)
            val catStem = stemRussian(catNorm)
            catStem == stemmedToken ||
                (normToken.length >= 3 && (catNorm.startsWith(stemmedToken) || normToken.startsWith(catStem)))
        }?.let { return it }

        // Direct match against category's custom keywords
        categories.firstOrNull { cat ->
            parseKeywords(cat.keywords).any { kw ->
                val kwStem = stemRussian(kw)
                kw == normToken || kwStem == stemmedToken ||
                    (kw.length >= 3 && (normToken.startsWith(kwStem) || kw.startsWith(stemmedToken)))
            }
        }?.let { return it }

        // Direct match via built-in bucket (e.g. #work matches Russian "Работа", #спорт matches "Здоровье")
        val bucket = BuiltinBucket.values().firstOrNull { b ->
            b.categoryHints.any { hint -> normToken.startsWith(hint) || hint.startsWith(stemmedToken) } ||
                b.triggers.any { trig -> normToken.startsWith(trig) }
        }
        if (bucket != null) {
            return findCategoryForBucket(bucket, categories)
        }

        return null
    }

    private fun findByCustomKeywords(
        text: String,
        textTokens: List<String>,
        categories: List<Category>
    ): Category? {
        val normText = normalize(text)
        for (cat in categories) {
            val kws = parseKeywords(cat.keywords)
            for (kw in kws) {
                if (kw.contains(' ')) {
                    if (normText.contains(kw)) return cat
                } else {
                    val kwStem = stemRussian(kw)
                    if (textTokens.any { token ->
                            token == kw ||
                                stemRussian(token) == kwStem ||
                                (kwStem.length >= 4 && token.startsWith(kwStem))
                        }
                    ) {
                        return cat
                    }
                }
            }
        }
        return null
    }

    private fun findByBuiltinSynonyms(
        textTokens: List<String>,
        categories: List<Category>
    ): Category? {
        var bestBucket: BuiltinBucket? = null
        var bestScore = 0

        for (bucket in BuiltinBucket.values()) {
            var bucketScore = 0
            for (token in textTokens) {
                var tokenBest = 0
                for (trigger in bucket.triggers) {
                    if (trigger == "work" && token.startsWith("workout")) continue
                    val score = when {
                        token == trigger -> 3
                        trigger.length >= 4 && token.startsWith(trigger) -> if (trigger.length >= 5) 2 else 1
                        else -> 0
                    }
                    if (score > tokenBest) tokenBest = score
                }
                bucketScore += tokenBest
            }
            if (bucketScore > bestScore && findCategoryForBucket(bucket, categories) != null) {
                bestScore = bucketScore
                bestBucket = bucket
            }
        }

        return bestBucket?.let { findCategoryForBucket(it, categories) }
    }

    private fun findCategoryForBucket(
        bucket: BuiltinBucket,
        categories: List<Category>
    ): Category? {
        // 1. Name match
        categories.firstOrNull { cat ->
            val name = normalize(cat.name)
            bucket.categoryHints.any { hint -> name.startsWith(hint) || name.contains(hint) }
        }?.let { return it }

        // 2. Icon key match
        categories.firstOrNull { cat ->
            cat.icon.lowercase() in bucket.iconHints
        }?.let { return it }

        return null
    }

    private fun normalize(value: String): String = value
        .lowercase()
        .replace('ё', 'е')
        .replace(Regex("""[^\p{L}\p{N}\s_-]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun tokenize(text: String): List<String> = normalize(text)
        .split(" ")
        .filter { it.length >= 2 }

    private fun stemRussian(word: String): String {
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
}
