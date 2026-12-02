package id.pustaka.offline.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import id.pustaka.offline.data.local.dao.BookDao
import id.pustaka.offline.data.local.entity.CollectionEntity
import id.pustaka.offline.data.local.entity.QuoteEntity
import id.pustaka.offline.data.local.entity.ReadingPositionEntity
import id.pustaka.offline.data.local.model.AuthorSummary
import id.pustaka.offline.data.local.model.BookDetail
import id.pustaka.offline.data.local.model.BookListItem
import id.pustaka.offline.data.local.model.LibraryFilter
import id.pustaka.offline.data.local.model.LibraryStats
import kotlinx.coroutines.flow.Flow

class BookRepository(private val dao: BookDao) {

    fun getPagedBooks(
        searchQuery: String,
        collectionId: Int?,
        authorFilter: String?,
        libraryFilter: LibraryFilter
    ): Flow<PagingData<BookListItem>> {
        return Pager(
            config = PagingConfig(
                pageSize = 30,
                prefetchDistance = 12,
                initialLoadSize = 40,
                enablePlaceholders = false
            ),
            pagingSourceFactory = {
                dao.getPagedBooks(
                    searchQuery = searchQuery,
                    collectionId = collectionId,
                    authorFilter = authorFilter,
                    libraryFilter = libraryFilter
                )
            }
        ).flow
    }

    fun observeBookDetail(bookId: Int): Flow<BookDetail?> = dao.observeBookDetail(bookId)

    fun observeCollections(): Flow<List<CollectionEntity>> = dao.observeCollections()

    fun observeAuthors(query: String): Flow<List<AuthorSummary>> = dao.observeAuthors(query)

    fun observeLibraryStats(): Flow<LibraryStats> = dao.observeLibraryStats()

    suspend fun getRandomBookId(collectionName: String? = null): Int? {
        return if (collectionName.isNullOrBlank()) {
            dao.getRandomBookId()
        } else {
            dao.getRandomBookIdInCollection(collectionName)
        }
    }

    suspend fun toggleBookmark(bookId: Int) {
        val current = dao.getUserState(bookId)?.isBookmarked ?: false
        dao.setBookmarked(bookId, !current)
    }

    suspend fun toggleRead(bookId: Int) {
        val current = dao.getUserState(bookId)?.isRead ?: false
        val now = System.currentTimeMillis()
        dao.setReadStatus(
            bookId = bookId,
            isRead = !current,
            timestamp = now,
            progress = if (!current) 1f else 0f
        )
    }

    suspend fun touchLastReadAt(bookId: Int) {
        dao.touchLastReadAt(
            bookId = bookId,
            timestamp = System.currentTimeMillis()
        )
    }

    suspend fun getReadingPosition(bookId: Int): ReadingPositionEntity? =
        dao.getReadingPosition(bookId)

    suspend fun saveReadingPosition(
        bookId: Int,
        progress: Float,
        itemIndex: Int,
        itemOffset: Int
    ) {
        val now = System.currentTimeMillis()
        dao.updateReadingProgress(
            bookId = bookId,
            timestamp = now,
            progress = progress.coerceIn(0f, 1f)
        )
        dao.upsertReadingPosition(
            ReadingPositionEntity(
                bookId = bookId,
                itemIndex = itemIndex.coerceAtLeast(0),
                itemOffset = itemOffset.coerceAtLeast(0),
                updatedAt = now
            )
        )
    }

    fun observeQuotes(): Flow<List<QuoteEntity>> = dao.observeQuotes()

    /** Saves a quote if not already present. Returns `true` if newly inserted, `false` if duplicate. */
    suspend fun saveQuote(
        bookId: Int,
        bookTitle: String,
        bookAuthor: String,
        quoteText: String
    ): Boolean {
        val normalized = quoteText.trim()
        if (normalized.isEmpty()) return false
        if (dao.findQuote(bookId, normalized) != null) return false
        dao.insertQuote(
            QuoteEntity(
                bookId = bookId,
                bookTitle = bookTitle,
                bookAuthor = bookAuthor,
                quoteText = normalized,
                createdAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun deleteQuote(quoteId: Int) {
        dao.deleteQuote(quoteId)
    }
}
