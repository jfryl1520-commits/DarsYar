package ir.darsyar.ui

import android.content.*
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.*
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.darsyar.*
import ir.darsyar.R
import ir.darsyar.data.*
import ir.darsyar.domain.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*

private fun file(ctx: Context, ext: String): File {
    val dir = File(ctx.filesDir, "media").apply { mkdirs() }
    return File(dir, UUID.randomUUID().toString() + "." + ext)
}

fun decode(path: String, width: Int = 1280): Bitmap? =
    runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0 || width <= 0) return null
            // Android leaves inSampleSize at zero until explicitly set.
            opts.inSampleSize = 1
            while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > width * 1.5) opts
                .inSampleSize *= 2
            opts.inJustDecodeBounds = false
            val bmp = BitmapFactory.decodeFile(path, opts) ?: return null
            val orientation =
                runCatching {
                        ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
                    }
                    .getOrDefault(1)
            val angle =
                when (orientation) {
                    3,
                    4 -> 180f
                    5,
                    6 -> 90f
                    7,
                    8 -> 270f
                    else -> 0f
                }
            val matrix =
                Matrix().apply {
                    postRotate(angle)
                    if (orientation in listOf(2, 4, 5, 7)) postScale(-1f, 1f)
                }
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
        }
        .getOrNull()

@Composable
fun Photo(path: String, mod: Modifier = Modifier, fit: Boolean = false) {
    var failed by remember(path) { mutableStateOf(false) }
    val image by
        produceState<ImageBitmap?>(null, path) {
            value = null
            value =
                withContext(Dispatchers.IO) {
                    decode(path, if (fit) 1600 else 480)?.asImageBitmap()
                }
            failed = value == null
        }
    image?.let {
        Image(
            it,
            "تصویر",
            mod.clip(RoundedCornerShape(14.dp)),
            contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
        )
    }
        ?: Box(mod, contentAlignment = Alignment.Center) {
            if (failed) Hint("تصویر باز نشد. دوباره انتخابش کن.", Ink)
            else CircularProgressIndicator(Modifier.size(24.dp))
        }
}

internal fun importImage(ctx: Context, uri: android.net.Uri): String {
    val out = file(ctx, "img")
    try {
        requireNotNull(ctx.contentResolver.openInputStream(uri)).use { source ->
            out.outputStream().use { source.copyTo(it) }
        }
        requireNotNull(decode(out.path, 200)).recycle()
        return out.path
    } catch (e: Exception) {
        out.delete()
        throw e
    }
}

@Composable
fun PhotoPicker(
    path: String,
    camera: Boolean = true,
    onBusy: (Boolean) -> Unit = {},
    change: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val vm = model.current
    val scope = rememberCoroutineScope()
    var capture by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val photo =
        rememberLauncherForActivityResult(TakePicture()) { ok ->
            if (ok) change(capture) else if (capture.isNotEmpty()) File(capture).delete()
        }
    val latestChange by rememberUpdatedState(change)
    val selected: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null && !busy) {
            busy = true
            onBusy(true)
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { importImage(ctx, uri) }
                    latestChange(result)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    vm.say("عکس باز نشد. از «فایل‌ها» تصویر دیگری انتخاب کن.")
                } finally {
                    busy = false
                    onBusy(false)
                }
            }
        }
    }
    val gallery = rememberLauncherForActivityResult(PickVisualMedia(), selected)
    val documents = rememberLauncherForActivityResult(OpenDocument(), selected)
    fun openFiles() {
        runCatching { documents.launch(arrayOf("image/*")) }
            .onFailure { vm.say("فایل‌ها در دسترس نیست") }
    }
    if (camera && path.isNotEmpty()) Photo(path, Modifier.fillMaxWidth().height(170.dp), true)
    if (busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Hint("در حال آماده‌سازی عکس…")
        return
    }
    Rail {
        Action(if (camera) "گالری" else "عکس جلد", id = R.drawable.books) {
            runCatching { gallery.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
                .onFailure { openFiles() }
        }
        if (camera)
            Action("دوربین") {
                runCatching {
                        val f = file(ctx, "jpg")
                        capture = f.path
                        photo.launch(FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f))
                    }
                    .onFailure { vm.say("دوربین در دسترس نیست") }
            }
        if (path.isNotBlank()) Action("حذف عکس", danger = true) { change("") }
        Action("فایل‌ها") { openFiles() }
    }
}

@Composable
fun Dictate(append: (String) -> Unit) {
    val ctx = LocalContext.current
    var error by rememberSaveable { mutableStateOf("") }
    var lang by rememberSaveable { mutableStateOf("fa-IR") }
    val speech =
        rememberLauncherForActivityResult(StartActivityForResult()) { res ->
            val words =
                res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!words.isNullOrBlank()) {
                append(words)
                error = ""
            } else error = "صدا دریافت نشد. زبان گفتار و بستهٔ صوتی گوشی را بررسی کن."
        }
    fun launchSpeech() {
        error = ""
        runCatching {
                speech.launch(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                        putExtra(
                            RecognizerIntent.EXTRA_PROMPT,
                            if (lang == "fa-IR") "فارسی صحبت کن" else "Speak English",
                        )
                    }
                )
            }
            .onFailure { error = "سرویس گفتار گوشی فعال نیست. از میکروفون صفحه‌کلید استفاده کن." }
    }
    val permission =
        rememberLauncherForActivityResult(RequestPermission()) { granted ->
            if (granted) launchSpeech() else error = "برای ورود صوتی، دسترسی میکروفون را فعال کن."
        }
    Rail {
        listOf("fa-IR" to "گفتار فارسی", "en-US" to "گفتار انگلیسی").forEach { (code, label) ->
            Action(label, id = R.drawable.magic) {
                lang = code
                if (
                    ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                )
                    launchSpeech()
                else permission.launch(android.Manifest.permission.RECORD_AUDIO)
            }
        }
    }
    if (error.isNotBlank()) Hint(error, Danger)
}

@Composable
fun Speaker(text: String) {
    val ctx = LocalContext.current
    val vm = model.current
    var voice by remember { mutableStateOf<TextToSpeech?>(null) }
    var reading by remember { mutableStateOf(false) }
    DisposableEffect(text) {
        onDispose {
            voice?.shutdown()
            voice = null
        }
    }
    Action(if (reading) "توقف خواندن" else "بلندخوانی") {
        if (reading) {
            voice?.stop()
            reading = false
        } else {
            voice?.shutdown()
            voice =
                TextToSpeech(ctx.applicationContext) { status ->
                    val tts = voice
                    val fa =
                        tts?.voices?.firstOrNull {
                            it.locale.language == "fa" && !it.isNetworkConnectionRequired
                        }
                    if (status != TextToSpeech.SUCCESS || tts == null || fa == null)
                        vm.say("صدای فارسی آفلاین را در تنظیمات گوشی نصب کن.")
                    else {
                        tts.voice = fa
                        tts.setOnUtteranceProgressListener(
                            object : android.speech.tts.UtteranceProgressListener() {
                                override fun onStart(id: String) {
                                    reading = true
                                }

                                override fun onDone(id: String) {
                                    if (id == "end") reading = false
                                }

                                override fun onError(id: String) {
                                    reading = false
                                    vm.say("خواندن متن ممکن نشد")
                                }
                            }
                        )
                        val parts = text.chunked(2800)
                        parts.forEachIndexed { i, p ->
                            tts.speak(
                                p,
                                TextToSpeech.QUEUE_ADD,
                                null,
                                if (i == parts.lastIndex) "end" else i.toString(),
                            )
                        }
                    }
                }
        }
    }
}

@Composable
fun Player(path: String) {
    val vm = model.current
    var player by remember(path) { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(path) { onDispose { player?.release() } }
    Action(if (player == null) "پخش صدا" else "توقف پخش") {
        if (player != null) {
            player?.release()
            player = null
        } else
            runCatching {
                    player =
                        MediaPlayer().apply {
                            setDataSource(path)
                            prepare()
                            setOnCompletionListener {
                                it.release()
                                player = null
                            }
                            start()
                        }
                }
                .onFailure { vm.say("صدا باز نشد") }
    }
}

@Suppress("DEPRECATION")
@Composable
fun Recorder(path: String, recording: (Boolean) -> Unit, change: (String) -> Unit) {
    val vm = model.current
    val ctx = LocalContext.current
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var output by remember { mutableStateOf("") }
    fun start() {
        runCatching {
                output = file(ctx, "m4a").path
                val r = MediaRecorder()
                recorder = r
                r.setAudioSource(MediaRecorder.AudioSource.MIC)
                r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setOutputFile(output)
                r.prepare()
                r.start()
                recording(true)
            }
            .onFailure {
                recorder?.release()
                recorder = null
                vm.say("ضبط صدا شروع نشد")
            }
    }
    fun stop() {
        val r = recorder ?: return
        runCatching {
                r.stop()
                change(output)
            }
            .onFailure { vm.say("ضبط خیلی کوتاه بود") }
        r.release()
        recorder = null
        recording(false)
    }
    val permission =
        rememberLauncherForActivityResult(RequestPermission()) {
            if (it) start() else vm.say("برای ضبط، اجازهٔ میکروفون لازم است")
        }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            recorder?.release()
        }
    }
    Rail {
        Action(if (recorder == null) "ضبط صدا" else "پایان ضبط", danger = recorder != null) {
            if (recorder != null) stop()
            else if (
                ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
            )
                start()
            else permission.launch(android.Manifest.permission.RECORD_AUDIO)
        }
        if (path.isNotBlank() && recorder == null) {
            Player(path)
            Action("حذف صدا", danger = true) { change("") }
        }
    }
}
