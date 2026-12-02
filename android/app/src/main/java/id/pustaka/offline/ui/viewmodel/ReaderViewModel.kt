package id.pustaka.offline.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.pustaka.offline.data.local.ReaderPreferences
import id.pustaka.offline.data.local.entity.ReadingPositionEntity
import id.pustaka.offline.data.local.model.BookDetail
import id.pustaka.offline.data.local.model.ReaderFont
import id.pustaka.offline.data.local.model.ReaderPrefs
import id.pustaka.offline.data.local.model.ReaderTheme
import id.pustaka.offline.data.repository.BookRepository
import id.pustaka.offline.ui.reader.MarkdownBlock
import id.pustaka.offline.ui.reader.MarkdownParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReaderUiState(
    val isLoading: Boolean = true,
    val book: BookDetail? = null,
    val takeaways: List<String> = emptyList(),
    val blocks: List<MarkdownBlock> = emptyList(),
    val tocEntries: List<Pair<Int, String>> = emptyList(),
    val savedPosition: ReadingPositionEntity? = null,
    val positionLoaded: Boolean = false
)

class ReaderViewModel(
    private val bookId: Int,
    private val repository: BookRepository,
    private val readerPreferences: ReaderPreferences
) : ViewModel() {

    val prefs: StateFlow<ReaderPrefs> = readerPreferences.state

    private val _savedPosition = MutableStateFlow<ReadingPositionEntity?>(null)
    private val _positionLoaded = MutableStateFlow(false)

    val uiState: StateFlow<ReaderUiState> = combine(
        repository.observeBookDetail(bookId),
        _savedPosition,
        _positionLoaded
    ) { detail, savedPos, posLoaded ->
        if (detail == null) {
            ReaderUiState(isLoading = false, book = null, savedPosition = savedPos, positionLoaded = posLoaded)
        } else {
            val parsed = withContext(Dispatchers.Default) {
                val blocks = MarkdownParser.parse(detail.contentMd)
                val takeaways = detail.keyTakeaways
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                val toc = blocks.mapIndexedNotNull { idx, block ->
                    if (block is MarkdownBlock.Heading && block.level <= 2) {
                        idx to block.text
                    } else {
                        null
                    }
                }
                Triple(takeaways, blocks, toc)
            }
            ReaderUiState(
                isLoading = false,
                book = detail,
                takeaways = parsed.first,
                blocks = parsed.second,
                tocEntries = parsed.third,
                savedPosition = savedPos,
                positionLoaded = posLoaded
            )
        }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderUiState())

    init {
        viewModelScope.launch {
            _savedPosition.value = repository.getReadingPosition(bookId)
            _positionLoaded.value = true
            repository.touchLastReadAt(bookId)
        }
    }

    fun toggleBookmark() {
        viewModelScope.launch { repository.toggleBookmark(bookId) }
    }

    fun toggleRead() {
        viewModelScope.launch { repository.toggleRead(bookId) }
    }

    fun saveReadingPosition(progress: Float, itemIndex: Int, itemOffset: Int) {
        viewModelScope.launch(NonCancellable) {
            repository.saveReadingPosition(bookId, progress, itemIndex, itemOffset)
        }
    }

    fun saveQuote(quoteText: String, onSaved: (Boolean) -> Unit) {
        val book = uiState.value.book ?: return
        viewModelScope.launch {
            val inserted = repository.saveQuote(
                bookId = book.id,
                bookTitle = book.title,
                bookAuthor = book.author,
                quoteText = quoteText
            )
            onSaved(inserted)
        }
    }

    fun setFontSize(sizeSp: Float) = readerPreferences.setFontSize(sizeSp)

    fun setTheme(theme: ReaderTheme) = readerPreferences.setTheme(theme)

    fun setFont(font: ReaderFont) = readerPreferences.setFont(font)

    class Factory(
        private val bookId: Int,
        private val repository: BookRepository,
        private val readerPreferences: ReaderPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(bookId, repository, readerPreferences) as T
        }
    }
}
