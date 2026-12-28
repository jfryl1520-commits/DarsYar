package ir.darsyar.ui

import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import ir.darsyar.*
import ir.darsyar.R
import ir.darsyar.data.*
import ir.darsyar.domain.*
import java.io.File
import kotlinx.coroutines.*

@Composable
fun Details(row: ShelfBook, back: () -> Unit) {
    val vm = model.current
    val entries = library.current.items.filter { it.bookId == row.id }
    val b = row.book
    var edit by rememberSaveable { mutableStateOf(false) }
    var del by rememberSaveable { mutableStateOf(false) }
    var kind by rememberSaveable {
        mutableStateOf(if (Edition.file(b)?.id == Edition.ENGLISH) Kind.QUESTION else Kind.NOTE)
    }
    var chapters by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf<Record?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableIntStateOf(0) }
    var level by rememberSaveable { mutableIntStateOf(0) }
    var tag by rememberSaveable { mutableStateOf("") }
    val group = entries.filter { it.entry.kind == kind }
    val result =
        group.filter {
            it.entry.matches(query) &&
                (kind != Kind.QUESTION || it.entry.accept(status, level, tag))
        }
    LazyColumn(contentPadding = margins, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Action("→   بازگشت به قفسه") { back() } }
        item {
            Panel(bg = Sky) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(b, Modifier.width(104.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Title(b.name, size = 19)
                        Hint(subjects[b.topic].title)
                        if (b.exam != null) ExamBadge(b)
                        Hint(
                            if (b.total > 0)
                                "صفحهٔ ${b.page.fa()} از ${b.total.fa()} • ${b.progress.fa()}٪"
                            else "پیشرفت ${b.progress.fa()}٪"
                        )
                        Bar(b.progress / 100f)
                    }
                }
                Edition.file(b)?.let { CourseFiles(row, it) }
                if (b.total > 0 && b.page < b.total) {
                    Action("صفحهٔ ${(b.page + 1).fa()} رو خوندم", id = R.drawable.done) {
                        vm.save(row.copy(book = b.copy(page = b.page + 1)))
                    }
                }
                Rail {
                    Action("ثبت مطالعه و ویرایش", true, R.drawable.pencil) { edit = true }
                    Action("حذف کتاب", danger = true) { del = true }
                }
                if (b.chapters.isNotEmpty()) {
                    Action(
                        "فصل‌های خوانده‌شده  ${b.chapters.count{it.read}.fa()} از ${b.chapters.size.fa()}"
                    ) {
                        chapters = !chapters
                    }
                    if (chapters)
                        b.chapters.forEachIndexed { i, c ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    c.read,
                                    { done ->
                                        vm.save(
                                            row.copy(
                                                book =
                                                    b.copy(
                                                        chapters =
                                                            b.chapters.mapIndexed { j, x ->
                                                                if (i == j) x.copy(read = done)
                                                                else x
                                                            }
                                                    )
                                            )
                                        )
                                    },
                                )
                                Text(c.name)
                            }
                        }
                }
            }
        }
        item {
            Rail {
                Kind.entries.forEach { k ->
                    Action(k.title + "  " + entries.count { it.entry.kind == k }.fa(), kind == k) {
                        kind = k
                        query = ""
                        level = 0
                        status = 0
                        tag = ""
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Action(
                    "افزودن ${kind.title} جدید",
                    true,
                    R.drawable.magic,
                    Modifier.fillMaxWidth(),
                ) {
                    draft = Record(bookId = row.id, entry = Entry(kind = kind))
                }
                if (kind == Kind.QUESTION) ExamTools(row.id, result.map { it.entry })
                if (group.isNotEmpty()) {
                    if (kind == Kind.NOTE) PdfButton(b.name, group.map { it.entry })
                    Field("جست‌وجو", query) { query = it }
                    if (kind == Kind.QUESTION)
                        Filters(status, level, tag, { status = it }, { level = it }, { tag = it })
                }
            }
        }
        if (result.isEmpty())
            item {
                Empty(
                    if (group.isEmpty()) "اولین ${kind.title} را همین‌جا ثبت کن."
                    else "موردی پیدا نشد",
                    R.drawable.note,
                )
            }
        items(result, key = { it.id }) { r -> EntryCard(r) { draft = r } }
        if (kind == Kind.QUESTION && result.any { it.entry.ready })
            item { QuizButton(result.map { it.entry }.filter { it.ready }) }
    }
    if (edit) BookEditor(row) { edit = false }
    if (del)
        Confirm("کتاب و تمام نوت‌ها، سؤال‌ها و فلش‌کارت‌هایش حذف شوند؟", { del = false }) {
            vm.remove(row)
            back()
        }
    draft?.let { EntryEditor(it) { draft = null } }
}

fun Entry.accept(status: Int, level: Int, filter: String) =
    (status == 0 || this.status == status - 1 || (status == 4 && ready)) &&
        (level == 0 || difficulty == level - 1) &&
        filter.key() in tag.key()

@Composable
fun Filters(
    status: Int,
    level: Int,
    tag: String,
    choose: (Int) -> Unit,
    rate: (Int) -> Unit,
    change: (String) -> Unit,
) {
    Picker(
        "وضعیت",
        listOf("همهٔ سؤال‌ها") + states + "همهٔ پاسخ‌دارها",
        status,
        listOf(
            R.drawable.books,
            R.drawable.ask,
            R.drawable.sprout,
            R.drawable.done,
            R.drawable.note,
        ),
        choose,
    )
    Picker(
        "سختی",
        listOf("همهٔ سطح‌ها") + levels,
        level,
        listOf(R.drawable.growth, R.drawable.sprout, R.drawable.bolt, R.drawable.flame),
        rate,
    )
    Field("فیلتر برچسب", tag, change = change)
}

@Composable
fun EntryCard(r: Record, edit: () -> Unit) {
    val e = r.entry
    val ctx = LocalContext.current
    val vm = model.current
    var del by remember { mutableStateOf(false) }
    var large by remember { mutableStateOf(false) }
    Panel(
        bg = if (e.kind == Kind.QUESTION) listOf(Peach, Sun, Mint)[e.status] else paper[e.color]
    ) {
        if (e.kind == Kind.QUESTION)
            Title(
                states[e.status] + "  •  " + levels[e.difficulty],
                listOf(R.drawable.ask, R.drawable.sprout, R.drawable.done)[e.status],
                16,
            )
        if (e.pinned) Hint("★  سنجاق‌شده", Teal)
        Title(e.front, size = 17)
        e.pdf?.let { OpenSheet(it) }
        if (e.location.isNotBlank()) Hint(e.location)
        if (e.image.isNotBlank())
            Photo(e.image, Modifier.fillMaxWidth().height(170.dp).clickable { large = true }, true)
        if (e.ready) Text(e.back)
        Edition.task(e)?.let { Hint(it.explanation) }
        if (e.kind == Kind.QUESTION && e.pdf == null) TeacherButton(e)
        Rail {
            Action(if (e.ready) "ویرایش" else "ثبت پاسخ", !e.ready, R.drawable.pencil) { edit() }
            Action(if (e.pinned) "برداشتن" else "سنجاق", id = R.drawable.star) {
                vm.save(r.copy(entry = e.copy(pinned = !e.pinned)), true)
            }
            Action("حذف", danger = true) { del = true }
        }
        if (e.kind == Kind.NOTE)
            Rail {
                if (e.audio.isNotBlank()) Player(e.audio)
                Speaker(e.front + "\n" + e.back)
                Action("اشتراک") {
                    val files =
                        listOf(e.image, e.audio)
                            .filter { it.isNotBlank() }
                            .map {
                                FileProvider.getUriForFile(
                                    ctx,
                                    ctx.packageName + ".files",
                                    File(it),
                                )
                            }
                    val intent =
                        Intent(
                                if (files.size > 1) Intent.ACTION_SEND_MULTIPLE
                                else Intent.ACTION_SEND
                            )
                            .apply {
                                type =
                                    when {
                                        files.isEmpty() -> "text/plain"
                                        files.size > 1 -> "*/*"
                                        e.image.isNotBlank() -> "image/*"
                                        else -> "audio/mp4"
                                    }
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    e.front + "\n" + e.back + "\n" + e.location,
                                )
                                if (files.size == 1) putExtra(Intent.EXTRA_STREAM, files.first())
                                if (files.size > 1)
                                    putParcelableArrayListExtra(
                                        Intent.EXTRA_STREAM,
                                        ArrayList(files),
                                    )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                    ctx.startActivity(Intent.createChooser(intent, "فرستادن نوت"))
                }
            }
    }
    if (large)
        Dialog(onDismissRequest = { large = false }) {
            Photo(e.image, Modifier.fillMaxWidth().clickable { large = false }, true)
        }
    if (del) Confirm("این ${e.kind.title} حذف شود؟", { del = false }) { vm.remove(r) }
}

@Composable
fun EntryEditor(r: Record, close: () -> Unit) {
    val vm = model.current
    val books = library.current.books
    var id by rememberSaveable { mutableLongStateOf(r.bookId) }
    var e by rememberSaveable { mutableStateOf(r.entry) }
    val n = e.kind == Kind.NOTE
    val q = e.kind == Kind.QUESTION
    val ch = books.find { it.id == id }?.book?.chapters.orEmpty()
    var recording by remember { mutableStateOf(false) }
    var loadingPhoto by remember { mutableStateOf(false) }
    Sheet((if (r.id == 0L) "افزودن " else "ویرایش ") + e.kind.title, close) {
        if (r.id == 0L && e.kind == Kind.CARD)
            Picker("کتاب", books.map { it.book.name }, books.indexOfFirst { it.id == id }) {
                id = books[it].id
            }
        Field(if (n) "عنوان" else if (q) "متن سؤال" else "روی کارت", e.front, !n) {
            e = e.copy(front = it)
        }
        if (!n) Dictate { e = e.copy(front = (e.front + " " + it).trim()) }
        Field(if (n) "متن نوت" else if (q) "پاسخ (اختیاری)" else "پشت کارت", e.back, true) {
            e = e.copy(back = it, status = if (it.isBlank()) 0 else maxOf(1, e.status))
        }
        if (n || q)
            Dictate {
                e =
                    e.copy(
                        back = (e.back + " " + it).trim(),
                        status = if (q) maxOf(1, e.status) else e.status,
                    )
            }
        if (q) {
            Picker(
                "سطح سختی",
                levels,
                e.difficulty,
                listOf(R.drawable.sprout, R.drawable.bolt, R.drawable.flame),
            ) {
                e = e.copy(difficulty = it)
            }
            if (!e.ready) Hint("بی‌پاسخ • بعداً می‌توانی جواب را ثبت کنی.", Danger)
            else
                Picker(
                    "وضعیت",
                    states.drop(1),
                    e.status - 1,
                    listOf(R.drawable.sprout, R.drawable.done),
                ) {
                    e = e.copy(status = it + 1)
                }
        }
        if (n)
            Rail {
                paper.forEachIndexed { i, c -> Swatch(c, i == e.color) { e = e.copy(color = i) } }
            }
        Field("صفحه", e.page, number = true) { e = e.copy(page = it) }
        Field("فصل", e.chapter) { e = e.copy(chapter = it) }
        if (ch.isNotEmpty())
            Rail {
                ch.forEach { c ->
                    Action(c.name, e.chapter == c.name) { e = e.copy(chapter = c.name) }
                }
            }
        Field("برچسب", e.tag) { e = e.copy(tag = it) }
        PhotoPicker(e.image, onBusy = { loadingPhoto = it }) { e = e.copy(image = it) }
        if (n) Recorder(e.audio, { recording = it }) { e = e.copy(audio = it) }
        if (loadingPhoto) LinearProgressIndicator(Modifier.fillMaxWidth())
        else
            Action("ذخیره", true, R.drawable.done, Modifier.fillMaxWidth()) {
                when {
                    recording -> vm.say("اول ضبط را تمام کن")
                    e.front.isBlank() ||
                        (!q && !e.ready && (!n || e.audio.isBlank() && e.image.isBlank())) ->
                        vm.say("متن لازم را بنویس")
                    else -> {
                        if (e.front != r.entry.front || e.back != r.entry.back)
                            e = e.copy(due = 0, interval = 0)
                        vm.save(
                            r.copy(
                                bookId = id,
                                entry = e.copy(front = e.front.trim(), back = e.back.trim()),
                            )
                        )
                        close()
                    }
                }
            }
    }
}
