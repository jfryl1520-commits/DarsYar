package ir.darsyar.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import ir.darsyar.R
import ir.darsyar.data.Teacher
import ir.darsyar.domain.Entry
import kotlinx.coroutines.*

@Composable
fun TeacherSettings() {
    val ctx = LocalContext.current
    val current = Teacher.current(ctx)
    var endpoint by remember { mutableStateOf(current.endpoint) }
    var name by remember { mutableStateOf(current.model) }
    var token by remember { mutableStateOf(current.token) }
    var msg by remember { mutableStateOf("") }
    Panel(bg = Sky) {
        Title("معلم هوش مصنوعی", R.drawable.magic, 18)
        Hint(
            "برای اتصال مستقیم، نشانی کامل سرویس سازگار با Chat Completions و نام مدل را بنویس. برای اشتراک با چت‌بات گوشی به تنظیمات نیازی نیست."
        )
        Field("نشانی HTTPS سرویس", endpoint) {
            endpoint = it
            token = ""
            msg = ""
        }
        Hint("https://example.org/v1/chat/completions")
        Field("نام مدل", name) {
            name = it
            msg = ""
        }
        OutlinedTextField(
            token,
            {
                token = it
                msg = ""
            },
            label = { Text("کلید دسترسی، در صورت نیاز") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Hint(
            "فقط از سرور مورداعتماد خودت استفاده کن. کلید فقط تا پایان اجرای برنامه در حافظه می‌ماند. سرویس ممکن است هزینه داشته باشد."
        )
        Rail {
            Action("ذخیرهٔ اتصال", true) {
                val s = Teacher.Service(endpoint.trim(), name.trim(), token.trim())
                if (Teacher.valid(s)) {
                    Teacher.save(ctx, s)
                    msg = "تنظیمات ذخیره شد. از کنار یک سؤال، معلم را امتحان کن."
                } else msg = "نشانی کامل HTTPS بدون پارامتر و نام مدل را وارد کن."
            }
            Action("قطع اتصال") {
                Teacher.save(ctx, Teacher.Service("", ""))
                token = ""
                name = ""
                endpoint = ""
                msg = "تنظیمات اتصال پاک شد."
            }
        }
        if (msg.isNotBlank()) Hint(msg)
    }
}

@Composable
fun TeacherButton(entry: Entry, input: String = "") {
    var visible by remember { mutableStateOf(false) }
    Action("با معلم یاد بگیر", id = R.drawable.magic) { visible = true }
    if (visible)
        Sheet("معلم هوش مصنوعی", { visible = false }) {
            val ctx = LocalContext.current
            var attempt by remember { mutableStateOf(input) }
            var reply by remember { mutableStateOf("") }
            var follow by remember { mutableStateOf("") }
            var issue by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            val service = Teacher.current(ctx)
            Hint(
                "فقط متن زیر همراه با درخواست آموزش فرستاده می‌شود. عکس، صدا و کتاب ارسال نمی‌شوند. پاسخ هوش مصنوعی نمره را تغییر نمی‌دهد."
            )
            Field("جواب یا روش حل تو", attempt, true) { attempt = it }
            if (reply.isNotBlank()) {
                Panel(bg = Mint) {
                    Title("توضیح معلم", size = 17)
                    SelectionContainer { Text(reply) }
                }
                Field("جواب تمرین یا سؤال بعدی", follow, true) { follow = it }
            }
            val text =
                Teacher.prompt(entry, attempt) +
                    if (reply.isEmpty()) ""
                    else "\nتوضیح قبلی معلم\n" + reply + "\nادامهٔ گفت‌وگو\n" + follow
            var preview by remember { mutableStateOf(false) }
            Action(if (preview) "بستن پیش‌نمایش" else "مشاهدهٔ متن ارسالی") { preview = !preview }
            if (preview) SelectionContainer { Text(Teacher.instruction + "\n\n" + text) }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            else {
                if (Teacher.valid(service)) {
                    Hint("مقصد " + service.endpoint)
                    Action("ارسال و دریافت آموزش", true) {
                        busy = true
                        issue = ""
                        scope.launch {
                            try {
                                reply = Teacher.explain(service, text)
                                follow = ""
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: IllegalStateException) {
                                issue =
                                    e.message?.takeIf {
                                        (it.firstOrNull()?.code ?: 0) in 1536..1791
                                    } ?: "اتصال برقرار نشد."
                            } catch (e: Exception) {
                                issue =
                                    "دریافت توضیح ممکن نشد. اینترنت، قالب پاسخ سرویس و تنظیمات معلم را بررسی کن."
                            } finally {
                                busy = false
                            }
                        }
                    }
                } else Hint("برای دریافت پاسخ در درس‌یار، در تنظیمات برنامه اتصال معلم را ثبت کن.")
                Action("ارسال به چت‌بات گوشی", true, R.drawable.magic) {
                    val i =
                        Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, Teacher.instruction + "\n\n" + text)
                    runCatching {
                            ctx.startActivity(Intent.createChooser(i, "چت‌بات را انتخاب کن"))
                        }
                        .onFailure { issue = "اشتراک‌گذاری روی گوشی در دسترس نیست." }
                }
            }
            if (issue.isNotEmpty()) Hint(issue, Danger)
        }
}
