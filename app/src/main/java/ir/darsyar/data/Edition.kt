package ir.darsyar.data

import android.content.Context
import ir.darsyar.domain.*
import java.io.File
import org.json.JSONObject

data class StudyFile(
    val id: String,
    val title: String,
    val subject: Int,
    val pages: Int,
    val color: Int,
    val folder: String,
    val size: Long,
    val sha: String,
)

class PaperTask(val source: JSONObject) {
    val number = source.getInt("num")
    val weight = source.getInt("weight")
    val prompt = source.getString("front")
    val key = source.getString("answer")
    val explanation = source.getString("why")

    private fun list(name: String) =
        source.getJSONArray(name).let { a -> List(a.length()) { a.getString(it) } }

    val choices = list("choices")
    val bank = source.getString("bank")
    val passage = source.getString("passage")
    val title = "علوی • سؤال " + number.fa()
    val front =
        listOf(
                passage,
                bank,
                prompt,
                choices.mapIndexed { i, s -> (i + 1).toString() + ") " + s }.joinToString("\n"),
            )
            .filter { it.isNotBlank() }
            .joinToString("\n\n")

    fun score(answer: String): Int {
        if (answer.isBlank()) return 0
        fun simple(s: String): String {
            val clean = s.replace('’', '\'').replace(Regex("""[.,،;/؛\s]+"""), " ").trim()
            return if (number == 20 || number == 21) clean else clean.lowercase()
        }
        val text = simple(answer)
        if (
            list("keys").any { k ->
                simple(k) == text ||
                    (k.length == 1 && k.first().isDigit() && answerMatches(text, k))
            }
        )
            return weight
        if (number in 20..21) {
            val words = text.split(" ").filter { it != "and" }
            if (words.size in 1..2) return simple(key).split(" ").count { it in words }
        }
        if (number in 23..24) {
            val words = text.split(" ")
            if (words.size <= 2)
                return simple(key).split(" ").filterIndexed { i, s -> words.getOrNull(i) == s }.size
        }
        return 0
    }
}

object Edition {
    const val ENGLISH = "210125"
    private const val previous = "206323bd-afa2-46b6-808f-9c090e5a700f"
    var books = listOf<StudyFile>()
        private set

    var tasks = listOf<PaperTask>()
        private set

    fun load(ctx: Context) {
        if ("edition.json" !in ctx.assets.list("privateStudy").orEmpty()) return
        val root =
            ctx.assets.open("privateStudy/edition.json").bufferedReader().use {
                JSONObject(it.readText())
            }
        val files = root.getJSONArray("books")
        books =
            List(files.length()) { i ->
                val o = files.getJSONObject(i)
                StudyFile(
                    o.getString("id"),
                    o.getString("title"),
                    o.getInt("subject"),
                    o.getInt("pages"),
                    i % 13,
                    o.getString("folder"),
                    o.getLong("size"),
                    o.getString("sha"),
                )
            }
        val exam = root.getJSONArray("questions")
        tasks = List(exam.length()) { PaperTask(exam.getJSONObject(it)) }
    }

    fun file(b: Book) =
        books.firstOrNull {
            b.transferId == "school-" + it.id || it.id == ENGLISH && b.transferId == previous
        }

    fun task(e: Entry) =
        tasks.firstOrNull { it.title == e.chapter && it.key == e.back && it.front == e.front }

    suspend fun insert(ctx: Context, dao: LibraryDao, existing: List<ShelfBook>) {
        for (f in books) {
            val english = f.id == ENGLISH
            val old = existing.find { file(it.book) == f }
            val b =
                Book(
                    name = f.title,
                    subject = f.subject,
                    color = f.color,
                    total = f.pages,
                    transferId = "school-" + f.id,
                    pinned = english,
                    exam = if (english) 20817L else null,
                )
            val id = old?.id ?: dao.addBook(ShelfBook(book = b))
            if (old != null && old.book.total == 0)
                dao.save(old.copy(book = old.book.copy(total = f.pages)))
            if (english) {
                val image = File(ctx.filesDir, "media/height-alavi.png")
                image.parentFile?.mkdirs()
                ctx.assets.open("privateStudy/height.png").use { input ->
                    image.outputStream().use { input.copyTo(it) }
                }
                for (t in tasks.asReversed()) {
                    dao.save(
                        Record(
                            bookId = id,
                            entry =
                                Entry(
                                    kind = Kind.QUESTION,
                                    front = t.front,
                                    back = t.key,
                                    chapter = t.title,
                                    tag = "نوبت اول",
                                    page = if (t.number <= 21) "1" else "2",
                                    answered = true,
                                    status = 1,
                                    image = if (t.number == 13) image.absolutePath else "",
                                ),
                        )
                    )
                }
            }
        }
    }
}
