package ir.darsyar

import androidx.test.core.app.ApplicationProvider
import ir.darsyar.data.*
import ir.darsyar.domain.*
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OnlineTest {
    @Test
    fun tutor() {
        val endpoint =
            Teacher.Service("https://example.org/v1/chat/completions", "test", "dummy-token")
        assertTrue(Teacher.valid(endpoint))
        assertFalse(Teacher.valid(endpoint.copy(endpoint = "http://example.org/chat")))
        assertFalse(Teacher.valid(endpoint.copy(endpoint = "https://example.org/chat?key=hidden")))
        val entry =
            Entry(front = "Run?", back = "ran", image = "secretPhoto", audio = "secretSound")
        val text = Teacher.prompt(entry, "runned")
        val body = Teacher.payload(endpoint, text)
        assertTrue(body.contains("runned"))
        assertFalse(body.contains("secret") || body.contains("dummy-token"))
        assertEquals(2, JSONObject(body).getJSONArray("messages").length())
        assertEquals("آموزش", Teacher.read("""{"choices":[{"message":{"content":"آموزش"}}]}"""))
    }

    @Test
    fun catalogueAndIntegrity() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals(14, Edition.books.distinctBy { it.id }.size)
        for (b in Edition.books) {
            assertTrue(b.address().endsWith("1405-1406/" + b.folder + "/C" + b.id + ".pdf"))
            assertTrue(b.sha.length == 64 && b.size > 1000000)
            assertFalse(ctx.assets.list("privateStudy")!!.contains(b.id + ".pdf"))
        }
        val b =
            Edition.books
                .first()
                .copy(
                    size = 3,
                    sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                )
        val local = File(ctx.cacheDir, "testbook")
        b.storePdf("abc".byteInputStream(), local) {}
        assertTrue(runCatching { b.storePdf("xyz".byteInputStream(), local) {} }.isFailure)
        assertTrue(runCatching { b.storePdf("ab".byteInputStream(), local) {} }.isFailure)
        assertEquals("abc", local.readText())
    }
}
