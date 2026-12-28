package ir.darsyar

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.darsyar.data.*
import ir.darsyar.ui.Solar
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CalendarTest {
    @Test
    fun solarBoundaries() {
        val epoch = LocalDate.of(2025, 3, 21).toEpochDay()
        assertEquals(Solar(1404, 1, 1), Solar.from(epoch))
        assertEquals(Solar(1403, 12, 30), Solar.from(epoch - 1))
        assertEquals(30, Solar(1403, 12, 1).length())
        assertEquals(29, Solar(1404, 12, 1).length())
        assertEquals(31, Solar(1405, 6, 1).length())
        assertEquals(30, Solar(1405, 7, 1).length())
        for (y in 1390..1430) for (m in 1..12) {
            val start = Solar(y, m, 1)
            assertEquals(start, Solar.from(start.epoch()))
            assertEquals(start.next(1), Solar.from(start.epoch() + start.length()))
        }
    }

    @Test
    fun migrateLibrary() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val file = "old-study.db"
        ctx.openOrCreateDatabase(file, 0, null).use { db ->
            db.execSQL(
                "CREATE TABLE books (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, subject INTEGER NOT NULL, color INTEGER NOT NULL, image TEXT NOT NULL, total INTEGER NOT NULL, page INTEGER NOT NULL, chapters TEXT NOT NULL, pinned INTEGER NOT NULL, exam INTEGER, highest INTEGER NOT NULL, finished INTEGER NOT NULL, websiteId TEXT NOT NULL, transferId TEXT NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, bookId INTEGER NOT NULL, kind TEXT NOT NULL, front TEXT NOT NULL, back TEXT NOT NULL, page TEXT NOT NULL, chapter TEXT NOT NULL, tag TEXT NOT NULL, color INTEGER NOT NULL, image TEXT NOT NULL, audio TEXT NOT NULL, pinned INTEGER NOT NULL, difficulty INTEGER NOT NULL, status INTEGER NOT NULL, due INTEGER NOT NULL, interval INTEGER NOT NULL, reviewed INTEGER NOT NULL, answered INTEGER NOT NULL, FOREIGN KEY(bookId) REFERENCES books(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            db.execSQL("CREATE INDEX index_entries_bookId ON entries(bookId)")
            db.execSQL(
                "CREATE TABLE events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, points INTEGER NOT NULL, minutes INTEGER NOT NULL, day INTEGER NOT NULL, timerId INTEGER)"
            )
            db.execSQL(
                "INSERT INTO books VALUES(1,'فیزیک',1,-1,'',100,20,'[]',0,20200,20,0,'','book-a')"
            )
            db.version = 1
        }
        val upgraded =
            Room.databaseBuilder(ctx, Library::class.java, file)
                .addMigrations(addExamTime, addQuestionPdf)
                .allowMainThreadQueries()
                .build()
        try {
            upgraded.openHelper.writableDatabase
                .query("SELECT name,exam,examMinute FROM books")
                .use {
                    assertTrue(it.moveToFirst())
                    assertEquals("فیزیک", it.getString(0))
                    assertEquals(20200L, it.getLong(1))
                    assertTrue(it.isNull(2))
                }
        } finally {
            upgraded.close()
        }
    }
}
