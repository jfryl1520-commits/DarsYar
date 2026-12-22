package ir.darsyar.ui

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import ir.darsyar.R
import ir.darsyar.domain.*
import java.io.OutputStream
import kotlinx.coroutines.*

@Composable
fun PdfButton(name: String, notes: List<Entry>) {
    val ctx = LocalContext.current
    val vm = model.current
    val scope = rememberCoroutineScope()
    val destination =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/pdf")
        ) { uri ->
            if (uri != null)
                scope.launch {
                    val ok =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    requireNotNull(ctx.contentResolver.openOutputStream(uri)).use {
                                        writePdf(ctx, name, notes, it)
                                    }
                                }
                                .isSuccess
                        }
                    vm.say(if (ok) "فایل PDF ذخیره شد" else "فایل ذخیره نشد")
                }
        }
    Action("خروجی PDF", id = R.drawable.note) { destination.launch("نوت‌های $name.pdf") }
}

fun writePdf(ctx: Context, name: String, notes: List<Entry>, out: OutputStream) {
    val doc = PdfDocument()
    var active: PdfDocument.Page? = null
    try {
        drawPages(ctx, name, notes) { number ->
            active?.let(doc::finishPage)
            active = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create())
            active!!.canvas
        }
        doc.finishPage(active!!)
        active = null
        doc.writeTo(out)
    } finally {
        active?.let(doc::finishPage)
        doc.close()
    }
}

internal fun drawPages(ctx: Context, name: String, notes: List<Entry>, newPage: (Int) -> Canvas) {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val reg = ctx.resources.getFont(R.font.vazir)
    val bold = ctx.resources.getFont(R.font.vazir_bold)
    lateinit var canvas: Canvas
    var y = 0
    var number = 0
    fun next() {
        canvas = newPage(++number)
        paint.color = Color.rgb(220, 247, 252)
        canvas.drawRoundRect(30f, 26f, 565f, 80f, 15f, 15f, paint)
        paint.typeface = bold
        paint.textSize = 16f
        paint.color = Color.rgb(22, 67, 93)
        paint.textAlign = Paint.Align.RIGHT
        val title =
            TextUtils.ellipsize("درس‌یار   •   $name", paint, 440f, TextUtils.TruncateAt.END)
        canvas.drawText(title.toString(), 543f, 59f, paint)
        canvas.drawText(number.fa(), 77f, 59f, paint)
        paint.textAlign = Paint.Align.LEFT
        y = 100
    }
    next()
    fun paragraph(text: String, size: Float, heading: Boolean = false) {
        if (text.isBlank()) return
        paint.typeface = if (heading) bold else reg
        paint.textSize = size
        paint.color = if (heading) Color.rgb(0, 125, 111) else Color.rgb(32, 64, 89)
        val layout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, 505)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setLineSpacing(4f, 1f)
                .build()
        var line = 0
        while (line < layout.lineCount) {
            if (y + layout.getLineBottom(line) - layout.getLineTop(line) > 805) next()
            paint.typeface = if (heading) bold else reg
            paint.textSize = size
            paint.color = if (heading) Color.rgb(0, 125, 111) else Color.rgb(32, 64, 89)
            val top = layout.getLineTop(line)
            do {
                line++
            } while (line < layout.lineCount && y + layout.getLineBottom(line) - top <= 805)
            val h = layout.getLineBottom(line - 1) - top
            val c = canvas
            c.save()
            c.clipRect(42, y, 553, y + h)
            c.translate(45f, (y - top).toFloat())
            layout.draw(c)
            c.restore()
            y += h
        }
        y += 5
    }
    notes.forEachIndexed { i, n ->
        if (y > 704) next()
        paragraph("${(i+1).fa()}  •  ${n.front}", 18f, true)
        paragraph(n.location, 12f)
        paragraph(n.back, 14f)
        if (n.image.isNotBlank())
            decode(n.image)?.let { bmp ->
                val scale = minOf(505f / bmp.width, 250f / bmp.height)
                val h = bmp.height * scale
                if (y + h > 805) next()
                canvas.drawBitmap(
                    bmp,
                    null,
                    RectF(550 - bmp.width * scale, y.toFloat(), 550f, y + h),
                    null,
                )
                y += h.toInt() + 6
            }
        y += 18
    }
}
