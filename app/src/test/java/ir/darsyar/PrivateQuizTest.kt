package ir.darsyar

import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import ir.darsyar.data.*
import ir.darsyar.domain.*
import ir.darsyar.ui.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h900dp")
class PrivateQuizTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun paperAndQuiz() {
        val vm by ui.activity.viewModels<StudyVM>()
        Assume.assumeTrue(Edition.books.isNotEmpty())
        ui.waitUntil(25000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.state.value.items.size == 40
        }
        val repo = (ui.activity.application as StudyApp).repo
        runBlocking { repo.installEdition() }
        val items = runBlocking { repo.entries.first() }.map { it.entry }
        assertEquals(14, runBlocking { repo.books.first() }.size)
        assertEquals(40, items.size)
        assertEquals(50, items.sumOf { units(it) })
        assertEquals(50, items.sumOf { earned(it, it.back) })
        assertEquals(0, items.sumOf { earned(it, "") })
        assertEquals(0, earned(items[19], "reza, yazd"))
        assertEquals(1, earned(items[19], "Reza, yazd"))
        assertEquals(2, earned(items[19], "Yazd, Reza"))
        assertEquals(1, earned(items[8], "۳"))
        assertEquals(1, earned(items[23], "a, an"))
        assertEquals("19.2", grade(48, 50))
        assertTrue(java.io.File(items[12].image).isFile)
        ui.runOnUiThread {
            ui.activity.setContent {
                CompositionLocalProvider(model provides vm) { Quiz(items.subList(8, 12)) {} }
            }
        }
        fun tap(s: String) {
            ui.onNodeWithText(s)
                .performScrollTo()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            ui.waitForIdle()
        }
        tap("3) will go")
        tap("بعدی")
        tap("1) more")
        tap("بعدی")
        tap("بعدی")
        tap("قبلی")
        tap("بعدی")
        tap("4) faster than")
        tap("ارسال آزمون")
        ui.onNodeWithText("نمره ۱۰ از ۲۰").assertExists()
        ui.onNodeWithText("پاسخ درست: the most").assertExists()
        ui.onNodeWithText("درست ۲ • غلط ۱ • ناقص ۰ • سفید ۱").assertExists()
        tap("پذیرش پاسخ")
        ui.onNodeWithText("نمره ۱۵ از ۲۰").assertExists()
        ui.runOnUiThread {
            ui.activity.setContent {
                CompositionLocalProvider(model provides vm) {
                    androidx.compose.runtime.key("full") { Quiz(items) {} }
                }
            }
        }
        ui.waitForIdle()
        Edition.tasks.forEachIndexed { index, t ->
            if (t.choices.isNotEmpty()) {
                tap((t.choices.indexOf(t.key) + 1).toString() + ") " + t.key)
            } else {
                ui.onNode(hasSetTextAction()).performTextReplacement(t.key)
                ui.waitForIdle()
            }
            tap(if (index == 39) "ارسال آزمون" else "بعدی")
        }
        ui.onNodeWithText("نمره ۲۰ از ۲۰").assertExists()
        ui.onNodeWithText("درست ۴۰ • غلط ۰ • ناقص ۰ • سفید ۰").assertExists()
        val ctx = ui.activity.application
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        for ((file, count) in listOf("paper" to 2, "solved" to 9)) {
            ctx.assets.open("privateStudy/" + file + ".pdf").use { input ->
                com.tom_roush.pdfbox.pdmodel.PDDocument.load(input).use { pdf ->
                    assertEquals(count, pdf.numberOfPages)
                    assertTrue(pdf.getPage(0).mediaBox.width > 0)
                }
            }
        }
    }
}
