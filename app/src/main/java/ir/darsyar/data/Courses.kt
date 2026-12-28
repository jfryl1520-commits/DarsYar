package ir.darsyar.data

import android.content.Context
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.*

fun StudyFile.local(ctx: Context) = File(ctx.filesDir, "school/1405-1406/" + id + ".pdf")

fun StudyFile.address() =
    "http://chap.sch.ir/sites/default/files/lbooks/1405-1406/" + folder + "/C" + id + ".pdf"

internal suspend fun StudyFile.storePdf(input: InputStream, file: File, progress: (Int) -> Unit) {
    file.parentFile?.mkdirs()
    val tmp = File.createTempFile("course", ".part", file.parentFile)
    try {
        val digest = MessageDigest.getInstance("SHA-256")
        var count = 0L
        var last = -1
        tmp.outputStream().buffered().use { out ->
            val buf = ByteArray(32768)
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buf)
                if (n < 0) break
                count += n
                require(count <= size)
                digest.update(buf, 0, n)
                out.write(buf, 0, n)
                val pct = (count * 100 / size).toInt()
                if (last != pct) {
                    last = pct
                    progress(pct)
                }
            }
        }
        check(
            count == size &&
                digest.digest().joinToString("") {
                    (it.toInt() and 255).toString(16).padStart(2, '0')
                } == sha
        )
        check(tmp.renameTo(file))
    } finally {
        tmp.delete()
    }
}

suspend fun StudyFile.fetch(ctx: Context, progress: (Int) -> Unit) =
    withContext(Dispatchers.IO) {
        val conn = URL(address()).openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 20000
            conn.readTimeout = 45000
            conn.setRequestProperty("Accept-Encoding", "identity")
            check(conn.responseCode == 200)
            conn.inputStream.use { storePdf(it, local(ctx), progress) }
        } finally {
            conn.disconnect()
        }
    }
