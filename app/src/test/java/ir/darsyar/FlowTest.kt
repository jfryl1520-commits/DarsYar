package ir.darsyar

import android.net.Uri
import androidx.activity.viewModels
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.datastore.preferences.core.edit
import ir.darsyar.data.Archive
import ir.darsyar.data.settings
import ir.darsyar.domain.Kind
import ir.darsyar.domain.Profile
import ir.darsyar.ui.Solar
import ir.darsyar.ui.decode
import ir.darsyar.ui.drawPages
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = EmptyStudyApp::class, sdk = [35], qualifiers = "w412dp-h900dp")
class FlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun awaitState(check: () -> Boolean) {
        ui.waitUntil(15000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            check()
        }
    }

    private fun tap(text: String) {
        ui.onNodeWithText(text)
            .performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        ui.waitForIdle()
    }

    private fun register() {
        val vm by ui.activity.viewModels<StudyVM>()
        awaitState { vm.state.value.loaded }
        ui.onNodeWithTag("shelf").assertDoesNotExist()
        ui.onNodeWithTag("firstName").performTextInput("  سارا  ")
        ui.onNodeWithTag("lastName").performTextInput("نیک‌خواه")
        tap("ثبت‌نام و شروع")
        awaitState { vm.state.value.options.profile?.fullName == "سارا نیک‌خواه" }
        ui.onNodeWithTag("shelf").performScrollToIndex(0)
        ui.onNodeWithText("سلام، سارا!").assertExists()
    }

    @Test
    fun registerEditReopenStudyAndKeepExistingLibrary() {
        val vm by ui.activity.viewModels<StudyVM>()
        awaitState { vm.state.value.loaded }
        tap("ثبت‌نام و شروع")
        ui.onNodeWithText("نام را وارد کن.").assertExists()
        ui.onNodeWithText("نام خانوادگی را وارد کن.").assertExists()
        register()
        ui.onNodeWithText("تنظیمات").performClick()
        ui.onNodeWithText("سارا نیک‌خواه").assertExists()
        tap("ویرایش نام")
        ui.onNodeWithTag("firstName").performTextReplacement("مینا")
        ui.onNodeWithTag("lastName").performTextReplacement("کریمی")
        tap("ذخیرهٔ تغییرات")
        awaitState { vm.state.value.options.profile?.fullName == "مینا کریمی" }
        ui.onNodeWithText("مینا کریمی").assertExists()
        val repo = (ui.activity.application as StudyApp).repo
        assertEquals(Profile.from("مینا", "کریمی"), runBlocking { repo.options.first().profile })
        ui.onNodeWithText("خانه").performClick()
        ui.onNodeWithText("سلام، مینا!").assertExists()
        ui.activityRule.scenario.recreate()
        ui.waitForIdle()
        ui.onNodeWithText("ثبت‌نام و شروع").assertDoesNotExist()
        ui.onNodeWithText("سلام، مینا!").assertExists()
        createBookAndReviewNote(vm)

        // Simulate upgrading an existing library without a local profile.
        ui.onNodeWithText("خانه").performClick()
        ui.onNodeWithTag("shelf").performScrollToIndex(0)
        ui.onNodeWithText("سلام، مینا!").assertExists()
        val before = vm.state.value
        val preferences = ui.activity.applicationContext.settings
        runBlocking { preferences.edit { it.clear() } }
        awaitState { vm.state.value.options.profile == null }
        ui.onNodeWithText("خوش برگشتی!").assertExists()
        register()
        assertEquals(before.books, vm.state.value.books)
        assertEquals(before.items, vm.state.value.items)
    }

    private fun createBookAndReviewNote(vm: StudyVM) {
        ui.onNodeWithTag("shelf").performScrollToNode(hasText("افزودن کتاب"))
        tap("افزودن کتاب")
        val name = ui.onNode(hasSetTextAction() and hasText("نام کتاب"))
        name.performTextInput("فیزیک")
        name.assert(hasText("فیزیک"))
        val activity = ui.activity
        val uri = Uri.parse("content://gallery.test/images/42")
        val bytes = activity.resources.openRawResource(R.drawable.owl).use { it.readBytes() }
        shadowOf(activity.contentResolver).registerInputStream(uri, bytes.inputStream())
        tap("عکس جلد")
        ui.runOnIdle {
            val shadow = shadowOf(activity)
            val picker = shadow.nextStartedActivityForResult
            shadow.receiveResult(
                picker.intent,
                android.app.Activity.RESULT_OK,
                android.content.Intent().setData(uri),
            )
        }
        ui.waitUntil(15000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            ui.onAllNodesWithText("حذف عکس").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNode(hasSetTextAction() and hasText("کل صفحات")).performTextInput("10")
        tap("تاریخ و ساعت امتحان")
        ui.onNodeWithTag("solarDay12").performScrollTo().performClick()
        ui.onNodeWithTag("examHour").performScrollTo().performTextInput("۰۹")
        ui.onNodeWithTag("examMinute").performScrollTo().performTextInput("۳۵")
        tap("تأیید تاریخ و ساعت")
        tap("ذخیرهٔ کتاب")
        ui.onNodeWithText("ذخیرهٔ کتاب").assertDoesNotExist()
        awaitState { vm.state.value.books.isNotEmpty() }
        val cover = vm.state.value.books.single().book.image
        val saved = vm.state.value.books.single().book
        assertEquals(12, Solar.from(requireNotNull(saved.exam)).day)
        assertEquals(575, saved.examMinute)
        assertArrayEquals(bytes, File(cover).readBytes())
        val thumb = requireNotNull(decode(cover, 200))
        assertTrue(thumb.width in 1..300)
        thumb.recycle()
        ui.activityRule.scenario.recreate()
        ui.waitForIdle()
        ui.onNodeWithTag("shelf").performScrollToNode(hasText("فیزیک"))
        tap("فیزیک")
        ui.onNodeWithText("۰۹:۳۵", substring = true).assertExists()
        tap("صفحهٔ ۱ رو خوندم")
        awaitState { vm.state.value.books.single().book.page == 1 }
        assertEquals(cover, vm.state.value.books.single().book.image)
        tap("افزودن نوت جدید")
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("سرعت")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("مسافت تقسیم بر زمان")
        tap("ذخیره")
        awaitState { vm.state.value.items.size == 1 }
        ui.onNodeWithText("مرور").performClick()
        tap("سرعت")
        ui.onNodeWithText("بلدم")
            .performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        ui.waitForIdle()
        awaitState { vm.state.value.items.first().entry.interval == 2 }
        val ctx = ui.activity
        val s = vm.state.value
        val zip = Uri.fromFile(File(ctx.cacheDir, "export.zip"))
        Archive.write(ctx, zip, s.books, s.items)
        val restored = Archive.read(ctx, zip).library.single()
        assertEquals(s.books.single().book.copy(image = restored.first.image), restored.first)
        assertArrayEquals(bytes, File(restored.first.image).readBytes())
        assertEquals(s.items.single().entry, restored.second.single())
        var pages = 0
        val bitmap =
            android.graphics.Bitmap.createBitmap(595, 842, android.graphics.Bitmap.Config.ARGB_8888)
        drawPages(ctx, "فیزیک", List(24) { restored.second.single() }) {
            pages++
            android.graphics.Canvas(bitmap)
        }
        assertTrue(pages > 1)
        assertNotEquals(0, bitmap.getPixel(60, 40))
        val web = File(ctx.cacheDir, "web.json")
        web.writeText(
            """{"version":1,"books":[{"id":"test","name":"ریاضی","notes":[],"questions":[{"text":"چند؟","answer":"دو"}]}]}"""
        )
        vm.importSite(Uri.fromFile(web))
        awaitState { vm.state.value.books.size == 2 }
        assertEquals(
            "دو",
            vm.state.value.items.single { it.entry.kind == Kind.QUESTION }.entry.back,
        )
    }
}

class EmptyStudyApp : StudyApp() {
    override fun onCreate() {
        super.onCreate()
        getSharedPreferences("private-library", 0).edit().putBoolean("alavi-1", true).commit()
    }
}
