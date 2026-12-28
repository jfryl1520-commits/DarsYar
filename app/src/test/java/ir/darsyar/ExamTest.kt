package ir.darsyar

import ir.darsyar.domain.*
import org.junit.Assert.*
import org.junit.Test

class ExamTest {
    @Test
    fun scores() {
        assertEquals("13.33", grade(2, 3))
        assertEquals("0", grade(0, 7))
        assertEquals("20", grade(7, 7))
        assertTrue(answerMatches(" I’m   HERE ", "I'm here || I am here"))
        assertFalse(answerMatches("", "yes||"))
        assertFalse(answerMatches("is", "isn't"))
        assertTrue(answerMatches("۱۲", "12"))
    }

    @Test
    fun sheet() {
        val rows =
            parseSheet("1. This is __.\nAnswer: red\n۲) How old?\n3. Where?\nAnswer Key\n2. ten")
        assertEquals(listOf("red", "ten", ""), rows.map { it.back })
        assertEquals("", parseSheet("1. A\n1. B\nAnswers\n1. z").first().back)
    }
}
