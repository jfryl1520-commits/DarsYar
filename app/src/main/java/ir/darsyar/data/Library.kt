package ir.darsyar.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import ir.darsyar.domain.*
import java.time.LocalDate
import kotlinx.coroutines.flow.*
import org.json.JSONArray

@Entity(tableName = "books")
data class ShelfBook(@PrimaryKey(autoGenerate = true) val id: Long = 0, @Embedded val book: Book)

@Entity(
    tableName = "entries",
    indices = [Index("bookId")],
    foreignKeys =
        [
            ForeignKey(
                entity = ShelfBook::class,
                parentColumns = ["id"],
                childColumns = ["bookId"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
)
data class Record(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    @Embedded val entry: Entry,
) : java.io.Serializable

@Entity(tableName = "events")
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val points: Int,
    val minutes: Int = 0,
    val day: Long = LocalDate.now().toEpochDay(),
    val timerId: Long? = null,
)

class Chapters {
    @TypeConverter
    fun encode(list: List<Chapter>) =
        JSONArray().apply { list.forEach { put(JSONArray().put(it.name).put(it.read)) } }.toString()

    @TypeConverter
    fun decode(s: String): List<Chapter> {
        val array = JSONArray(s)
        return List(array.length()) { i ->
            array.getJSONArray(i).let { Chapter(it.getString(0), it.getBoolean(1)) }
        }
    }
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM books ORDER BY pinned DESC,id DESC") fun books(): Flow<List<ShelfBook>>

    @Query("SELECT * FROM entries ORDER BY pinned DESC,id DESC") fun records(): Flow<List<Record>>

    @Query("SELECT * FROM events") fun events(): Flow<List<Event>>

    @Query("SELECT * FROM books WHERE id=:id") suspend fun book(id: Long): ShelfBook?

    @Query("SELECT * FROM entries WHERE id=:id") suspend fun record(id: Long): Record?

    @Query("SELECT COUNT(*) FROM events WHERE timerId=:end") suspend fun logged(end: Long): Int

    @Upsert suspend fun save(b: ShelfBook)

    @Upsert suspend fun save(r: Record)

    @Insert suspend fun award(e: Event)

    @Insert suspend fun addBook(b: ShelfBook): Long

    @Query("SELECT COUNT(*) FROM books WHERE websiteId=:sourceId")
    suspend fun imported(sourceId: String): Int

    @Query("SELECT COUNT(*) FROM books WHERE transferId=:sourceId")
    suspend fun contains(sourceId: String): Int

    @Delete suspend fun remove(b: ShelfBook)

    @Delete suspend fun remove(r: Record)
}

@Database(
    entities = [ShelfBook::class, Record::class, Event::class],
    version = 3,
    exportSchema = false,
)
@TypeConverters(Chapters::class)
abstract class Library : RoomDatabase() {
    abstract fun dao(): LibraryDao
}

internal val Context.settings by preferencesDataStore("preferences")

internal val addQuestionPdf =
    object : androidx.room.migration.Migration(2, 3) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE entries ADD COLUMN pdf TEXT")
        }
    }

internal val addExamTime =
    object : androidx.room.migration.Migration(1, 2) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE books ADD COLUMN examMinute INTEGER")
        }
    }

class Repository(private val context: Context) {
    private val db =
        Room.databaseBuilder(context, Library::class.java, "study.db")
            .addMigrations(addExamTime, addQuestionPdf)
            .build()
    private val dao = db.dao()
    val books = dao.books()
    val entries = dao.records()
    val events = dao.events()
    private val sound = booleanPreferencesKey("sound")
    private val vibration = booleanPreferencesKey("vibration")
    private val reminder = booleanPreferencesKey("reminder")
    private val goal = intPreferencesKey("goal")
    private val minutes = intPreferencesKey("minutes")
    private val until = longPreferencesKey("until")
    private val remaining = longPreferencesKey("remaining")
    private val firstName = stringPreferencesKey("profile.firstName")
    private val lastName = stringPreferencesKey("profile.lastName")
    val options =
        context.settings.data.map { p ->
            Options(
                p[sound] ?: true,
                p[vibration] ?: true,
                p[reminder] ?: false,
                p[goal] ?: 30,
                p[minutes] ?: 25,
                p[until] ?: 0,
                p[remaining] ?: 0,
                Profile.from(p[firstName].orEmpty(), p[lastName].orEmpty()),
            )
        }

    suspend fun installEdition() =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (Edition.books.isEmpty()) return@withContext
            val prefs = context.getSharedPreferences("private-library", Context.MODE_PRIVATE)
            if (prefs.getBoolean("alavi-1", false)) return@withContext
            db.withTransaction {
                if (dao.contains("school-210289") == 0) Edition.insert(context, dao, books.first())
            }
            prefs.edit().putBoolean("alavi-1", true).apply()
        }

    suspend fun saveProfile(profile: Profile) {
        context.settings.edit {
            it[firstName] = profile.firstName
            it[lastName] = profile.lastName
        }
    }

    suspend fun configure(o: Options) {
        context.settings.edit {
            it[sound] = o.sound
            it[vibration] = o.vibration
            it[reminder] = o.reminder
            it[goal] = o.goal
            it[minutes] = o.minutes
        }
    }

    suspend fun timer(end: Long, left: Long) {
        context.settings.edit {
            it[until] = end
            it[remaining] = left
        }
    }

    suspend fun completeTimer(): Boolean {
        var complete = false
        context.settings.edit { p ->
            val end = p[until] ?: 0
            if (end > 0 && end <= System.currentTimeMillis()) {
                val m = p[minutes] ?: 25
                db.withTransaction {
                    if (dao.logged(end) == 0)
                        dao.award(
                            Event(
                                points = m + 10,
                                minutes = m,
                                timerId = end,
                                day =
                                    java.time.Instant.ofEpochMilli(end)
                                        .atZone(java.time.ZoneId.systemDefault())
                                        .toLocalDate()
                                        .toEpochDay(),
                            )
                        )
                }
                p[until] = 0L
                p[remaining] = 0L
                complete = true
            }
        }
        return complete
    }

    suspend fun save(row: ShelfBook) =
        db.withTransaction {
            val old = dao.book(row.id)?.book
            val b = row.book
            val high = maxOf(old?.highest ?: 0, b.page)
            val finish = b.progress == 100 && old?.finished != true
            val xp =
                (if (old == null) 10 else 0) + high - (old?.highest ?: 0) + (if (finish) 25 else 0)
            dao.save(
                row.copy(book = b.copy(highest = high, finished = finish || old?.finished == true))
            )
            if (xp > 0) dao.award(Event(points = xp))
        }

    suspend fun save(row: Record) =
        db.withTransaction {
            val old = dao.record(row.id)?.entry
            val e = row.entry
            val first = e.kind == Kind.QUESTION && e.ready && old?.answered != true
            val xp =
                (if (old == null) 5 else 0) +
                    (if (first) 10 else 0) +
                    (if (e.reviewed > (old?.reviewed ?: 0)) 3 else 0)
            dao.save(row.copy(entry = e.copy(answered = first || old?.answered == true)))
            if (xp > 0) dao.award(Event(points = xp))
        }

    suspend fun delete(row: ShelfBook) = dao.remove(row)

    suspend fun delete(row: Record) = dao.remove(row)

    suspend fun exportLibrary(uri: android.net.Uri) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val snapshot = db.withTransaction { books.first() to entries.first() }
            Archive.write(context, uri, snapshot.first, snapshot.second)
        }

    suspend fun importLibrary(uri: android.net.Uri): Int =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val snapshot = Archive.read(context, uri)
            val keep = mutableSetOf<String>()
            try {
                val n =
                    db.withTransaction {
                        var count = 0
                        val inserted = mutableSetOf<String>()
                        for ((b, records) in snapshot.library) {
                            if (
                                dao.contains(b.transferId) > 0 ||
                                    (b.websiteId.isNotBlank() && dao.imported(b.websiteId) > 0)
                            )
                                continue
                            val id = dao.addBook(ShelfBook(book = b))
                            inserted.add(b.image)
                            for (e in records) {
                                dao.save(Record(bookId = id, entry = e))
                                inserted.add(e.image)
                                inserted.add(e.audio)
                                e.pdf?.let { inserted.add(it) }
                            }
                            count++
                        }
                        count to inserted
                    }
                keep.addAll(n.second)
                n.first
            } finally {
                snapshot.files.filterNot { it.path in keep }.forEach { it.delete() }
            }
        }

    suspend fun fromWebsite(uri: android.net.Uri): Int =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val input = requireNotNull(context.contentResolver.openInputStream(uri))
            val root =
                input.bufferedReader().use { reader ->
                    val text = StringBuilder()
                    val buffer = CharArray(8192)
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        require(text.length + count <= 12_000_000)
                        text.append(buffer, 0, count)
                    }
                    org.json.JSONObject(text.toString())
                }
            require(root.getInt("version") == 1)
            val books = root.getJSONArray("books")
            db.withTransaction {
                var count = 0
                for (i in books.length() - 1 downTo 0) {
                    val src = books.getJSONObject(i)
                    val uid = src.getString("id")
                    require(uid.isNotBlank())
                    if (dao.imported(uid) > 0) continue
                    val name = src.getString("name")
                    val total = src.optInt("total")
                    val page = src.optInt("page")
                    require(name.isNotBlank() && page in 0..total)
                    val subject =
                        src.optInt("subject", -1).let { if (it == -2) subjects.lastIndex else it }
                    require(subject in -1..subjects.lastIndex)
                    val img = src.optString("image")
                    val path =
                        if (img.startsWith("data:image/jpeg;base64,")) {
                            val dir = java.io.File(context.filesDir, "media").apply { mkdirs() }
                            val f =
                                java.io.File(dir, java.util.UUID.randomUUID().toString() + ".jpg")
                            f.writeBytes(
                                android.util.Base64.decode(
                                    img.substringAfter(','),
                                    android.util.Base64.DEFAULT,
                                )
                            )
                            f.path
                        } else ""
                    val id =
                        dao.addBook(
                            ShelfBook(
                                book =
                                    Book(
                                        name = name,
                                        subject = subject,
                                        image = path,
                                        page = page,
                                        total = total,
                                        highest = maxOf(page, src.optInt("record")),
                                        finished = src.optBoolean("finished"),
                                        websiteId = uid,
                                    )
                            )
                        )
                    for (key in listOf("notes", "questions")) {
                        val entries = src.getJSONArray(key)
                        for (j in entries.length() - 1 downTo 0) {
                            val obj = entries.getJSONObject(j)
                            val q = key == "questions"
                            val answer = if (q) obj.optString("answer") else obj.getString("text")
                            val entry =
                                Entry(
                                    kind = if (q) Kind.QUESTION else Kind.NOTE,
                                    front = obj.getString(if (q) "text" else "title"),
                                    back = answer,
                                    chapter = obj.optString("place"),
                                    tag = obj.optString("tag"),
                                    pinned = obj.optBoolean("pin"),
                                    status = if (q && answer.isNotBlank()) 1 else 0,
                                    answered = q && answer.isNotBlank(),
                                    difficulty =
                                        levels.indexOf(obj.optString("difficulty")).let {
                                            if (it < 0) 1 else it
                                        },
                                )
                            dao.save(Record(bookId = id, entry = entry))
                        }
                    }
                    count++
                }
                count
            }
        }
}
