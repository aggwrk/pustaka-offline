package id.pustaka.offline.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceExtractorTest {
    @Test
    fun `splits multi sentence paragraph and preserves abbreviations and decimals`() {
        val text = "Dr. Clear menjelaskan aturan 1.5 persen. Kebiasaan kecil sangat kuat! Apakah Anda siap?"
        val span1 = SentenceExtractor.selectSentenceAt("block_0", text, 10)
        assertNotNull(span1)
        assertEquals("Dr. Clear menjelaskan aturan 1.5 persen.", span1!!.selectedText)
        assertEquals(3, span1.sentences.size)

        val span2 = SentenceExtractor.selectSentenceAt("block_0", text, text.indexOf("sangat"))
        assertNotNull(span2)
        assertEquals("Kebiasaan kecil sangat kuat!", span2!!.selectedText)
        assertTrue(span2.canExpandPrev)
        assertTrue(span2.canExpandNext)

        val expanded = span2.expandNext()
        assertEquals("Kebiasaan kecil sangat kuat! Apakah Anda siap?", expanded.selectedText)
        assertFalse(expanded.canExpandNext)
    }

    @Test
    fun `blank text returns null`() {
        assertNull(SentenceExtractor.selectSentenceAt("block_0", "   ", 0))
    }

    @Test
    fun `builds multi paragraph window context with accurate selection offsets`() {
        val segments = listOf(
            "Paragraf pertama.",
            "",
            "Kalimat awal paragraf kedua. Kalimat kedua paragraf kedua!",
            "Paragraf ketiga."
        )
        val ctx = SentenceExtractor.buildWindowContext(segments, targetIndex = 2, charOffsetInTarget = 35)
        assertNotNull(ctx)
        val selectedSentence = ctx!!.fullText.substring(ctx.initialSentenceStart, ctx.initialSentenceEnd)
        val selectedParagraph = ctx.fullText.substring(ctx.paragraphStart, ctx.paragraphEnd)
        assertEquals("Kalimat kedua paragraf kedua!", selectedSentence)
        assertEquals("Kalimat awal paragraf kedua. Kalimat kedua paragraf kedua!", selectedParagraph)
        assertTrue(ctx.fullText.contains("Paragraf pertama."))
        assertTrue(ctx.fullText.contains("Paragraf ketiga."))
    }
}
