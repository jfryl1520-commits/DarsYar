package ir.darsyar.ui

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
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import ir.darsyar.*
import ir.darsyar.R
import ir.darsyar.data.*
import ir.darsyar.domain.*
import kotlinx.coroutines.*

@Composable
fun Review(initialFilter: Int = 0) {
    val s = library.current
    val vm = model.current
    val navigate = go.current
    val now = clock.current
    var questions by rememberSaveable { mutableStateOf(initialFilter != 0) }
    var bookId by rememberSaveable { mutableLongStateOf(0) }
    var tag by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableIntStateOf(0) }
    var status by rememberSaveable { mutableIntStateOf(initialFilter) }
    var draft by rememberSaveable { mutableStateOf<Record?>(null) }
    val filtered = s.items.filter { bookId == 0L || it.bookId == bookId }
    val queue = filtered.filter { it.entry.ready }.sortedBy { it.entry.due }
    val due = queue.filter { it.entry.due <= now }
    val first = due.firstOrNull()
    val open =
        filtered.filter { it.entry.kind == Kind.QUESTION && it.entry.accept(status, level, tag) }
    LazyColumn(contentPadding = margins, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Title("مرور هوشمند", R.drawable.recent) }
        if (s.books.isEmpty()) {
            item {
                Empty("برای ساخت فلش‌کارت، اول یک کتاب اضافه کن.", R.drawable.books)
                Action("رفتن به قفسه", true, mod = Modifier.fillMaxWidth()) { navigate("books") }
            }
        } else {
            item {
                Picker(
                    "انتخاب کتاب",
                    listOf("همهٔ کتاب‌ها") + s.books.map { it.book.name },
                    s.books.indexOfFirst { it.id == bookId } + 1,
                ) {
                    bookId = if (it == 0) 0 else s.books[it - 1].id
                }
                Rail {
                    Action("مرور  ${due.size.fa()}", !questions) { questions = false }
                    Action(
                        "سؤال‌ها  ${filtered.count{!it.entry.ready&&it.entry.kind==Kind.QUESTION}.fa()} بی‌پاسخ",
                        questions,
                    ) {
                        questions = true
                    }
                }
            }
            if (questions) {
                item {
                    Panel {
                        Filters(status, level, tag, { status = it }, { level = it }, { tag = it })
                    }
                }
                if (open.isEmpty()) item { Empty("سؤالی با این مشخصات نیست.") }
                items(open, key = { it.id }) { r ->
                    Hint(s.books.find { it.id == r.bookId }?.book?.name.orEmpty())
                    EntryCard(r) { draft = r }
                }
            } else {
                if (first != null)
                    item(key = "card${first.id}") {
                        Flip(first, s.books.find { it.id == first.bookId }?.book?.name.orEmpty())
                    }
                else
                    item {
                        Panel(bg = Mint) {
                            if (queue.isEmpty())
                                Empty(
                                    "نوت‌ها و سؤال‌های پاسخ‌دار اینجا به فلش‌کارت تبدیل می‌شوند.",
                                    R.drawable.magic,
                                )
                            else {
                                Empty("آفرین! مرورهای فعلی تمام شد.", R.drawable.done)
                                val next =
                                    java.time.Instant.ofEpochMilli(queue.first().entry.due)
                                        .atZone(java.time.ZoneId.systemDefault())
                                Hint(
                                    "مرور بعدی • ${next.toLocalDate().fa()} ساعت ${next.toLocalTime().toString().take(5).fa()}"
                                )
                            }
                        }
                    }
                item {
                    Action("فلش‌کارت جدید", true, R.drawable.pencil, Modifier.fillMaxWidth()) {
                        draft =
                            Record(
                                bookId = if (bookId == 0L) s.books.first().id else bookId,
                                entry = Entry(kind = Kind.CARD),
                            )
                    }
                    Hint(
                        "دوباره • ۱۰ دقیقه دیگر     سخت بود • فردا\nبلدم • از دو روز تا سه ماه، با فاصلهٔ بیشتر"
                    )
                }
            }
        }
    }
    draft?.let { EntryEditor(it) { draft = null } }
}

@Composable
private fun Flip(r: Record, bookName: String) {
    val vm = model.current
    val e = r.entry
    var flipped by remember(r.id) { mutableStateOf(false) }
    val angle by animateFloatAsState(if (flipped) 180f else 0f, tween(440), label = "flip")
    val back = angle > 90
    Panel(
        Modifier.graphicsLayer {
                rotationY = if (back) angle - 180f else angle
                cameraDistance = density * 14
            }
            .clickable { flipped = !flipped },
        if (back) Mint else Sun,
    ) {
        Title(if (back) "پاسخ" else bookName, if (back) R.drawable.done else R.drawable.star, 18)
        if (e.location.isNotBlank()) Hint(e.location)
        Text(
            if (back) e.back else e.front,
            Modifier.fillMaxWidth().padding(vertical = 28.dp),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 32.sp,
        )
        if (e.image.isNotBlank() && (back || e.kind == Kind.QUESTION))
            Photo(e.image, Modifier.fillMaxWidth().height(150.dp), true)
        if (back && e.audio.isNotBlank()) Player(e.audio)
        Hint(if (back) "جواب را به خاطر داشتی؟" else "برای دیدن پاسخ روی کارت بزن", Teal)
    }
    if (back)
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("دوباره", "سخت بود", "بلدم").forEachIndexed { i, name ->
                Action(name, i == 2, mod = Modifier.weight(1f), danger = i == 0) { vm.grade(r, i) }
            }
        }
}
