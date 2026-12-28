package ir.darsyar.ui

import android.content.*
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import ir.darsyar.R
import ir.darsyar.data.Edition
import ir.darsyar.data.Record
import ir.darsyar.domain.*
import java.io.File
import kotlinx.coroutines.*

@Composable
fun OpenSheet(path: String) {
    val ctx = LocalContext.current
    val vm = model.current
    Action("باز کردن PDF", id = R.drawable.books) {
        runCatching {
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", File(path))
                ctx.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/pdf")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                )
            }
            .onFailure { vm.say("برنامهٔ نمایش PDF در دسترس نیست") }
    }
}

@Composable
fun ExamTools(bookId: Long, rows: List<Entry>) {
    val ctx = LocalContext.current
    val vm = model.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val picker =
        rememberLauncherForActivityResult(OpenMultipleDocuments()) { uris ->
            scope.launch {
                busy = true
                var count = 0
                var failed = 0
                try {
                    for (uri in uris.distinct()) {
                        val file =
                            File(
                                File(ctx.filesDir, "media").apply { mkdirs() },
                                java.util.UUID.randomUUID().toString() + ".pdf",
                            )
                        try {
                            val (name, questions) =
                                withContext(Dispatchers.IO) {
                                    val cr = ctx.contentResolver
                                    val name =
                                        cr.query(
                                                uri,
                                                arrayOf(OpenableColumns.DISPLAY_NAME),
                                                null,
                                                null,
                                                null,
                                            )
                                            ?.use {
                                                if (it.moveToFirst()) it.getString(0) else null
                                            } ?: "سؤال‌های PDF"
                                    cr.openInputStream(uri)!!.use { src ->
                                        file.outputStream().use { out ->
                                            val buf = ByteArray(8192)
                                            var size = 0
                                            while (true) {
                                                val n = src.read(buf)
                                                if (n < 0) break
                                                size += n
                                                require(size <= 32 * 1024 * 1024)
                                                out.write(buf, 0, n)
                                            }
                                        }
                                    }
                                    require(
                                        file.inputStream().use { String(it.readNBytesCompat()) } ==
                                            "%PDF-"
                                    )
                                    PDFBoxResourceLoader.init(ctx.applicationContext)
                                    name to
                                        runCatching {
                                                PDDocument.load(file).use { doc ->
                                                    require(doc.numberOfPages <= 200)
                                                    parseSheet(PDFTextStripper().getText(doc))
                                                        .take(500)
                                                }
                                            }
                                            .getOrDefault(emptyList())
                                }
                            vm.save(
                                Record(
                                    bookId = bookId,
                                    entry =
                                        Entry(
                                            kind = Kind.QUESTION,
                                            front = name,
                                            pdf = file.absolutePath,
                                            tag = name,
                                        ),
                                ),
                                true,
                            )
                            for (q in questions.asReversed()) vm.save(
                                Record(bookId = bookId, entry = q.copy(tag = name)),
                                true,
                            )
                            count += questions.size
                        } catch (e: CancellationException) {
                            file.delete()
                            throw e
                        } catch (e: Exception) {
                            file.delete()
                            failed++
                        }
                    }
                    message =
                        "سؤال استخراج‌شده: " +
                            count.fa() +
                            " • فایل ناموفق: " +
                            failed.fa() +
                            "؛ متن و کلید را قبل از آزمون بررسی کن."
                } finally {
                    busy = false
                }
            }
        }
    if (busy) LinearProgressIndicator()
    else
        Action("افزودن سؤال از PDF", id = R.drawable.books) {
            picker.launch(arrayOf("application/pdf"))
        }
    Hint("PDF متنی و شماره‌دار تا ۳۲ مگابایت و ۲۰۰ صفحه. برای اسکن، سؤال را دستی وارد کن.")
    if (message.isNotEmpty()) Hint(message)
    if (rows.any { it.ready }) QuizButton(rows.filter { it.ready })
    else Hint("برای شروع آزمون، پاسخ درست حداقل یک سؤال را ذخیره کن.")
}

private fun java.io.InputStream.readNBytesCompat() =
    ByteArray(5).also { java.io.DataInputStream(this).readFully(it) }

@Composable
fun QuizButton(rows: List<Entry>) {
    var quiz by remember { mutableStateOf(emptyList<Entry>()) }
    Action(
        "آماده‌ام، بریم برای آزمون • " + rows.size.fa(),
        true,
        R.drawable.bolt,
        Modifier.fillMaxWidth(),
    ) {
        quiz =
            if (rows.all { Edition.task(it) != null }) rows.sortedBy { Edition.task(it)?.number }
            else rows.shuffled()
    }
    if (quiz.isNotEmpty()) Quiz(quiz) { quiz = emptyList() }
}

internal fun units(e: Entry) = Edition.task(e)?.weight ?: 1

internal fun earned(e: Entry, input: String) =
    Edition.task(e)?.score(input) ?: if (answerMatches(input, e.back)) 1 else 0

@Composable
internal fun Quiz(items: List<Entry>, close: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    val answers = remember { mutableStateMapOf<Int, String>() }
    val adjusted = remember { mutableStateMapOf<Int, Int>() }
    var sent by remember { mutableStateOf(false) }
    val q = items[index]
    val task = Edition.task(q)
    val weight = items.sumOf { units(it) }
    fun score(i: Int) = adjusted[i] ?: earned(items[i], answers[i].orEmpty())
    key(sent, index) {
        Sheet(
            if (sent) "کارنامهٔ آزمون" else "سؤال " + (index + 1).fa() + " از " + items.size.fa(),
            close,
        ) {
            if (!sent) {
                if (task == null) Hint("پاسخ سفید امتیاز ندارد.")
                else Hint(task.title + " • " + if (task.weight == 2) "یک نمره" else "نیم نمره")
                Bar((index + 1f) / items.size)
                if (task != null && task.passage.isNotEmpty()) {
                    var show by remember { mutableStateOf(false) }
                    Action(if (show) "بستن متن" else "خواندن متن ناصر") { show = !show }
                    if (show) Text(task.passage)
                }
                if (task != null && task.bank.isNotBlank()) Hint(task.bank)
                Title(task?.prompt ?: q.front, size = 18)
                if (q.image.isNotBlank())
                    Photo(q.image, Modifier.fillMaxWidth().height(170.dp), true)
                q.pdf?.let { OpenSheet(it) }
                if (task != null && task.choices.isNotEmpty()) {
                    task.choices.forEachIndexed { i, opt ->
                        val chosen = answers[index] == opt
                        Action(
                            (i + 1).toString() + ") " + opt,
                            chosen,
                            mod = Modifier.fillMaxWidth(),
                        ) {
                            answers[index] = if (chosen) "" else opt
                        }
                    }
                } else {
                    if (task?.number in listOf(20, 21, 23, 24))
                        Hint("دو پاسخ را با ویرگول جدا کن. حروف بزرگ و کوچک نام‌ها را رعایت کن.")
                    Field("جواب تو", answers[index].orEmpty(), true) { answers[index] = it }
                    Dictate { answers[index] = (answers[index].orEmpty() + " " + it).trim() }
                }
                Rail {
                    if (index > 0) Action("قبلی") { index-- }
                    if (index < items.lastIndex) Action("بعدی", true) { index++ }
                    else Action("ارسال آزمون", true, R.drawable.done) { sent = true }
                }
            } else {
                val total = items.indices.sumOf { score(it) }
                val right = items.indices.count { score(it) == units(items[it]) }
                val blank = items.indices.count { answers[it].isNullOrBlank() }
                val partial = items.indices.count { score(it) in 1 until units(items[it]) }
                Panel(bg = Mint) {
                    Title("نمره " + grade(total, weight).fa() + " از ۲۰", R.drawable.star)
                    Hint(
                        "درست " +
                            right.fa() +
                            " • غلط " +
                            (items.size - right - blank - partial).fa() +
                            " • ناقص " +
                            partial.fa() +
                            " • سفید " +
                            blank.fa()
                    )
                    if (weight == 50 && items.all { Edition.task(it) != null })
                        Hint("بارم برگه " + (total / 2.0).fa() + " از ۲۵")
                }
                Hint(
                    "پاسخ‌های تشریحی را با نمونه مقایسه کن. اگر معنی یکسان است، امتیاز را اصلاح کن."
                )
                items.forEachIndexed { i, e ->
                    val t = Edition.task(e)
                    val n = score(i)
                    val max = units(e)
                    val input = answers[i].orEmpty()
                    Panel(bg = if (n == max) Mint else Peach) {
                        Hint(
                            (t?.title ?: "سؤال " + (i + 1).fa()) +
                                " • " +
                                when {
                                    input.isBlank() -> "سفید"
                                    n == max -> "درست"
                                    n > 0 -> "ناقص"
                                    else -> "غلط"
                                }
                        )
                        Title(t?.prompt ?: e.front, size = 16)
                        Text("جواب تو: " + input.ifBlank { "سفید" })
                        Text("پاسخ درست: " + e.back)
                        if (t != null) Hint(t.explanation)
                        TeacherButton(e, input)
                        if (input.isNotBlank())
                            Rail {
                                Action(if (n == max) "تغییر به غلط" else "پذیرش پاسخ") {
                                    adjusted[i] = if (n == max) 0 else max
                                }
                                if (max == 2 && n != 1) Action("نیم نمره") { adjusted[i] = 1 }
                            }
                    }
                }
                Action("پایان", true) { close() }
            }
        }
    }
}
