package ir.darsyar

import android.app.*
import android.content.*
import androidx.lifecycle.*
import androidx.work.*
import ir.darsyar.data.*
import ir.darsyar.domain.*
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

open class StudyApp : Application(), Configuration.Provider {
    override val workManagerConfiguration by lazy { Configuration.Builder().build() }

    override fun onCreate() {
        super.onCreate()
        Edition.load(this)
    }

    val repo by lazy { Repository(this) }
}

class Reminder(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val repo = (ctx as StudyApp).repo
        val text =
            if (inputData.getBoolean("timer", false)) {
                if (!repo.completeTimer()) return Result.success()
                "تمرکزت عالی بود! حالا کمی استراحت کن."
            } else {
                if (!repo.options.first().reminder) return Result.success()
                val n =
                    repo.entries.first().count {
                        it.entry.ready && it.entry.due <= System.currentTimeMillis()
                    }
                val exams =
                    repo.books.first().count {
                        it.book.exam == LocalDate.now().plusDays(1).toEpochDay()
                    }
                if (n + exams == 0) return Result.success()
                "${n.fa()} کارت برای مرور داری." + if (exams > 0) " فردا امتحان داری!" else ""
            }
        val channel = "study"
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(channel, "یادآوری مطالعه", NotificationManager.IMPORTANCE_LOW)
        )
        val intent =
            PendingIntent.getActivity(
                ctx,
                1,
                Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        runCatching {
            nm.notify(
                30,
                Notification.Builder(ctx, channel)
                    .setSmallIcon(R.drawable.notify)
                    .setContentTitle("درس‌یار")
                    .setContentText(text)
                    .setContentIntent(intent)
                    .setAutoCancel(true)
                    .build(),
            )
        }
        return Result.success()
    }
}

data class State(
    val books: List<ShelfBook> = emptyList(),
    val items: List<Record> = emptyList(),
    val events: List<Event> = emptyList(),
    val options: Options = Options(),
    val loaded: Boolean = false,
)

class StudyVM(app: Application) : AndroidViewModel(app) {
    private val repo = (app as StudyApp).repo
    private val work by lazy { WorkManager.getInstance(app) }
    val state =
        combine(repo.books, repo.entries, repo.events, repo.options) { b, r, e, o ->
                State(b, r, e, o, true)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, State())
    val toast = MutableSharedFlow<Pair<String, Boolean>>(extraBufferCapacity = 8)

    fun say(s: String, party: Boolean = false) {
        toast.tryEmit(s to party)
    }

    val transferring = MutableStateFlow(false)
    private val savingName = MutableStateFlow(false)
    val savingProfile = savingName.asStateFlow()

    fun saveProfile(profile: Profile) = change {
        if (!savingName.compareAndSet(false, true)) return@change
        try {
            val registering = state.value.options.profile == null
            repo.saveProfile(profile)
            say(if (registering) "به درس‌یار خوش اومدی!" else "نامت به‌روز شد.", registering)
        } finally {
            savingName.value = false
        }
    }

    fun archive(uri: android.net.Uri, export: Boolean) = change {
        if (!transferring.compareAndSet(false, true)) return@change
        try {
            if (export) {
                repo.exportLibrary(uri)
                say("نسخهٔ کتابخانه ذخیره شد")
            } else {
                val count = repo.importLibrary(uri)
                say(
                    if (count == 0) "کتاب جدیدی در این نسخه نبود"
                    else "${count.fa()} کتاب اضافه شد",
                    count > 0,
                )
            }
        } catch (e: Exception) {
            say(
                if (export) "ذخیرهٔ فایل کامل نشد"
                else "نسخهٔ کتابخانه معتبر نیست یا فضای کافی وجود ندارد"
            )
        } finally {
            transferring.value = false
        }
    }

    fun importSite(uri: android.net.Uri) = change {
        try {
            val count = repo.fromWebsite(uri)
            say(
                if (count == 0) "کتاب جدیدی در این فایل نبود"
                else "${count.fa()} کتاب از سایت اضافه شد",
                count > 0,
            )
        } catch (e: Exception) {
            say("فایل خروجی درس‌یار خوانده نشد")
        }
    }

    init {
        change { repo.installEdition() }
    }

    private fun change(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                say("ذخیره نشد. فضای گوشی را بررسی کن.")
            }
        }
    }

    fun save(b: ShelfBook) = change {
        repo.save(b)
        if (b.book.progress == 100 && !b.book.finished) say("آفرین! کتاب را تمام کردی.", true)
        else if (b.id == 0L) say("کتابت به قفسه اضافه شد!", true)
        else if (b.book.page > b.book.highest)
            say(
                "آفرین! ${(b.book.page - b.book.highest).fa()} صفحه جلو رفتی.",
                b.book.page % 5 == 0,
            )
    }

    fun save(r: Record, quiet: Boolean = false) = change {
        repo.save(r)
        if (!quiet)
            say(
                if (r.entry.kind == Kind.QUESTION && r.entry.ready) "پاسخ ثبت شد!" else "ذخیره شد!",
                true,
            )
    }

    fun grade(r: Record, score: Int) = change {
        val next = r.entry.grade(score, System.currentTimeMillis())
        repo.save(r.copy(entry = next))
        say(
            if (score == 0) "۱۰ دقیقهٔ دیگر دوباره تمرین کن"
            else "مرور بعدی، ${next.interval.fa()} روز دیگر",
            score == 2,
        )
    }

    fun remove(b: ShelfBook) = change {
        val files =
            state.value.items
                .filter { it.bookId == b.id }
                .flatMap { listOf(it.entry.audio, it.entry.image) } + b.book.image
        repo.delete(b)
        files.forEach(::removeMedia)
    }

    private fun removeMedia(path: String) {
        if (path.isNotBlank()) java.io.File(path).delete()
    }

    fun remove(r: Record) = change {
        repo.delete(r)
        removeMedia(r.entry.audio)
        removeMedia(r.entry.image)
    }

    fun configure(o: Options) = change {
        repo.configure(o)
        if (o.reminder)
            work.enqueueUniquePeriodicWork(
                "review",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<Reminder>(24, TimeUnit.HOURS).build(),
            )
        else work.cancelUniqueWork("review")
    }

    fun timer(action: Int) = change {
        val o = repo.options.first()
        val now = System.currentTimeMillis()
        if (action == 1) {
            val length = if (o.remaining > 0) o.remaining else o.minutes * 60000L
            repo.timer(now + length, 0)
            work.enqueueUniqueWork(
                "focus",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<Reminder>()
                    .setInputData(workDataOf("timer" to true))
                    .setInitialDelay(length, TimeUnit.MILLISECONDS)
                    .build(),
            )
        } else {
            work.cancelUniqueWork("focus")
            repo.timer(0, if (action == 2) (o.until - now).coerceAtLeast(1) else 0)
        }
    }

    fun finish() = change { if (repo.completeTimer()) say("عالی بود! وقت استراحت است.", true) }
}
