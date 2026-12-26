package com.dailyflow.app.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.roundToInt

enum class CategoryIconGroup {
    WORK,
    LIFE,
    HEALTH,
    FINANCE,
    CREATIVE,
    TRAVEL,
    SYMBOLS
}

data class CategoryIconItem(
    val key: String,
    val vector: ImageVector,
    val group: CategoryIconGroup,
    val searchTags: String
)

/**
 * Pure JVM color contrast and emoji-key helpers (100% unit-testable without Android framework).
 */
object CategoryVisualMath {
    const val EMOJI_PREFIX = "emoji:"

    fun isEmojiKey(iconKey: String?): Boolean {
        if (iconKey.isNullOrBlank()) return false
        return iconKey.startsWith(EMOJI_PREFIX) && iconKey.length > EMOJI_PREFIX.length
    }

    fun extractEmoji(iconKey: String?): String? {
        if (!isEmojiKey(iconKey)) return null
        return iconKey!!.removePrefix(EMOJI_PREFIX).trim().takeIf { it.isNotEmpty() }
    }

    fun encodeEmoji(rawEmoji: String): String {
        val cleaned = rawEmoji.removePrefix(EMOJI_PREFIX).trim()
        return if (cleaned.isEmpty()) "work" else "$EMOJI_PREFIX$cleaned"
    }

    fun parseHexToArgb(hex: String?, fallbackArgb: Int = 0xFF4F6AF5.toInt()): Int {
        if (hex.isNullOrBlank()) return fallbackArgb
        val cleaned = hex.trim().removePrefix("#")
        val parsed = cleaned.toLongOrNull(16) ?: return fallbackArgb
        return when (cleaned.length) {
            6 -> (0xFF000000L or parsed).toInt()
            8 -> parsed.toInt()
            else -> fallbackArgb
        }
    }

    fun relativeLuminance(argb: Int): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /**
     * Adjusts a category accent color so labels and icons stay readable on light and dark/AMOLED surfaces.
     * - On light surfaces: darkens bright yellows, pastels, and legacy #FFFFFF.
     * - On dark surfaces: lightens deep navy, dark brown, and legacy #000000.
     */
    fun adjustForReadableForeground(argb: Int, isDarkTheme: Boolean): Int {
        val lum = relativeLuminance(argb)
        return if (isDarkTheme) {
            when {
                lum < 0.14 -> blendArgb(argb, 0xFFF2F5FF.toInt(), 0.62)
                lum < 0.28 -> blendArgb(argb, 0xFFF2F5FF.toInt(), 0.38)
                else -> argb
            }
        } else {
            when {
                lum > 0.72 -> blendArgb(argb, 0xFF1A1E2E.toInt(), 0.56)
                lum > 0.50 -> blendArgb(argb, 0xFF1A1E2E.toInt(), 0.32)
                else -> argb
            }
        }
    }

    private fun blendArgb(from: Int, to: Int, ratio: Double): Int {
        val t = ratio.coerceIn(0.0, 1.0)
        val r1 = (from shr 16) and 0xFF
        val g1 = (from shr 8) and 0xFF
        val b1 = from and 0xFF
        val r2 = (to shr 16) and 0xFF
        val g2 = (to shr 8) and 0xFF
        val b2 = to and 0xFF
        val r = (r1 + (r2 - r1) * t).roundToInt().coerceIn(0, 255)
        val g = (g1 + (g2 - g1) * t).roundToInt().coerceIn(0, 255)
        val b = (b1 + (b2 - b1) * t).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}

/**
 * Curated Material 3 Expressive color palette for categories — harmonious in Light, Dark, and AMOLED themes.
 */
object CategoryColorPalette {
    val colors: List<String> = listOf(
        "#4F6AF5", // Indigo Flow
        "#3B82F6", // Cobalt Blue
        "#0EA5E9", // Ocean Sky
        "#06B6D4", // Cyan
        "#14B8A6", // Teal
        "#10B981", // Emerald Mint
        "#22C55E", // Forest Green
        "#84CC16", // Fresh Lime
        "#EAB308", // Warm Gold
        "#F59E0B", // Amber
        "#F97316", // Tangerine
        "#EF6C57", // Warm Coral
        "#EF4444", // Crimson
        "#EC4899", // Rose Pink
        "#D946EF", // Fuchsia
        "#A855F7", // Purple
        "#8B5CF6", // Violet
        "#6366F1", // Periwinkle
        "#8D6E63", // Warm Espresso
        "#64748B"  // Cool Slate
    )

    fun parseColor(hex: String?, fallback: Color = Color(0xFF4F6AF5)): Color {
        return Color(CategoryVisualMath.parseHexToArgb(hex, fallback.toArgb()))
    }

    fun adaptiveContentColor(hex: String?, isDarkTheme: Boolean, fallback: Color = Color(0xFF4F6AF5)): Color {
        val rawArgb = CategoryVisualMath.parseHexToArgb(hex, fallback.toArgb())
        return Color(CategoryVisualMath.adjustForReadableForeground(rawArgb, isDarkTheme))
    }

    fun adaptiveContentColor(accent: Color, isDarkTheme: Boolean): Color {
        return Color(CategoryVisualMath.adjustForReadableForeground(accent.toArgb(), isDarkTheme))
    }

    fun adaptiveContainerColor(accent: Color, isDarkTheme: Boolean): Color {
        val adjusted = adaptiveContentColor(accent, isDarkTheme)
        return adjusted.copy(alpha = if (isDarkTheme) 0.20f else 0.13f)
    }

    fun adaptiveContainerColor(hex: String?, isDarkTheme: Boolean, fallback: Color = Color(0xFF4F6AF5)): Color {
        return adaptiveContainerColor(parseColor(hex, fallback), isDarkTheme)
    }
}

/**
 * Single source of truth for all vector category icons + curated Emoji set.
 * Preserves 100% compatibility with every legacy icon key stored in Room.
 */
object CategoryIconRegistry {

    val curatedEmojis: List<String> = listOf(
        "💼", "🏠", "🏃", "💰", "🛒", "📚", "🎯", "⚡",
        "🌿", "✈️", "🎨", "❤️", "🧘", "🍳", "🎵", "💻",
        "📞", "🐾", "🎬", "🎉", "⭐", "🔥", "📝", "💡",
        "🧠", "🏋️", "🚗", "☕", "🎁", "🧾", "🛠️", "🌱",
        "📅", "📌", "🏆", "💬", "🎮", "📷", "💊", "🛌",
        "👨‍👩‍👧", "🧹", "🚀", "💎", "📦", "🎓", "🏖️", "🔔"
    )

    val allIcons: List<CategoryIconItem> = listOf(
        // WORK & PRODUCTIVITY
        CategoryIconItem("work", Icons.Default.Work, CategoryIconGroup.WORK, "работа офис карьера work office job"),
        CategoryIconItem("computer", Icons.Default.Computer, CategoryIconGroup.WORK, "компьютер ноутбук код computer laptop code"),
        CategoryIconItem("smartphone", Icons.Default.Smartphone, CategoryIconGroup.WORK, "телефон смартфон phone mobile"),
        CategoryIconItem("call", Icons.Default.Call, CategoryIconGroup.WORK, "звонок созвон call phone"),
        CategoryIconItem("email", Icons.Default.Email, CategoryIconGroup.WORK, "почта письмо email mail"),
        CategoryIconItem("videocam", Icons.Default.Videocam, CategoryIconGroup.WORK, "видео созвон митинг video meeting"),
        CategoryIconItem("mic", Icons.Default.Mic, CategoryIconGroup.WORK, "микрофон подкаст голос mic voice"),
        CategoryIconItem("headset", Icons.Default.Headset, CategoryIconGroup.WORK, "наушники звонок поддержка headset support"),
        CategoryIconItem("memory", Icons.Default.Memory, CategoryIconGroup.WORK, "техника ит чип tech chip"),
        CategoryIconItem("bug_report", Icons.Default.BugReport, CategoryIconGroup.WORK, "баг тест разработка bug dev"),
        CategoryIconItem("rocket_launch", Icons.Default.RocketLaunch, CategoryIconGroup.WORK, "старт запуск проект ракета launch project"),
        CategoryIconItem("campaign", Icons.Default.Campaign, CategoryIconGroup.WORK, "маркетинг реклама анонс marketing promo"),
        CategoryIconItem("task_alt", Icons.Default.TaskAlt, CategoryIconGroup.WORK, "задача готово цель task done"),
        CategoryIconItem("schedule", Icons.Default.Schedule, CategoryIconGroup.WORK, "время расписание таймер time schedule"),
        CategoryIconItem("today", Icons.Default.Today, CategoryIconGroup.WORK, "сегодня календарь today calendar"),
        CategoryIconItem("event", Icons.Default.Event, CategoryIconGroup.WORK, "событие встреча event meeting"),
        CategoryIconItem("alarm", Icons.Default.Alarm, CategoryIconGroup.WORK, "будильник напоминание alarm reminder"),
        CategoryIconItem("history", Icons.Default.History, CategoryIconGroup.WORK, "история повтор history"),
        CategoryIconItem("update", Icons.Default.Update, CategoryIconGroup.WORK, "обновление синхронизация update sync"),

        // LIFE, HOME & FAMILY
        CategoryIconItem("home", Icons.Default.Home, CategoryIconGroup.LIFE, "дом быт личное home personal"),
        CategoryIconItem("person", Icons.Default.Person, CategoryIconGroup.LIFE, "личное я персона person self"),
        CategoryIconItem("group", Icons.Default.Group, CategoryIconGroup.LIFE, "семья друзья команда family friends team"),
        CategoryIconItem("face", Icons.Default.Face, CategoryIconGroup.LIFE, "уход внешность лицо face care"),
        CategoryIconItem("child_care", Icons.Default.ChildCare, CategoryIconGroup.LIFE, "дети ребёнок семья kids child"),
        CategoryIconItem("pets", Icons.Default.Pets, CategoryIconGroup.LIFE, "питомцы кот собака pets dog cat"),
        CategoryIconItem("restaurant", Icons.Default.Restaurant, CategoryIconGroup.LIFE, "еда ресторан ужин food dinner"),
        CategoryIconItem("local_cafe", Icons.Default.LocalCafe, CategoryIconGroup.LIFE, "кофе кафе перерыв coffee cafe"),
        CategoryIconItem("local_dining", Icons.Default.LocalDining, CategoryIconGroup.LIFE, "обед кухня готовка dining cook"),
        CategoryIconItem("local_pizza", Icons.Default.LocalPizza, CategoryIconGroup.LIFE, "пицца еда pizza"),
        CategoryIconItem("fastfood", Icons.Default.Fastfood, CategoryIconGroup.LIFE, "перекус фастфуд snack food"),
        CategoryIconItem("local_bar", Icons.Default.LocalBar, CategoryIconGroup.LIFE, "встреча вечер бар drink party"),
        CategoryIconItem("cake", Icons.Default.Cake, CategoryIconGroup.LIFE, "праздник день рождения торт birthday party"),
        CategoryIconItem("build", Icons.Default.Build, CategoryIconGroup.LIFE, "ремонт инструменты мастер build repair"),
        CategoryIconItem("construction", Icons.Default.Construction, CategoryIconGroup.LIFE, "стройка ремонт construction"),
        CategoryIconItem("local_florist", Icons.Default.LocalFlorist, CategoryIconGroup.LIFE, "цветы сад растения flowers garden"),
        CategoryIconItem("eco", Icons.Default.Eco, CategoryIconGroup.LIFE, "эко природа растения eco nature"),
        CategoryIconItem("deck", Icons.Default.Deck, CategoryIconGroup.LIFE, "отдых дача терраса relax patio"),
        CategoryIconItem("park", Icons.Default.Park, CategoryIconGroup.LIFE, "прогулка парк природа park walk"),

        // HEALTH, SPORT & STUDY
        CategoryIconItem("health", Icons.Default.LocalHospital, CategoryIconGroup.HEALTH, "здоровье врач клиника health doctor"),
        CategoryIconItem("fitness_center", Icons.Default.FitnessCenter, CategoryIconGroup.HEALTH, "спорт зал тренировка фитнес gym workout"),
        CategoryIconItem("sport", Icons.Default.Sports, CategoryIconGroup.HEALTH, "спорт активность пробежка sport run"),
        CategoryIconItem("spa", Icons.Default.Spa, CategoryIconGroup.HEALTH, "спа релакс медитация уход spa yoga"),
        CategoryIconItem("bedtime", Icons.Default.Bedtime, CategoryIconGroup.HEALTH, "сон отдых вечер sleep night"),
        CategoryIconItem("wb_sunny", Icons.Default.WbSunny, CategoryIconGroup.HEALTH, "утро солнце энергия morning sun"),
        CategoryIconItem("smoke_free", Icons.Default.SmokeFree, CategoryIconGroup.HEALTH, "привычки зож habits"),
        CategoryIconItem("smoking_rooms", Icons.Default.SmokingRooms, CategoryIconGroup.HEALTH, "перерыв break"),
        CategoryIconItem("education", Icons.Default.School, CategoryIconGroup.HEALTH, "учёба учеба курсы обучение study school"),
        CategoryIconItem("science", Icons.Default.Science, CategoryIconGroup.HEALTH, "наука исследования опыты science"),
        CategoryIconItem("lightbulb", Icons.Default.Lightbulb, CategoryIconGroup.HEALTH, "идея инсайт обучение idea insight"),

        // FINANCE & SHOPPING
        CategoryIconItem("finance", Icons.Default.AttachMoney, CategoryIconGroup.FINANCE, "финансы деньги бюджет finance money"),
        CategoryIconItem("savings", Icons.Default.Savings, CategoryIconGroup.FINANCE, "накопления копилка сбережения savings"),
        CategoryIconItem("paid", Icons.Default.Paid, CategoryIconGroup.FINANCE, "оплата счета налоги payment bills"),
        CategoryIconItem("account_balance", Icons.Default.AccountBalance, CategoryIconGroup.FINANCE, "банк документы налоги bank"),
        CategoryIconItem("shopping", Icons.Default.ShoppingCart, CategoryIconGroup.FINANCE, "покупки магазин продукты shopping groceries"),
        CategoryIconItem("local_shipping", Icons.Default.LocalShipping, CategoryIconGroup.FINANCE, "доставка посылки заказы delivery shipping"),

        // CREATIVE & ENTERTAINMENT
        CategoryIconItem("palette", Icons.Default.Palette, CategoryIconGroup.CREATIVE, "дизайн творчество рисование design art"),
        CategoryIconItem("brush", Icons.Default.Brush, CategoryIconGroup.CREATIVE, "рисование творчество хобби brush hobby"),
        CategoryIconItem("edit", Icons.Default.Edit, CategoryIconGroup.CREATIVE, "текст заметки письмо writing notes"),
        CategoryIconItem("content_cut", Icons.Default.ContentCut, CategoryIconGroup.CREATIVE, "крафтинг монтаж салон craft cut"),
        CategoryIconItem("camera_alt", Icons.Default.CameraAlt, CategoryIconGroup.CREATIVE, "фото камера съёмка photo camera"),
        CategoryIconItem("photo_camera", Icons.Default.PhotoCamera, CategoryIconGroup.CREATIVE, "фотография контент photo"),
        CategoryIconItem("music_note", Icons.Default.MusicNote, CategoryIconGroup.CREATIVE, "музыка плейлист концерт music"),
        CategoryIconItem("movie", Icons.Default.Movie, CategoryIconGroup.CREATIVE, "кино фильмы сериалы movie cinema"),
        CategoryIconItem("sports_esports", Icons.Default.SportsEsports, CategoryIconGroup.CREATIVE, "игры гейминг хобби games"),
        CategoryIconItem("videogame_asset", Icons.Default.VideogameAsset, CategoryIconGroup.CREATIVE, "игры приставка games"),
        CategoryIconItem("casino", Icons.Default.Casino, CategoryIconGroup.CREATIVE, "настолки развлечения games fun"),
        CategoryIconItem("flutter_dash", Icons.Default.FlutterDash, CategoryIconGroup.CREATIVE, "птица хобби талисман bird"),

        // TRAVEL & PLACES
        CategoryIconItem("flight", Icons.Default.Flight, CategoryIconGroup.TRAVEL, "путешествия отпуск перелёт travel flight"),
        CategoryIconItem("hotel", Icons.Default.Hotel, CategoryIconGroup.TRAVEL, "отель отпуск поездка hotel trip"),
        CategoryIconItem("directions_car", Icons.Default.DirectionsCar, CategoryIconGroup.TRAVEL, "авто машина дорога car auto"),
        CategoryIconItem("train", Icons.Default.Train, CategoryIconGroup.TRAVEL, "поезд транспорт метро train transit"),
        CategoryIconItem("local_taxi", Icons.Default.LocalTaxi, CategoryIconGroup.TRAVEL, "такси поездка taxi"),
        CategoryIconItem("location_on", Icons.Default.LocationOn, CategoryIconGroup.TRAVEL, "место локация адрес location"),
        CategoryIconItem("place", Icons.Default.Place, CategoryIconGroup.TRAVEL, "точка место place"),
        CategoryIconItem("map", Icons.Default.Map, CategoryIconGroup.TRAVEL, "карта маршрут map route"),
        CategoryIconItem("public", Icons.Default.Public, CategoryIconGroup.TRAVEL, "мир интернет языки world web"),
        CategoryIconItem("anchor", Icons.Default.Anchor, CategoryIconGroup.TRAVEL, "море отдых якорь sea anchor"),
        CategoryIconItem("cloud", Icons.Default.Cloud, CategoryIconGroup.TRAVEL, "облако погода файлы cloud"),

        // SYMBOLS & SECURITY
        CategoryIconItem("star", Icons.Default.Star, CategoryIconGroup.SYMBOLS, "важное избранное звезда star important"),
        CategoryIconItem("favorite", Icons.Default.Favorite, CategoryIconGroup.SYMBOLS, "любовь важное сердце favorite love"),
        CategoryIconItem("flag", Icons.Default.Flag, CategoryIconGroup.SYMBOLS, "цель приоритет флаг goal flag"),
        CategoryIconItem("bookmark", Icons.Default.Bookmark, CategoryIconGroup.SYMBOLS, "закладка прочитать bookmark read"),
        CategoryIconItem("bookmarks", Icons.Default.Bookmarks, CategoryIconGroup.SYMBOLS, "подборка закладки bookmarks"),
        CategoryIconItem("notifications", Icons.Default.Notifications, CategoryIconGroup.SYMBOLS, "уведомления важное notifications"),
        CategoryIconItem("warning", Icons.Default.Warning, CategoryIconGroup.SYMBOLS, "срочно внимание warning urgent"),
        CategoryIconItem("error", Icons.Default.Error, CategoryIconGroup.SYMBOLS, "критично ошибка critical"),
        CategoryIconItem("info", Icons.Default.Info, CategoryIconGroup.SYMBOLS, "информация справка info"),
        CategoryIconItem("help", Icons.Default.Help, CategoryIconGroup.SYMBOLS, "вопросы помощь help"),
        CategoryIconItem("watch", Icons.Default.Watch, CategoryIconGroup.SYMBOLS, "часы трекер watch"),
        CategoryIconItem("vpn_key", Icons.Default.VpnKey, CategoryIconGroup.SYMBOLS, "ключи пароли доступ key password"),
        CategoryIconItem("lock", Icons.Default.Lock, CategoryIconGroup.SYMBOLS, "личное приватное замок lock private"),
        CategoryIconItem("lock_open", Icons.Default.LockOpen, CategoryIconGroup.SYMBOLS, "доступ открыто unlock"),
        CategoryIconItem("security", Icons.Default.Security, CategoryIconGroup.SYMBOLS, "безопасность документы security"),
        CategoryIconItem("shield", Icons.Default.Shield, CategoryIconGroup.SYMBOLS, "защита страховка shield"),
        CategoryIconItem("verified", Icons.Default.Verified, CategoryIconGroup.SYMBOLS, "проверено качество verified"),
        CategoryIconItem("report", Icons.Default.Report, CategoryIconGroup.SYMBOLS, "отчёт внимание report")
    )

    private val vectorByKey: Map<String, ImageVector> = allIcons.associate { it.key to it.vector }

    fun resolveVector(iconKey: String?): ImageVector {
        if (iconKey.isNullOrBlank()) return Icons.Default.Label
        return vectorByKey[iconKey.trim().lowercase()] ?: Icons.Default.Label
    }

    fun hasVectorKey(iconKey: String?): Boolean {
        if (iconKey.isNullOrBlank()) return false
        return vectorByKey.containsKey(iconKey.trim().lowercase())
    }

    fun searchIcons(query: String, group: CategoryIconGroup? = null): List<CategoryIconItem> {
        val norm = query.trim().lowercase()
        return allIcons.filter { item ->
            val groupOk = group == null || item.group == group
            val queryOk = norm.isEmpty() ||
                item.key.contains(norm, ignoreCase = true) ||
                item.searchTags.contains(norm, ignoreCase = true)
            groupOk && queryOk
        }
    }
}
