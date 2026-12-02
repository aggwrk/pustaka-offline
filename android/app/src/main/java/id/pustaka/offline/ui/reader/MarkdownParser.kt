package id.pustaka.offline.ui.reader

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String, val index: Int) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class BulletItem(val text: String) : MarkdownBlock
    data class OrderedItem(val number: Int, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
}

object MarkdownParser {
    private val ORDERED_REGEX = Regex("^(\\d+)\\.\\s+(.*)$")

    fun parse(markdown: String): List<MarkdownBlock> {
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraphBuf = StringBuilder()
        var headingIndex = 0

        fun flushParagraph() {
            if (paragraphBuf.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(paragraphBuf.toString().trim()))
                paragraphBuf.clear()
            }
        }

        for (rawLine in markdown.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                flushParagraph()
                continue
            }

            when {
                line == "---" || line == "***" -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Divider)
                }
                line.startsWith("#### ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Heading(4, line.removePrefix("#### ").trim(), headingIndex++))
                }
                line.startsWith("### ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Heading(3, line.removePrefix("### ").trim(), headingIndex++))
                }
                line.startsWith("## ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Heading(2, line.removePrefix("## ").trim(), headingIndex++))
                }
                line.startsWith("# ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Heading(2, line.removePrefix("# ").trim(), headingIndex++))
                }
                line.startsWith("> ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Quote(line.removePrefix("> ").trim()))
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.BulletItem(line.drop(2).trim()))
                }
                else -> {
                    val orderedMatch = ORDERED_REGEX.matchEntire(line)
                    if (orderedMatch != null) {
                        flushParagraph()
                        val num = orderedMatch.groupValues[1].toIntOrNull() ?: 1
                        val text = orderedMatch.groupValues[2].trim()
                        blocks.add(MarkdownBlock.OrderedItem(num, text))
                    } else {
                        if (paragraphBuf.isNotEmpty()) paragraphBuf.append(' ')
                        paragraphBuf.append(line)
                    }
                }
            }
        }
        flushParagraph()
        return blocks
    }
}
