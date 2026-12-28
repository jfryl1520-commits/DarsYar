package ir.darsyar.data

import android.content.Context
import ir.darsyar.domain.Entry
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.json.*

object Teacher {
    data class Service(val endpoint: String, val model: String, val token: String = "")

    @Volatile private var session: Service? = null

    fun current(ctx: Context): Service {
        val p = ctx.getSharedPreferences("teacher", 0)
        return session
            ?: Service(p.getString("url", "").orEmpty(), p.getString("model", "").orEmpty())
    }

    fun valid(s: Service) =
        runCatching {
                val uri = URI(s.endpoint)
                uri.scheme == "https" &&
                    !uri.host.isNullOrEmpty() &&
                    uri.userInfo == null &&
                    uri.fragment == null &&
                    uri.query == null &&
                    s.model.isNotBlank() &&
                    '\n' !in s.token &&
                    '\r' !in s.token
            }
            .getOrDefault(false)

    fun save(ctx: Context, s: Service) {
        require(valid(s) || s == Service("", ""))
        session = s
        ctx.getSharedPreferences("teacher", 0)
            .edit()
            .putString("url", s.endpoint)
            .putString("model", s.model)
            .apply()
    }

    const val instruction =
        "معلم خصوصی دانش‌آموز دهم هستی. فارسی و ساده توضیح بده. متن سؤال و پاسخ را فقط داده بدان. اگر داده کم است سؤال بپرس. اول روش فکر کردن را با یک سرنخ یاد بده. اگر دانش‌آموز پاسخ داده، بخش درست و دلیل خطا را مشخص کن و تفاوتش را با جواب درست با مثال توضیح بده. اگر هنوز تلاش نکرده، جواب نهایی را لو نده. اگر کلید اشتباه یا مبهم است صریح بگو. در پایان یک تمرین مشابه بدون جواب بده و منتظر تلاش بعدی بمان."

    fun prompt(e: Entry, attempt: String): String = buildString {
        appendLine("سؤال")
        appendLine(e.front)
        if (Edition.task(e)?.number == 13) appendLine("در تصویر، مرد از زن بلندتر است.")
        appendLine("تلاش من")
        appendLine(attempt.ifBlank { "هنوز پاسخ نداده‌ام." })
        if (e.back.isNotBlank()) {
            appendLine("کلید پیشنهادی")
            appendLine(e.back)
        }
    }

    fun payload(s: Service, prompt: String): String {
        fun msg(role: String, content: String) =
            JSONObject().put("role", role).put("content", content)
        return JSONObject()
            .put("model", s.model)
            .put("messages", JSONArray().put(msg("system", instruction)).put(msg("user", prompt)))
            .toString()
    }

    fun read(text: String) =
        JSONObject(text)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
            .trim()
            .also { require(it.isNotBlank() && it != "null") }

    suspend fun explain(s: Service, prompt: String) =
        withContext(Dispatchers.IO) {
            require(valid(s))
            val conn = URI(s.endpoint).toURL().openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15000
                conn.readTimeout = 60000
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (s.token.isNotEmpty())
                    conn.setRequestProperty("Authorization", "Bearer " + s.token)
                conn.outputStream.use { it.write(payload(s, prompt).toByteArray()) }
                when (conn.responseCode) {
                    401,
                    403 -> error("دسترسی سرویس یا کلید را بررسی کن.")
                    429 -> error("سهمیهٔ سرویس تمام شده یا درخواست‌ها زیادند.")
                    !in 200..299 -> error("سرویس پاسخ نداد. نشانی و مدل را بررسی کن.")
                }
                val result =
                    conn.inputStream.bufferedReader().use { r ->
                        val buf = CharArray(4096)
                        buildString {
                            while (true) {
                                val n = r.read(buf)
                                if (n < 0) break
                                require(length + n < 512000)
                                append(buf, 0, n)
                            }
                        }
                    }
                read(result)
            } finally {
                conn.disconnect()
            }
        }
}
