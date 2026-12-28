package ir.darsyar.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.darsyar.R
import ir.darsyar.data.*
import ir.darsyar.domain.*
import java.io.File
import kotlinx.coroutines.*

@Composable
fun CourseFiles(row: ShelfBook, course: StudyFile) {
    val vm = model.current
    var opened by rememberSaveable { mutableStateOf("") }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = course.local(ctx)
    var ready by remember(course.id) { mutableStateOf(file.length() == course.size) }
    var saving by remember { mutableStateOf<Job?>(null) }
    var percent by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var remove by remember { mutableStateOf(false) }
    Hint("سال تحصیلی ۱۴۰۵–۱۴۰۶ • کد " + course.id.fa() + " • " + course.pages.fa() + " صفحه")
    if (ready) {
        Action("مطالعهٔ کتاب", true, R.drawable.books, Modifier.fillMaxWidth()) {
            opened = course.id
        }
        TextButton(onClick = { remove = true }) { Text("حذف فایل دانلودشده") }
    } else if (saving == null) {
        val mb = java.lang.String.format(java.util.Locale.US, "%.1f", course.size / 1000000.0).fa()
        Action(
            "دانلود کتاب • " + mb + " مگابایت",
            true,
            R.drawable.books,
            Modifier.fillMaxWidth(),
        ) {
            message = ""
            percent = 0
            saving =
                scope.launch {
                    try {
                        course.fetch(ctx) { percent = it }
                        ready = true
                        opened = course.id
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message =
                            "دانلود کامل نشد. اینترنت، دسترسی به پایگاه کتاب‌های درسی و فضای گوشی را بررسی کن."
                    } finally {
                        saving = null
                    }
                }
        }
        Hint("از پایگاه کتاب‌های درسی دریافت می‌شود. بعد از دانلود می‌توانی آفلاین بخوانی.")
    } else {
        LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = { saving?.cancel() }) { Text("لغو دانلود • " + percent.fa() + "٪") }
    }
    if (message.isNotEmpty()) Hint(message, Danger)
    if (remove)
        Confirm(
            "فقط فایل کتاب از گوشی پاک شود؟ یادداشت‌ها و پیشرفتت می‌ماند.",
            { remove = false },
        ) {
            if (file.delete() || !file.exists()) ready = false else message = "فایل حذف نشد."
            remove = false
        }
    if (course.id == Edition.ENGLISH) {
        Rail {
            Action("اصل امتحان") { opened = "paper" }
            Action("پاسخ‌نامهٔ تشریحی", id = R.drawable.done) { opened = "solved" }
        }
    }
    if (opened.isNotEmpty()) {
        val isBook = opened == course.id
        val start = if (isBook) row.book.page.coerceIn(1, course.pages) else 1
        CourseReader(
            opened,
            start,
            if (isBook) course.pages else if (opened == "paper") 2 else 9,
            { opened = "" },
            if (isBook)
                ({ page: Int ->
                    vm.save(row.copy(book = row.book.copy(page = page, total = course.pages)))
                    opened = ""
                })
            else null,
        )
    }
}

@Composable
fun CourseReader(name: String, start: Int, count: Int, close: () -> Unit, mark: ((Int) -> Unit)?) {
    val ctx = LocalContext.current
    var page by rememberSaveable(name) { mutableIntStateOf(start) }
    var zoom by rememberSaveable { mutableStateOf(false) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(name, page) {
        bitmap = null
        error = false
        try {
            bitmap =
                withContext(Dispatchers.IO) {
                    val book = Edition.books.firstOrNull { it.id == name }
                    val file = book?.local(ctx) ?: File(ctx.cacheDir, "edition7-" + name + ".pdf")
                    if (!file.exists()) {
                        val tmp = File.createTempFile("read", ".pdf", ctx.cacheDir)
                        try {
                            ctx.assets.open("privateStudy/" + name + ".pdf").use { stream ->
                                tmp.outputStream().use { stream.copyTo(it) }
                            }
                            check(tmp.renameTo(file) || file.exists())
                        } finally {
                            tmp.delete()
                        }
                    }
                    PdfRenderer(
                            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                        )
                        .use { doc ->
                            doc.openPage(page - 1).use { p ->
                                val w = 1450
                                Bitmap.createBitmap(
                                        w,
                                        w * p.height / p.width,
                                        Bitmap.Config.ARGB_8888,
                                    )
                                    .apply {
                                        eraseColor(android.graphics.Color.WHITE)
                                        p.render(
                                            this,
                                            null,
                                            null,
                                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                                        )
                                    }
                            }
                        }
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = true
        }
    }
    Dialog(close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Sky).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = close) { Text("بستن") }
                TextButton(onClick = { zoom = !zoom }) {
                    Text(if (zoom) "اندازهٔ صفحه" else "بزرگ‌نمایی")
                }
                if (mark != null) TextButton(onClick = { mark(page) }) { Text("تا اینجا خواندم") }
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val b = bitmap
                if (error) Text("صفحه باز نشد. فضای خالی دستگاه را بررسی کن.")
                else if (b == null) CircularProgressIndicator()
                else if (zoom)
                    Box(
                        Modifier.horizontalScroll(rememberScrollState())
                            .verticalScroll(rememberScrollState())
                    ) {
                        Image(
                            b.asImageBitmap(),
                            "صفحهٔ " + page.fa(),
                            Modifier.width(790.dp).aspectRatio(b.width.toFloat() / b.height),
                            contentScale = ContentScale.FillWidth,
                        )
                    }
                else
                    Image(
                        b.asImageBitmap(),
                        "صفحهٔ " + page.fa(),
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
            }
            Slider(
                value = drag ?: page.toFloat(),
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    page = kotlin.math.round(drag ?: page.toFloat()).toInt()
                    drag = null
                },
                valueRange = 1f..count.toFloat(),
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(enabled = page > 1, onClick = { page-- }) { Text("قبلی") }
                Text((drag?.toInt() ?: page).fa() + " از " + count.fa())
                TextButton(enabled = page < count, onClick = { page++ }) { Text("بعدی") }
            }
        }
    }
}
