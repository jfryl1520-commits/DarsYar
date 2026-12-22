package ir.darsyar.domain

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class StudyTest {
    @Test
    fun profileNames() {
        assertEquals("سید علی نیک‌خواه", Profile.from(" سید   علی ", "نیک‌خواه ")?.fullName)
        assertNull(Profile.from("   ", "کریمی"))
        assertNull(Profile.from("مریم", "‌"))
        assertNull(Profile.from("علی", "123"))
        assertNull(Profile.from("مریم", "م".repeat(65)))
    }

    @Test
    fun matching() {
        listOf(
                "ریاضی",
                "فیزیک",
                "شیمی",
                "زیست‌شناسی",
                "برنامه نویسی",
                "زبان انگلیسی",
                "فارسی",
                "تاریخ",
                "جغرافیا",
                "عربی",
                "دینی",
                "نقشه‌کشی فنی",
                "سیستم‌عامل",
                "آزمایشی",
            )
            .forEachIndexed { i, name -> assertEquals(name, i, identify(name)) }
        assertEquals(12, identify("شبکه‌های کامپیوتری"))
        assertEquals(4, identify("C++"))
        assertEquals(1, identify("دینامیک"))
        assertEquals(4, identify("توسعهٔ برنامه‌سازی و پایگاه داده"))
        assertEquals(12, identify("نصب و راه‌اندازی سیستم‌های رایانه‌ای"))
        assertEquals(0, identify("آمار و احتمال"))
        assertEquals(5, identify("زبان ۲"))
        assertEquals(6, identify("علوم و فنون ادبی"))
        assertEquals(11, identify("نقشه‌خوانی"))
        assertTrue(Book(total = 12, page = 5).nextStep().contains("۶"))
        assertEquals("123", "١۲3".digits())
    }

    @Test
    fun progress() {
        assertEquals(0, Book().progress)
        assertEquals(25, Book(total = 240, page = 60).progress)
        assertEquals(50, Book(chapters = listOf(Chapter("الف", true), Chapter("ب"))).progress)
        val date = LocalDate.of(2026, 1, 1)
        assertEquals("۲ روز تا امتحان", Book(exam = date.plusDays(2).toEpochDay()).countdown(date))
        val timed = Book(exam = date.toEpochDay(), examMinute = 575)
        assertEquals("۵ دقیقه تا امتحان", timed.countdown(date, 570))
        assertEquals("الان وقت امتحانه!", timed.countdown(date, 575))
        assertEquals("زمان شروع گذشت", timed.countdown(date, 580))
        assertEquals("امروز امتحان داری", timed.copy(examMinute = null).countdown(date, 580))
        assertEquals(Long.MAX_VALUE, timed.upcomingExam(date.toEpochDay(), 576))
    }

    @Test
    fun review() {
        val question = Entry(kind = Kind.QUESTION, front = "سؤال")
        assertFalse(question.ready)
        val card = question.copy(back = "جواب")
        assertTrue(card.ready)
        assertEquals(600000L, card.grade(0, 0).due)
        assertEquals(1, card.grade(1, 0).interval)
        assertEquals(2, card.grade(2, 0).interval)
        assertEquals(6, card.grade(2, 0).grade(2, 0).interval)
        assertEquals(90, card.copy(interval = 90).grade(2, 0).interval)
    }
}
