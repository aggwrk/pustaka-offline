package id.pustaka.offline.ui.reader

data class FreeSelectionContext(
    val fullText: String,
    val initialSentenceStart: Int,
    val initialSentenceEnd: Int,
    val paragraphStart: Int,
    val paragraphEnd: Int
)

data class TextSelectionSpan(
    val blockKey: String,
    val fullText: String,
    val sentences: List<IntRange>,
    val startSentenceIndex: Int,
    val endSentenceIndex: Int
) {
    val selectedRange: IntRange
        get() {
            if (sentences.isEmpty()) return 0 until fullText.length
            val start = sentences[startSentenceIndex.coerceIn(0, sentences.lastIndex)].first
            val end = sentences[endSentenceIndex.coerceIn(0, sentences.lastIndex)].last
            return start..end
        }

    val selectedText: String
        get() {
            if (fullText.isEmpty()) return ""
            val range = selectedRange
            val start = range.first.coerceIn(0, fullText.length)
            val endExclusive = (range.last + 1).coerceIn(start, fullText.length)
            return fullText.substring(start, endExclusive).trim()
        }

    val canExpandPrev: Boolean get() = startSentenceIndex > 0
    val canExpandNext: Boolean get() = endSentenceIndex < sentences.lastIndex
    val isWholeBlockSelected: Boolean
        get() = sentences.size <= 1 || (startSentenceIndex == 0 && endSentenceIndex == sentences.lastIndex)

    fun expandPrev(): TextSelectionSpan =
        if (canExpandPrev) copy(startSentenceIndex = startSentenceIndex - 1) else this

    fun expandNext(): TextSelectionSpan =
        if (canExpandNext) copy(endSentenceIndex = endSentenceIndex + 1) else this

    fun selectAll(): TextSelectionSpan =
        if (sentences.isNotEmpty()) copy(startSentenceIndex = 0, endSentenceIndex = sentences.lastIndex) else this
}

/**
 * Splits rendered paragraph text into sentence ranges and resolves which sentence
 * corresponds to a character offset from Compose `TextLayoutResult`.
 */
object SentenceExtractor {
    private val ABBREVIATIONS = setOf(
        "dr", "mr", "mrs", "ms", "prof", "vs", "etc", "no", "hal", "hlm", "dkk", "dll", "dsb", "e.g", "i.e"
    )
    private val CLOSING_CHARS = setOf('"', '\'', '”', '’', ')', ']')

    fun splitSentences(text: String): List<IntRange> {
        if (text.isBlank()) return emptyList()
        val result = mutableListOf<IntRange>()
        var start = 0
        val n = text.length
        var i = 0

        while (i < n) {
            val ch = text[i]
            if (ch == '.' || ch == '!' || ch == '?' || ch == '…') {
                // Skip ellipsis dots `...` until the final dot
                if (ch == '.' && i + 1 < n && text[i + 1] == '.') {
                    i++
                    continue
                }
                // Skip decimal numbers like 3.5 or 1.2
                if (ch == '.' && i > 0 && text[i - 1].isDigit() && i + 1 < n && text[i + 1].isDigit()) {
                    i++
                    continue
                }
                // Skip common abbreviations / single-letter initials like "J. K." or "Dr."
                if (ch == '.' && isAbbreviationEndingAt(text, i)) {
                    i++
                    continue
                }

                var endIdx = i
                while (endIdx + 1 < n && text[endIdx + 1] in CLOSING_CHARS) {
                    endIdx++
                }

                val nextIdx = endIdx + 1
                if (nextIdx >= n || text[nextIdx].isWhitespace()) {
                    addTrimmedRange(text, start, endIdx, result)
                    var nextStart = nextIdx
                    while (nextStart < n && text[nextStart].isWhitespace()) {
                        nextStart++
                    }
                    start = nextStart
                    i = nextStart
                    continue
                }
            }
            i++
        }

        if (start < n) {
            addTrimmedRange(text, start, n - 1, result)
        }
        return result
    }

    fun selectSentenceAt(blockKey: String, text: String, charOffset: Int): TextSelectionSpan? {
        val sentences = splitSentences(text)
        if (sentences.isEmpty()) return null
        val clamped = charOffset.coerceIn(0, (text.length - 1).coerceAtLeast(0))
        val idx = sentences.indexOfFirst { clamped in it }.let { found ->
            if (found >= 0) found
            else sentences.indices.minByOrNull { i ->
                val r = sentences[i]
                when {
                    clamped < r.first -> r.first - clamped
                    clamped > r.last -> clamped - r.last
                    else -> 0
                }
            } ?: 0
        }
        return TextSelectionSpan(
            blockKey = blockKey,
            fullText = text,
            sentences = sentences,
            startSentenceIndex = idx,
            endSentenceIndex = idx
        )
    }

    /**
     * Builds a multi-paragraph text window from plain-text segments so users can freely drag
     * selection handles across words, sentences, or adjacent paragraphs.
     */
    fun buildWindowContext(
        segments: List<String>,
        targetIndex: Int,
        charOffsetInTarget: Int,
        radiusBefore: Int = 3,
        radiusAfter: Int = 4
    ): FreeSelectionContext? {
        if (targetIndex !in segments.indices) return null
        val startIdx = (targetIndex - radiusBefore).coerceAtLeast(0)
        val endIdx = (targetIndex + radiusAfter).coerceAtMost(segments.lastIndex)

        val sb = StringBuilder()
        var targetStart = 0
        var targetEnd = 0

        for (i in startIdx..endIdx) {
            val seg = segments[i].trim()
            if (seg.isEmpty()) continue
            if (sb.isNotEmpty()) sb.append("\n\n")
            val segStart = sb.length
            sb.append(seg)
            val segEnd = sb.length
            if (i == targetIndex) {
                targetStart = segStart
                targetEnd = segEnd
            }
        }

        val fullText = sb.toString()
        if (fullText.isBlank()) return null

        val targetText = fullText.substring(targetStart, targetEnd)
        val sentenceSpan = selectSentenceAt("ctx", targetText, charOffsetInTarget)
        val sentenceStart = if (sentenceSpan != null) targetStart + sentenceSpan.selectedRange.first else targetStart
        val sentenceEnd = if (sentenceSpan != null) targetStart + sentenceSpan.selectedRange.last + 1 else targetEnd

        return FreeSelectionContext(
            fullText = fullText,
            initialSentenceStart = sentenceStart.coerceIn(0, fullText.length),
            initialSentenceEnd = sentenceEnd.coerceIn(0, fullText.length),
            paragraphStart = targetStart.coerceIn(0, fullText.length),
            paragraphEnd = targetEnd.coerceIn(0, fullText.length)
        )
    }

    private fun isAbbreviationEndingAt(text: String, dotIdx: Int): Boolean {
        var wordStart = dotIdx - 1
        while (wordStart >= 0 && (text[wordStart].isLetter() || text[wordStart] == '.')) {
            wordStart--
        }
        val token = text.substring(wordStart + 1, dotIdx).lowercase()
        if (token.isEmpty()) return false
        if (token.length == 1 && token[0].isLetter()) return true
        return token in ABBREVIATIONS
    }

    private fun addTrimmedRange(text: String, rawStart: Int, rawEnd: Int, out: MutableList<IntRange>) {
        var s = rawStart
        var e = rawEnd
        while (s <= e && text[s].isWhitespace()) s++
        while (e >= s && text[e].isWhitespace()) e--
        if (s <= e) {
            out.add(s..e)
        }
    }
}
