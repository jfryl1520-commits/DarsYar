package ir.darsyar

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.*
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import ir.darsyar.domain.parseSheet
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SheetTest {
    @Test
    fun extract() {
        PDFBoxResourceLoader.init(ApplicationProvider.getApplicationContext())
        val bytes = java.io.ByteArrayOutputStream()
        PDDocument().use { doc ->
            val p = PDPage()
            doc.addPage(p)
            PDPageContentStream(doc, p).use { writer ->
                writer.beginText()
                writer.setFont(PDType1Font.HELVETICA, 12f)
                writer.newLineAtOffset(45f, 680f)
                for (line in listOf("1. Color?", "2. Age?", "Answer Key", "1. red", "2. ten")) {
                    writer.showText(line)
                    writer.newLineAtOffset(0f, -24f)
                }
                writer.endText()
            }
            doc.save(bytes)
        }
        PDDocument.load(bytes.toByteArray()).use { doc ->
            assertEquals(
                listOf("red", "ten"),
                parseSheet(PDFTextStripper().getText(doc)).map { it.back },
            )
        }
    }
}
