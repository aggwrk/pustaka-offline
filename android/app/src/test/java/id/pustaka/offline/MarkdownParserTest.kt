package id.pustaka.offline.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    @Test
    fun `parses headings paragraphs bullets ordered lists quotes and dividers`() {
        val md = """
            ## Bagian 1: Awal

            Ini adalah paragraf **penting**.

            - Poin satu
            - Poin dua

            1. Langkah pertama
            2. Langkah kedua

            > Kutipan bijak

            ---
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(8, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertTrue(blocks[1] is MarkdownBlock.Paragraph)
        assertTrue(blocks[2] is MarkdownBlock.BulletItem)
        assertTrue(blocks[3] is MarkdownBlock.BulletItem)
        assertTrue(blocks[4] is MarkdownBlock.OrderedItem)
        assertTrue(blocks[5] is MarkdownBlock.OrderedItem)
        assertTrue(blocks[6] is MarkdownBlock.Quote)
        assertTrue(blocks[7] is MarkdownBlock.Divider)
    }
}
