package ir.darsyar.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import ir.darsyar.*
import ir.darsyar.R
import ir.darsyar.data.*
import ir.darsyar.domain.*
import java.time.LocalDate
import kotlinx.coroutines.*

val margins = PaddingValues(start = 15.dp, end = 15.dp, top = 14.dp, bottom = 124.dp)

@Composable fun Home() = Shelf(true)

@Composable
fun Shelf(home: Boolean = false) {
    val s = library.current
    val vm = model.current
    val navigate = go.current
    var add by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableIntStateOf(0) }
    val filtered = s.books.filter { search.key() in it.book.name.key() }
    val result =
        when (order) {
            1 ->
                filtered.sortedWith(
                    compareBy(java.text.Collator.getInstance(java.util.Locale("fa"))) {
                        it.book.name
                    }
                )
            2 -> filtered.sortedByDescending { it.book.progress }
            else -> filtered
        }.sortedByDescending { it.book.pinned }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = (maxWidth.value / 158).toInt().coerceIn(2, 5)
        LazyColumn(
            Modifier.testTag("shelf"),
            contentPadding = margins,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Title(if (home) "درس‌یار" else "کتاب‌های من", R.drawable.logo, 25)
                    Spacer(Modifier.weight(1f))
                    val xp = s.events.sumOf { it.points }
                    Row(
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .background(Sun)
                            .clickable { navigate("stats") }
                            .padding(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Art(R.drawable.star, 26)
                        Text("سطح ${(xp/100+1).fa()}", fontWeight = FontWeight.Bold, color = Ink)
                    }
                }
            }
            if (home) {
                item { Hero() }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        val pages = s.books.sumOf { it.book.total.toLong() }
                        val percent =
                            s.books.sumOf { it.book.page.toLong() } * 100 / pages.coerceAtLeast(1)
                        val stats =
                            listOf(
                                s.books.size.fa(),
                                s.items.count { it.entry.kind == Kind.NOTE }.fa(),
                                s.items
                                    .count { it.entry.kind == Kind.QUESTION && !it.entry.ready }
                                    .fa(),
                                s.items
                                    .count { it.entry.kind == Kind.QUESTION && it.entry.ready }
                                    .fa(),
                                percent.fa() + "٪",
                            )
                        listOf("کتاب", "نوت", "بی‌پاسخ", "با پاسخ", "پیشرفت").forEachIndexed {
                            i,
                            name ->
                            Column(
                                Modifier.weight(1f)
                                    .shadow(3.dp, RoundedCornerShape(18.dp))
                                    .background(Color.White)
                                    .clickable {
                                        navigate(
                                            listOf(
                                                "books",
                                                "stats",
                                                "pending",
                                                "answered",
                                                "stats",
                                            )[i]
                                        )
                                    }
                                    .padding(vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Tile(
                                    listOf(
                                        R.drawable.books,
                                        R.drawable.note,
                                        R.drawable.ask,
                                        R.drawable.done,
                                        R.drawable.chart,
                                    )[i],
                                    paper[listOf(0, 1, 3, 2, 5)[i]],
                                    34,
                                )
                                Title(stats[i], size = 16)
                                Text(
                                    name,
                                    fontSize = 11.sp,
                                    color = Muted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
                if (s.books.isNotEmpty()) item { FocusPanel() }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title("قفسه‌ی کتاب‌ها", R.drawable.shelf)
                    if (s.books.isNotEmpty()) {
                        Action(
                            "افزودن کتاب جدید",
                            true,
                            R.drawable.books,
                            Modifier.fillMaxWidth(),
                        ) {
                            add = true
                        }
                        Field("جست‌وجوی کتاب", search) { search = it }
                        Picker(
                            "مرتب‌سازی",
                            listOf("جدیدترین", "نام کتاب", "پیشرفت"),
                            order,
                            listOf(R.drawable.recent, R.drawable.alphabet, R.drawable.growth),
                        ) {
                            order = it
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Art(R.drawable.plant, 66)
                            Column(
                                Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Hint("اولین کتابت را اینجا بگذار")
                                Action("افزودن کتاب", true) { add = true }
                            }
                            Art(R.drawable.stack, 66)
                        }
                        Wood()
                    }
                }
            }
            if (home && s.books.isEmpty()) item { FocusPanel() }
            if (result.isEmpty() && s.books.isNotEmpty())
                item { Empty("کتابی با این نام پیدا نشد", R.drawable.books) }
            items(result.chunked(cols)) { row ->
                Column {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        row.forEach { item ->
                            key(item.id) {
                                val b = item.book
                                val scope = rememberCoroutineScope()
                                val lift = remember { Animatable(0f) }
                                Column(
                                    Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "${b.progress.fa()}٪",
                                            fontWeight = FontWeight.Bold,
                                            color = Teal,
                                        )
                                        TextButton(
                                            onClick = {
                                                vm.save(
                                                    item.copy(book = b.copy(pinned = !b.pinned))
                                                )
                                            }
                                        ) {
                                            if (b.pinned) Art(R.drawable.star, 21)
                                            Text(
                                                if (b.pinned) "بردار" else "سنجاق",
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                    if (b.exam != null) Hint(b.countdown(LocalDate.now()), Danger)
                                    if (b.image.isNotBlank())
                                        Text(
                                            b.name,
                                            Modifier.clickable { navigate("book/${item.id}") },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    Cover(
                                        b,
                                        Modifier.widthIn(max = 158.dp)
                                            .fillMaxWidth(.94f)
                                            .graphicsLayer {
                                                translationY = -lift.value * 36
                                                rotationY = lift.value * -36
                                                cameraDistance = 12 * density
                                            }
                                            .clickable {
                                                if (!lift.isRunning)
                                                    scope.launch {
                                                        lift.animateTo(1f, tween(220))
                                                        navigate("book/${item.id}")
                                                        lift.snapTo(0f)
                                                    }
                                            },
                                    )
                                }
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Wood()
                }
            }
        }
    }
    if (add) BookEditor(ShelfBook(book = Book())) { add = false }
}

@Composable
fun Wood() {
    Box(
        Modifier.fillMaxWidth()
            .height(18.dp)
            .shadow(5.dp, RoundedCornerShape(6.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xffffe7b5),
                        Color(0xfffbc37a),
                        Color(0xffffd18c),
                        Color(0xffe49148),
                    )
                )
            )
    ) {
        Box(Modifier.fillMaxWidth().padding(3.dp).height(2.dp).background(Color(0xffffedbe)))
    }
}

@Composable
fun Cover(b: Book, mod: Modifier) {
    val i = b.topic
    val color =
        when {
            b.color >= 0 -> covers[b.color]
            i < 13 -> covers[i]
            else ->
                Color.hsv(listOf(12f, 34f, 155f, 190f, 211f)[b.seed % 5] + b.seed % 11, .53f, .84f)
        }
    val shape = RoundedCornerShape(6.dp, 14.dp, 14.dp, 6.dp)
    Box(
        mod.aspectRatio(.73f)
            .padding(4.dp)
            .shadow(5.dp, shape)
            .background(Color(0xffffedcf), shape)
            .padding(end = 5.dp, bottom = 4.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(color, lerp(color, Color.White, .26f), color)))
    ) {
        if (b.image.isNotBlank()) Photo(b.image, Modifier.fillMaxSize())
        else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceAround) {
                repeat(5) {
                    Text(
                        subjects[i].pattern + "   " + subjects[i].pattern,
                        Modifier.rotate(-12f),
                        color = Color.White.copy(.23f),
                        maxLines = 1,
                        fontSize = 18.sp,
                    )
                }
            }
            Column(
                Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val art =
                    if (i == 13)
                        listOf(
                            R.drawable.star,
                            R.drawable.books,
                            R.drawable.magic,
                            R.drawable.rocket,
                            R.drawable.pencil,
                        )[b.seed % 5]
                    else artIds[i]
                Image(
                    painterResource(art),
                    null,
                    Modifier.fillMaxWidth(.59f)
                        .aspectRatio(1f)
                        .rotate(-6f)
                        .shadow(3.dp, RoundedCornerShape(20.dp))
                        .background(Color.White.copy(.94f))
                        .padding(6.dp),
                )
                Text(
                    b.name.ifBlank { "نام کتاب" },
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = Color(0xff103354),
                    lineHeight = 21.sp,
                    fontSize = 15.sp,
                )
            }
        }
        Box(
            Modifier.fillMaxHeight()
                .width(10.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(.13f), Color.White.copy(.35f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
fun BookEditor(row: ShelfBook, close: () -> Unit) {
    val vm = model.current
    var b by rememberSaveable { mutableStateOf(row.book) }
    var loadingCover by remember { mutableStateOf(false) }
    var chapter by rememberSaveable { mutableStateOf("") }
    val ctx = LocalContext.current
    Sheet(if (row.id == 0L) "افزودن کتاب جدید" else "ویرایش کتاب", close) {
        Field("نام کتاب", b.name) { b = b.copy(name = it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Cover(b, Modifier.width(128.dp))
        }
        Picker(
            "موضوع کتاب",
            listOf("خودکار • " + subjects[identify(b.name)].title) + subjects.map { it.title },
            b.subject + 1,
            listOf(R.drawable.magic) + artIds,
        ) {
            b = b.copy(subject = it - 1)
        }
        Rail {
            Action("رنگ خودکار") { b = b.copy(color = -1, image = "") }
            covers.forEachIndexed { i, c ->
                Swatch(c, b.color == i) { b = b.copy(color = i, image = "") }
            }
        }
        PhotoPicker(b.image, camera = false, onBusy = { loadingCover = it }) {
            b = b.copy(image = it)
        }
        if (b.image.isNotBlank() && !loadingCover) {
            Hint("عکس روی جلد قرار گرفت. برای نگه‌داشتنش «ذخیرهٔ کتاب» را بزن.", Teal)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                Field("کل صفحات", if (b.total == 0) "" else b.total.fa(), number = true) {
                    b = b.copy(total = it.toIntOrNull() ?: 0)
                }
            }
            Box(Modifier.weight(1f)) {
                Field("صفحهٔ فعلی", if (b.page == 0) "" else b.page.fa(), number = true) {
                    b = b.copy(page = it.toIntOrNull() ?: 0)
                }
            }
        }
        Rail {
            Action(
                b.exam?.let { LocalDate.ofEpochDay(it).fa() } ?: "تاریخ امتحان",
                id = R.drawable.recent,
            ) {
                val date = b.exam?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
                android.app
                    .DatePickerDialog(
                        ctx,
                        { _, y, m, d -> b = b.copy(exam = LocalDate.of(y, m + 1, d).toEpochDay()) },
                        date.year,
                        date.monthValue - 1,
                        date.dayOfMonth,
                    )
                    .apply {
                        setTitle("روز امتحان • میلادی")
                        window?.decorView?.layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
                        setButton(-1, "انتخاب", this)
                        setButton(-2, "لغو", this)
                        show()
                    }
            }
            if (b.exam != null) Action("پاک کردن") { b = b.copy(exam = null) }
        }
        Title("فصل‌ها", R.drawable.note, 17)
        b.chapters.forEachIndexed { i, c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    c.read,
                    { done ->
                        b =
                            b.copy(
                                chapters =
                                    b.chapters.mapIndexed { j, x ->
                                        if (i == j) x.copy(read = done) else x
                                    }
                            )
                    },
                )
                Text(c.name, Modifier.weight(1f))
                TextButton(
                    onClick = { b = b.copy(chapters = b.chapters.filterIndexed { j, _ -> i != j }) }
                ) {
                    Text("حذف", color = Danger)
                }
            }
        }
        Field("نام فصل جدید", chapter) { chapter = it }
        fun append() {
            if (chapter.isNotBlank()) {
                b = b.copy(chapters = b.chapters + Chapter(chapter.trim()))
                chapter = ""
            }
        }
        if (chapter.isNotBlank()) Action("افزودن فصل") { append() }
        if (loadingCover) LinearProgressIndicator(Modifier.fillMaxWidth())
        else
            Action("ذخیرهٔ کتاب", true, R.drawable.done, Modifier.fillMaxWidth()) {
                when {
                    b.name.isBlank() -> vm.say("نام کتاب را بنویس")
                    b.page > b.total -> vm.say("تعداد کل صفحات را بررسی کن")
                    else -> {
                        append()
                        vm.save(row.copy(book = b.copy(name = b.name.trim())))
                        close()
                    }
                }
            }
    }
}

@Composable
fun Swatch(c: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(c)
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) Ink else Color.White,
                RoundedCornerShape(13.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Text("✓", color = Ink)
    }
}
