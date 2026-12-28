package ir.darsyar.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Subject(val title: String, val words: String, val pattern: String)

val subjects =
    listOf(
        Subject(
            "ریاضی و هندسه",
            "ریاض|هندسه|حساب|جبر|آمار|گسسته|مثلثات|math|algebra|calculus",
            "π   ∑   √",
        ),
        Subject("فیزیک", "فیزیک|مکانیک|الکتریسیته|physics|کوانتوم", "Ω   Δ   λ"),
        Subject("شیمی", "شیمی|chemistry|عنصر", "H₂O    C"),
        Subject("زیست‌شناسی", "زیست|ژن|سلول|گیاه|biology|dna", "A   T   G"),
        Subject(
            "برنامه‌نویسی و کامپیوتر",
            "برنامه|رایانه|کامپیوتر|انفورماتیک|کدنویسی|وب|پایتون|جاوا|داده|الگوریتم|هوشمصنوعی|نرمافزار|python|html|java|css|php|computer|code|sql|c[+][+]|c#",
            "{ }   01",
        ),
        Subject(
            "زبان انگلیسی",
            "انگلیسی|english|زبانخارجه|زبانخارجی|واژگان|grammar|ielts|تافل|آیلتس|زبان$",
            "A   B   C",
        ),
        Subject(
            "فارسی و ادبیات",
            "فارسی|ادبیات|شعر|شاعر|نگارش|ادبی|شاهنامه|حافظ|دستورزبان|persian",
            "الف    ب",
        ),
        Subject("تاریخ", "تاریخ|تمدن|history", "Ⅰ   Ⅱ   Ⅲ"),
        Subject("جغرافیا", "جغراف|زمینشناسی|geograph|اقلیم|اطلس", "◯   +   △"),
        Subject("عربی", "عرب|صرفونحو|arabic", "ض   ع   ح"),
        Subject("دینی", "دین|قرآن|قران|اسلام|معارف|هدیههایآسمان|پیامهایآسمان|احکام", "☆   ✧   ☾"),
        Subject("نقشه‌کشی فنی", "نقشهکشی|رسمفنی|معماری|اتوکد|طراحیفنی|autocad", "△   +   ◇"),
        Subject(
            "شبکه و سیستم‌عامل",
            "شبکه|سیستمعامل|سرور|لینوکس|ویندوز|linux|network|windows|server",
            "01   ↔   10",
        ),
        Subject("سایر درس‌ها", "", "✧   ◯   ☆"),
    )

fun String.key() = lowercase().replace('ي', 'ی').replace('ك', 'ک').replace(Regex("[\\s‌_-]"), "")

private val specificTopics =
    listOf(
            12 to
                "سیستمعامل|پیکربندی|نصبوراهاندازیسیستم|مدیریتشبکه|operatingsystem|tcp/ip|ccna|مسیریابی",
            11 to "نقشهکشی|نقشهخوانی|ترسیمفنی|نقشههایفنی|سالیدورک|solidworks|technicaldrawing",
            4 to
                "برنامهنویسی|توسعهبرنامه|تولیدمحتوا|تولیدرسانه|طراحیوب|پایگاهداده|دانشفنیپایهکامپیوتر|تفکروسوادرسانه|فناوریاطلاعات|کاروفناوری|هوشمصنوعی|کاتلین|kotlin|javascript|اندروید|اندرویداستودیو|programming",
            0 to "حسابان|انتگرال|مشتق|احتمال|تابع|معادلات|دیفرانسیل|geometry|statistics",
            6 to "علوموفنونادبی|آرایههایادبی|نگارش|املا|دستورزبانفارسی",
            5 to "زبانانگلیسی|زبانعمومی|زبانتخصصی|زبان[0-9]|vision[123]|prospect|مکالمهانگلیسی",
            1 to "حرکتشناسی|الکترومغناطیس|الکتریسیته|دینامیک|ترمودینامیک",
            2 to "استوکیومتری|جدولتناوبی|واکنشهایشیمیایی",
            3 to "ژنتیک|بدنانسان|زیستشناسی|علومزیستی",
            10 to "دینوزندگی|هدیههایآسمانی|پیامهایآسمانی|اصولعقاید|تعلیماتدینی",
        )
        .map { (id, words) -> id to Regex(words) }
private val generalTopics =
    listOf(12, 11, 2, 3, 1, 0, 9, 10, 7, 8, 6, 5, 4).map { it to Regex(subjects[it].words) }
private val marks = Regex("[\\p{M}ـ\\u200e\\u200f]")

fun identify(name: String): Int {
    val title = name.key().digits().replace(marks, "")
    return specificTopics.firstOrNull { it.second.containsMatchIn(title) }?.first
        ?: generalTopics.firstOrNull { it.second.containsMatchIn(title) }?.first
        ?: subjects.lastIndex
}

fun String.digits() = map { it.digitToIntOrNull()?.toString() ?: it.toString() }.joinToString("")

fun Any.fa() =
    toString().map { if (it in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[it - '0'] else it }.joinToString("")

data class Chapter(val name: String, val read: Boolean = false) : java.io.Serializable

data class Book(
    val name: String = "",
    val subject: Int = -1,
    val color: Int = -1,
    val image: String = "",
    val total: Int = 0,
    val page: Int = 0,
    val chapters: List<Chapter> = emptyList(),
    val pinned: Boolean = false,
    val exam: Long? = null,
    val examMinute: Int? = null,
    val highest: Int = 0,
    val finished: Boolean = false,
    val websiteId: String = "",
    val transferId: String = java.util.UUID.randomUUID().toString(),
) : java.io.Serializable {
    val topic
        get() = if (subject < 0) identify(name) else subject

    val progress
        get() =
            when {
                total > 0 -> (page * 100L / total).toInt()
                chapters.isNotEmpty() -> chapters.count { it.read } * 100 / chapters.size
                else -> 0
            }

    val seed
        get() = name.hashCode() and Int.MAX_VALUE

    fun nextStep(): String =
        when {
            progress == 100 -> "تمومش کردی! وقت مرور نکته‌هاست."
            total > 0 -> "صفحهٔ ${(page + 1).fa()} رو بخون. فقط همین یک صفحه!"
            chapters.any { !it.read } -> "از فصل «${chapters.first { !it.read }.name}» شروع کن."
            else -> "یک صفحه بخون و یک نکته ازش بنویس."
        }

    fun upcomingExam(day: Long, minute: Int): Long {
        val date = exam ?: return Long.MAX_VALUE
        val start = examMinute ?: 1440
        return if (date < day || date == day && start < minute) Long.MAX_VALUE
        else date * 1440 + start
    }

    fun countdown(day: LocalDate, minute: Int? = null): String {
        val n = ChronoUnit.DAYS.between(day, LocalDate.ofEpochDay(exam ?: return ""))
        return when {
            n == 0L && minute != null && examMinute != null -> {
                val left = examMinute - minute
                when {
                    left < 0 -> "زمان شروع گذشت"
                    left == 0 -> "الان وقت امتحانه!"
                    left < 60 -> "${left.fa()} دقیقه تا امتحان"
                    left % 60 == 0 -> "${(left / 60).fa()} ساعت تا امتحان"
                    else -> "${(left / 60).fa()} ساعت و ${(left % 60).fa()} دقیقه تا امتحان"
                }
            }
            n == 0L -> "امروز امتحان داری"
            n < 0 -> "امتحان گذشت"
            else -> "${n.fa()} روز تا امتحان"
        }
    }
}

enum class Kind(val title: String) {
    NOTE("نوت"),
    QUESTION("سؤال"),
    CARD("فلش‌کارت"),
}

val states = listOf("بی‌پاسخ", "در حال یادگیری", "یاد گرفتم")
val levels = listOf("آسان", "متوسط", "سخت")

data class Entry(
    val kind: Kind = Kind.NOTE,
    val front: String = "",
    val back: String = "",
    val page: String = "",
    val chapter: String = "",
    val tag: String = "",
    val color: Int = 0,
    val image: String = "",
    val audio: String = "",
    val pdf: String? = null,
    val pinned: Boolean = false,
    val difficulty: Int = 1,
    val status: Int = 0,
    val answered: Boolean = false,
    val due: Long = 0,
    val interval: Int = 0,
    val reviewed: Int = 0,
) : java.io.Serializable {
    val ready
        get() =
            back.isNotBlank() || (kind == Kind.NOTE && (audio.isNotBlank() || image.isNotBlank()))

    val location
        get() =
            listOf(
                    if (page.isBlank()) "" else "صفحهٔ ${page.fa()}",
                    chapter,
                    if (tag.isBlank()) "" else "#$tag",
                )
                .filter(String::isNotBlank)
                .joinToString("  •  ")

    fun matches(q: String) = listOf(front, back, chapter, tag, page).any { q.key() in it.key() }

    fun grade(score: Int, now: Long): Entry {
        val days =
            when (score) {
                0 -> 0
                1 -> 1
                else -> (interval * 2 + 2).coerceAtMost(90)
            }
        return copy(
            due = now + if (days == 0) 600000L else days * 86400000L,
            interval = days,
            reviewed = reviewed + 1,
            status = if (score == 2) 2 else 1,
        )
    }
}

data class Profile private constructor(val firstName: String, val lastName: String) {
    val fullName
        get() = "$firstName $lastName"

    companion object {
        private val spaces = Regex("[\\s\\p{Z}]+")
        private val name = Regex("[\\p{L}\\p{M} ‌’'.‐‑-]+")

        fun normalize(value: String) = value.trim().replace(spaces, " ")

        fun valid(value: String): Boolean {
            val cleaned = normalize(value)
            return cleaned.length <= 64 && cleaned.any { it.isLetter() } && name.matches(cleaned)
        }

        fun from(first: String, last: String): Profile? =
            if (valid(first) && valid(last)) Profile(normalize(first), normalize(last)) else null
    }
}

data class Options(
    val sound: Boolean = true,
    val vibration: Boolean = true,
    val reminder: Boolean = false,
    val goal: Int = 30,
    val minutes: Int = 25,
    val until: Long = 0,
    val remaining: Long = 0,
    val profile: Profile? = null,
)
