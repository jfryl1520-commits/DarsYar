package ir.darsyar.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

@Composable
fun Hero() {
    val s = library.current
    val opts = s.options
    val today = s.events.filter { it.day == LocalDate.now().toEpochDay() }.sumOf { it.minutes }
    val navigate = go.current
    val now = java.time.Instant.ofEpochMilli(clock.current).atZone(java.time.ZoneId.systemDefault())
    val day = now.toLocalDate().toEpochDay()
    val next =
        s.books
            .filter { it.book.progress < 100 }
            .minWithOrNull(
                compareBy<ShelfBook> { it.book.upcomingExam(day, now.hour * 60 + now.minute) }
                    .thenByDescending { it.book.pinned }
                    .thenByDescending { it.book.progress }
            )
    val due = s.items.count { it.entry.ready && it.entry.due <= clock.current }
    var message by rememberSaveable { mutableIntStateOf(0) }
    val words =
        listOf(
            if (today >= opts.goal) "آفرین! به هدف امروز رسیدی."
            else if (next != null) "«${next.book.name}» • ${next.book.nextStep()}"
            else if (due > 0) "${due.fa()} کارت برای امروز داری. با یکی شروع کنیم؟"
            else "هر صفحه، یه قدم به رؤیات نزدیک‌تر!",
            "روی کارت مرور بزن تا جواب را ببینی.",
            "یه نفس عمیق، بعد فقط یک صفحه!",
            "برای مرور، نوت یا سؤال پاسخ‌دار بساز.",
        )
    val jump = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xffcbf4ff), Color(0xff90ddff))))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Title("سلام، ${opts.profile?.firstName ?: "دوست من"}!", R.drawable.hand, 22)
        Text(words[message], textAlign = TextAlign.Center, color = Muted)
        Image(
            painterResource(R.drawable.owl),
            "جغد راهنما",
            Modifier.fillMaxWidth()
                .height(135.dp)
                .graphicsLayer {
                    translationY = -jump.value
                    rotationZ = jump.value / 5
                }
                .clickable {
                    message = (message + 1) % words.size
                    scope.launch {
                        jump.animateTo(24f, tween(140))
                        jump.animateTo(0f, spring())
                    }
                },
        )
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(17.dp))
                .background(Color.White.copy(.91f))
                .clickable { navigate("settings") }
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Art(R.drawable.target)
            Column(Modifier.weight(1f)) {
                Text(
                    "هدف امروز • ${today.fa()} از ${opts.goal.fa()} دقیقه",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Bar(today.toFloat() / opts.goal)
            }
            Art(R.drawable.pencil, 24)
        }
        if (next != null || due > 0) {
            Spacer(Modifier.height(8.dp))
            Action(
                if (next != null) "ادامهٔ مطالعه" else "مرور ${due.fa()} کارت امروز",
                true,
                if (next != null) R.drawable.nav_books else R.drawable.nav_review,
                Modifier.fillMaxWidth(),
            ) {
                navigate(if (next != null) "book/${next.id}" else "review")
            }
        }
    }
}

@Composable
fun FocusPanel() {
    val vm = model.current
    val o = library.current.options
    val left =
        when {
            o.until > 0 -> o.until - clock.current
            o.remaining > 0 -> o.remaining
            else -> o.minutes * 60000L
        }
    val seconds = (left.coerceAtLeast(0) + 999) / 1000
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Title("زمان تمرکز", R.drawable.recent, 17)
            Spacer(Modifier.weight(1f))
            Text(
                ("%02d:%02d".format(java.util.Locale.US, seconds / 60, seconds % 60)).fa(),
                color = Teal,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
            )
        }
        Bar(1 - left.toFloat() / (o.minutes * 60000))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Action(
                if (o.until > 0) "توقف" else if (o.remaining > 0) "ادامه" else "شروع",
                true,
                mod = Modifier.weight(1f),
            ) {
                vm.timer(if (o.until > 0) 2 else 1)
            }
            Action("بازنشانی", mod = Modifier.weight(1f)) { vm.timer(0) }
        }
        Hint("پس از پایان هر بازه، دقیقه‌ها به هدف روزانه اضافه می‌شوند.")
    }
}

@Composable
fun Stats() {
    val s = library.current
    val xp = s.events.sumOf { it.points }
    val days = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
    val minutes =
        days.map { d -> s.events.filter { it.day == d.toEpochDay() }.sumOf { it.minutes } }
    val sum = s.books.sumOf { it.book.total.toLong() }
    val total = s.books.sumOf { it.book.page.toLong() }
    val done = s.items.count { it.entry.kind == Kind.QUESTION && it.entry.ready }
    val count = s.items.sumOf { it.entry.reviewed }
    LazyColumn(contentPadding = margins, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Title("مسیر پیشرفت", R.drawable.chart) }
        item {
            Panel(bg = Sun) {
                Title("سطح ${(xp/100+1).fa()}   •   ${xp.fa()} امتیاز", R.drawable.star, 18)
                Bar(xp % 100 / 100f)
                Hint("${(100-xp%100).fa()} امتیاز تا سطح بعدی")
            }
        }
        item {
            Panel {
                Title("هفت روز اخیر", R.drawable.growth, 18)
                Hint("${minutes.sum().fa()} دقیقه تمرکز")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    days.forEachIndexed { i, d ->
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Hint(minutes[i].fa())
                            Box(
                                Modifier.width(20.dp)
                                    .height(
                                        (6 +
                                                95 * minutes[i] /
                                                    (minutes.maxOrNull() ?: 1).coerceAtLeast(1))
                                            .dp
                                    )
                                    .background(
                                        if (i == 6) Teal else Color(0xff7dd8ed),
                                        RoundedCornerShape(7.dp),
                                    )
                            )
                            Hint(listOf("د", "س", "چ", "پ", "ج", "ش", "ی")[d.dayOfWeek.value - 1])
                        }
                    }
                }
                Title("پیشرفت مطالعه", size = 17)
                Bar(total.toFloat() / sum.coerceAtLeast(1))
                Hint("${total.fa()} صفحه از ${sum.fa()} • ${count.fa()} مرور")
                Hint(
                    "${s.items.count{it.entry.kind==Kind.NOTE}.fa()} نوت • ${done.fa()} پاسخ • ${s.items.count{it.entry.kind==Kind.QUESTION&&!it.entry.ready}.fa()} بی‌پاسخ"
                )
            }
        }
        item { Title("نشان‌های من", R.drawable.star) }
        val badges =
            listOf(
                Triple("کتاب‌دوست • اولین کتاب", R.drawable.books, s.books.isNotEmpty()),
                Triple(
                    "نویسنده • پنج نوت",
                    R.drawable.note,
                    s.items.count { it.entry.kind == Kind.NOTE } >= 5,
                ),
                Triple("پاسخ‌یاب • اولین پاسخ", R.drawable.done, done > 0),
                Triple("پیگیر • ده مرور", R.drawable.growth, count >= 10),
                Triple(
                    "با تمرکز • یک پومودورو",
                    R.drawable.target,
                    s.events.any { it.minutes > 0 },
                ),
                Triple("تا آخرش • پایان یک کتاب", R.drawable.star, s.books.any { it.book.finished }),
            )
        items(badges) { (name, icon, won) ->
            Panel(bg = if (won) Mint else Color.White) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Art(icon, 40, Modifier.alpha(if (won) 1f else .4f))
                    Text(name, Modifier.weight(1f))
                    if (won) Art(R.drawable.done, 23)
                }
            }
        }
    }
}

@Composable
fun Setting(label: String, checked: Boolean, toggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, toggle)
    }
}

@Composable
fun Settings() {
    val vm = model.current
    val o = library.current.options
    var goal by rememberSaveable(o.goal) { mutableStateOf(o.goal.fa()) }
    var duration by rememberSaveable(o.minutes) { mutableStateOf(o.minutes.fa()) }
    val ctx = LocalContext.current
    val restore =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            it?.let(vm::importSite)
        }
    val busy by vm.transferring.collectAsState()
    val backup =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/zip")
        ) { uri ->
            uri?.let { vm.archive(it, true) }
        }
    val load =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { vm.archive(it, false) }
        }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) vm.configure(o.copy(reminder = true)) else vm.say("اجازهٔ نمایش اعلان داده نشد")
        }
    LazyColumn(contentPadding = margins, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Title("تنظیمات", R.drawable.gear) }
        item { o.profile?.let { ProfileCard(it) } }
        item { TeacherSettings() }
        item {
            Panel {
                Setting("صدای موفقیت", o.sound) { vm.configure(o.copy(sound = it)) }
                Setting("لرزش ملایم", o.vibration) { vm.configure(o.copy(vibration = it)) }
                Setting("یادآوری روزانهٔ مرور و امتحان", o.reminder) {
                    if (
                        it &&
                            Build.VERSION.SDK_INT >= 33 &&
                            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                    )
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else vm.configure(o.copy(reminder = it))
                }
            }
        }
        item {
            Panel {
                Title("برنامهٔ مطالعه", R.drawable.target, 18)
                Field("هدف روزانه به دقیقه", goal, number = true) { goal = it }
                Field("مدت تمرکز به دقیقه", duration, number = true) { duration = it }
                Action("ذخیرهٔ برنامه", true, mod = Modifier.fillMaxWidth()) {
                    val g = goal.digits().toIntOrNull() ?: 0
                    val m = duration.digits().toIntOrNull() ?: 0
                    when {
                        g !in 1..1440 || m !in 1..180 ->
                            vm.say("هدف ۱ تا ۱۴۴۰ و تمرکز ۱ تا ۱۸۰ دقیقه است")
                        m != o.minutes && (o.until > 0 || o.remaining > 0) ->
                            vm.say("اول تایمر را بازنشانی کن")
                        else -> {
                            vm.configure(o.copy(goal = g, minutes = m))
                            vm.say("برنامه ذخیره شد")
                        }
                    }
                }
            }
        }
        item {
            Panel {
                Title("پشتیبان کتابخانه", R.drawable.shelf, 18)
                Hint(
                    "کتاب‌ها، فصل‌ها، نوت‌ها، عکس‌ها، صداها و مرورها در یک فایل ذخیره می‌شوند. هنگام ورود، فقط کتاب‌های جدید اضافه می‌شوند. تنظیمات و امتیازها جدا می‌مانند."
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                else {
                    if (library.current.books.isNotEmpty())
                        Action("ذخیرهٔ کتابخانه", true, mod = Modifier.fillMaxWidth()) {
                            backup.launch("DarsYar-" + LocalDate.now() + ".zip")
                        }
                    Action("ورود کتابخانه از فایل", mod = Modifier.fillMaxWidth()) {
                        load.launch(
                            arrayOf(
                                "application/zip",
                                "application/x-zip-compressed",
                                "application/octet-stream",
                            )
                        )
                    }
                }
            }
        }
        item {
            Panel {
                Title("انتقال از سایت", R.drawable.books, 18)
                Hint(
                    "از تنظیمات سایت فایل JSON بگیر و اینجا انتخاب کن. کتاب‌ها، نوت‌ها و سؤال‌های جدید اضافه می‌شوند. کتاب‌های قبلاً واردشده تغییر نمی‌کنند."
                )
                Action("انتخاب فایل JSON", id = R.drawable.shelf) {
                    restore.launch(
                        arrayOf("application/json", "text/plain", "application/octet-stream")
                    )
                }
            }
        }
        item {
            Panel {
                Title("درس‌یار", R.drawable.logo)
                Hint(
                    "کتاب‌ها و فایل‌ها روی همین دستگاه ذخیره می‌شوند. پاک کردن داده‌های برنامه آن‌ها را حذف می‌کند."
                )
                Hint(
                    "گفتار فارسی به سرویس گفتار گوشی نیاز دارد. برای استفاده بدون اینترنت، زبان فارسی را در آن نصب کن."
                )
            }
        }
    }
}
