package id.pustaka.offline.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import id.pustaka.offline.data.local.entity.CollectionEntity
import id.pustaka.offline.data.local.entity.QuoteEntity
import id.pustaka.offline.data.local.model.AuthorSummary
import id.pustaka.offline.data.local.model.BookListItem
import id.pustaka.offline.data.local.model.LibraryFilter
import id.pustaka.offline.data.local.model.LibraryStats
import id.pustaka.offline.data.repository.BookRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExploreFilterState(
    val searchQuery: String = "",
    val selectedCollection: CollectionEntity? = null,
    val selectedAuthor: String? = null
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: BookRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCollection = MutableStateFlow<CollectionEntity?>(null)
    val selectedCollection: StateFlow<CollectionEntity?> = _selectedCollection.asStateFlow()

    private val _selectedAuthor = MutableStateFlow<String?>(null)
    val selectedAuthor: StateFlow<String?> = _selectedAuthor.asStateFlow()

    private val _authorSheetQuery = MutableStateFlow("")
    val authorSheetQuery: StateFlow<String> = _authorSheetQuery.asStateFlow()

    private val _libraryFilter = MutableStateFlow(LibraryFilter.BOOKMARKED)
    val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

    val collections: StateFlow<List<CollectionEntity>> = repository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val libraryStats: StateFlow<LibraryStats> = repository.observeLibraryStats()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            LibraryStats(totalBooks = 0, bookmarkedCount = 0, readCount = 0, historyCount = 0, quotesCount = 0)
        )

    val savedQuotes: StateFlow<List<QuoteEntity>> = repository.observeQuotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val authors: StateFlow<List<AuthorSummary>> = _authorSheetQuery
        .debounce(150)
        .distinctUntilChanged()
        .flatMapLatest { q -> repository.observeAuthors(q.trim()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val exploreBooks: Flow<PagingData<BookListItem>> = combine(
        _searchQuery.debounce(180).distinctUntilChanged(),
        _selectedCollection,
        _selectedAuthor
    ) { query, collection, author ->
        ExploreFilterState(query, collection, author)
    }
        .distinctUntilChanged()
        .flatMapLatest { state ->
            repository.getPagedBooks(
                searchQuery = state.searchQuery,
                collectionId = state.selectedCollection?.id,
                authorFilter = state.selectedAuthor,
                libraryFilter = LibraryFilter.ALL
            )
        }
        .cachedIn(viewModelScope)

    val libraryBooks: Flow<PagingData<BookListItem>> = _libraryFilter
        .flatMapLatest { filter ->
            repository.getPagedBooks(
                searchQuery = "",
                collectionId = null,
                authorFilter = null,
                libraryFilter = filter
            )
        }
        .cachedIn(viewModelScope)

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCollection(collection: CollectionEntity?) {
        _selectedCollection.value = collection
    }

    fun selectAuthor(author: String?) {
        _selectedAuthor.value = author
    }

    fun setAuthorSheetQuery(query: String) {
        _authorSheetQuery.value = query
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _libraryFilter.value = filter
    }

    fun clearAllFilters() {
        _searchQuery.value = ""
        _selectedCollection.value = null
        _selectedAuthor.value = null
    }

    fun toggleBookmark(bookId: Int) {
        viewModelScope.launch {
            repository.toggleBookmark(bookId)
        }
    }

    fun deleteQuote(quoteId: Int) {
        viewModelScope.launch {
            repository.deleteQuote(quoteId)
        }
    }

    fun openRandomBook(onFound: (Int) -> Unit) {
        viewModelScope.launch {
            val id = repository.getRandomBookId(_selectedCollection.value?.name)
            if (id != null) onFound(id)
        }
    }

    class Factory(private val repository: BookRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
