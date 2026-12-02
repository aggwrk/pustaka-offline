package id.pustaka.offline.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import id.pustaka.offline.data.local.FtsQuerySanitizer
import id.pustaka.offline.data.local.entity.BookEntity
import id.pustaka.offline.data.local.entity.CollectionEntity
import id.pustaka.offline.data.local.entity.QuoteEntity
import id.pustaka.offline.data.local.entity.ReadingPositionEntity
import id.pustaka.offline.data.local.entity.UserBookStateEntity
import id.pustaka.offline.data.local.model.AuthorSummary
import id.pustaka.offline.data.local.model.BookDetail
import id.pustaka.offline.data.local.model.BookListItem
import id.pustaka.offline.data.local.model.LibraryFilter
import id.pustaka.offline.data.local.model.LibraryStats
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @RawQuery(observedEntities = [BookEntity::class, UserBookStateEntity::class])
    fun getPagedBooksRaw(query: SupportSQLiteQuery): PagingSource<Int, BookListItem>

    fun getPagedBooks(
        searchQuery: String,
        collectionId: Int?,
        authorFilter: String?,
        libraryFilter: LibraryFilter
    ): PagingSource<Int, BookListItem> {
        val trimmedQuery = searchQuery.trim()
        val ftsMatch = FtsQuerySanitizer.toMatchExpression(trimmedQuery)
        val args = mutableListOf<Any>()
        val joins = StringBuilder()
        val where = StringBuilder("WHERE 1=1")

        // 1. JOIN clauses (keep FTS5 scan + bm25 isolated inside subquery for Android SQLite compatibility)
        if (ftsMatch != null) {
            joins.append(
                """
                 INNER JOIN (
                    SELECT rowid AS book_id, bm25(books_fts, 20.0, 12.0, 6.0, 5.0, 3.0, 1.0) AS fts_score
                    FROM books_fts
                    WHERE books_fts MATCH ?
                    LIMIT -1
                ) fts ON fts.book_id = b.id
                """.trimIndent().let { " $it" }
            )
            args.add(ftsMatch)
        }

        if (collectionId != null) {
            joins.append(" INNER JOIN book_collections bc ON bc.book_id = b.id")
        }

        joins.append(" LEFT JOIN user_book_state u ON u.book_id = b.id")

        // 2. WHERE clauses (bound in exact SQL appearance order)
        if (ftsMatch == null && trimmedQuery.isNotEmpty()) {
            val escaped = FtsQuerySanitizer.escapeLike(trimmedQuery.lowercase())
            val likePattern = "%$escaped%"
            where.append(
                " AND (LOWER(b.title) LIKE ? ESCAPE '\\' OR LOWER(b.author) LIKE ? ESCAPE '\\' " +
                    "OR LOWER(b.categories) LIKE ? ESCAPE '\\' OR LOWER(b.primary_collection) LIKE ? ESCAPE '\\' " +
                    "OR LOWER(b.subtitle) LIKE ? ESCAPE '\\')"
            )
            repeat(5) { args.add(likePattern) }
        }

        if (collectionId != null) {
            where.append(" AND bc.collection_id = ?")
            args.add(collectionId)
        }

        if (!authorFilter.isNullOrBlank()) {
            where.append(" AND b.author = ?")
            args.add(authorFilter)
        }

        when (libraryFilter) {
            LibraryFilter.ALL, LibraryFilter.QUOTES -> Unit
            LibraryFilter.BOOKMARKED -> where.append(" AND COALESCE(u.is_bookmarked, 0) = 1")
            LibraryFilter.HISTORY -> where.append(" AND COALESCE(u.last_read_at, 0) > 0")
            LibraryFilter.READ -> where.append(" AND COALESCE(u.is_read, 0) = 1")
        }

        // 3. ORDER BY clauses (prioritize exact -> prefix -> phrase -> all-word -> any-word in title, then author/topic/content)
        val orderBy = when {
            ftsMatch != null -> {
                val lowerQuery = trimmedQuery.lowercase()
                val escaped = FtsQuerySanitizer.escapeLike(lowerQuery)
                val prefixPattern = "$escaped%"
                val containsPattern = "%$escaped%"
                val titleTokens = FtsQuerySanitizer.extractTokens(trimmedQuery).take(4)

                val rankCases = StringBuilder()
                rankCases.append("WHEN LOWER(b.title) = ? THEN 0 ")
                args.add(lowerQuery)

                rankCases.append("WHEN LOWER(b.title) LIKE ? ESCAPE '\\' THEN 1 ")
                args.add(prefixPattern)

                rankCases.append("WHEN LOWER(b.title) LIKE ? ESCAPE '\\' THEN 2 ")
                args.add(containsPattern)

                if (titleTokens.size > 1) {
                    val allTokensClause = titleTokens.joinToString(" AND ") { "LOWER(b.title) LIKE ? ESCAPE '\\'" }
                    rankCases.append("WHEN ($allTokensClause) THEN 3 ")
                    titleTokens.forEach { args.add("%${FtsQuerySanitizer.escapeLike(it)}%") }

                    val anyTokenClause = titleTokens.joinToString(" OR ") { "LOWER(b.title) LIKE ? ESCAPE '\\'" }
                    rankCases.append("WHEN ($anyTokenClause) THEN 4 ")
                    titleTokens.forEach { args.add("%${FtsQuerySanitizer.escapeLike(it)}%") }
                }

                rankCases.append("WHEN LOWER(b.author) LIKE ? ESCAPE '\\' THEN 5 ")
                args.add(containsPattern)

                rankCases.append("WHEN LOWER(b.categories) LIKE ? ESCAPE '\\' OR LOWER(b.primary_collection) LIKE ? ESCAPE '\\' THEN 6 ")
                args.add(containsPattern)
                args.add(containsPattern)

                rankCases.append("ELSE 7")

                "ORDER BY CASE $rankCases END ASC, fts.fts_score ASC, b.title COLLATE NOCASE ASC"
            }
            libraryFilter == LibraryFilter.HISTORY -> "ORDER BY COALESCE(u.last_read_at, 0) DESC, b.title COLLATE NOCASE ASC"
            else -> "ORDER BY b.title COLLATE NOCASE ASC"
        }

        val sql = """
            SELECT
                b.id AS id,
                b.slug AS slug,
                b.title AS title,
                b.author AS author,
                b.subtitle AS subtitle,
                b.primary_collection AS primary_collection,
                b.read_minutes AS read_minutes,
                b.word_count AS word_count,
                b.cover_palette AS cover_palette,
                COALESCE(u.is_bookmarked, 0) AS is_bookmarked,
                COALESCE(u.is_read, 0) AS is_read,
                COALESCE(u.last_read_at, 0) AS last_read_at,
                COALESCE(u.scroll_progress, 0.0) AS scroll_progress
            FROM books b
            $joins
            $where
            $orderBy
        """.trimIndent()

        return getPagedBooksRaw(SimpleSQLiteQuery(sql, args.toTypedArray()))
    }

    @Query(
        """
        SELECT
            b.id AS id,
            b.slug AS slug,
            b.title AS title,
            b.author AS author,
            b.subtitle AS subtitle,
            b.primary_collection AS primary_collection,
            b.categories AS categories,
            b.read_minutes AS read_minutes,
            b.word_count AS word_count,
            b.key_takeaways AS key_takeaways,
            b.content_md AS content_md,
            b.cover_palette AS cover_palette,
            COALESCE(u.is_bookmarked, 0) AS is_bookmarked,
            COALESCE(u.is_read, 0) AS is_read,
            COALESCE(u.last_read_at, 0) AS last_read_at,
            COALESCE(u.scroll_progress, 0.0) AS scroll_progress
        FROM books b
        LEFT JOIN user_book_state u ON u.book_id = b.id
        WHERE b.id = :bookId
        LIMIT 1
        """
    )
    fun observeBookDetail(bookId: Int): Flow<BookDetail?>

    @Query("SELECT * FROM collections ORDER BY name COLLATE NOCASE ASC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query(
        """
        SELECT author, COUNT(*) AS book_count
        FROM books
        WHERE (:query = '' OR author LIKE '%' || :query || '%')
        GROUP BY author
        ORDER BY book_count DESC, author COLLATE NOCASE ASC
        LIMIT 150
        """
    )
    fun observeAuthors(query: String): Flow<List<AuthorSummary>>

    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM books) AS total_books,
            (SELECT COUNT(*) FROM user_book_state WHERE is_bookmarked = 1) AS bookmarked_count,
            (SELECT COUNT(*) FROM user_book_state WHERE is_read = 1) AS read_count,
            (SELECT COUNT(*) FROM user_book_state WHERE last_read_at > 0) AS history_count,
            (SELECT COUNT(*) FROM quotes) AS quotes_count
        """
    )
    fun observeLibraryStats(): Flow<LibraryStats>

    @Query("SELECT id FROM books ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomBookId(): Int?

    @Query("SELECT id FROM books WHERE primary_collection = :collectionName ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomBookIdInCollection(collectionName: String): Int?

    @Query("SELECT * FROM user_book_state WHERE book_id = :bookId LIMIT 1")
    suspend fun getUserState(bookId: Int): UserBookStateEntity?

    @Query(
        """
        INSERT INTO user_book_state(book_id, is_bookmarked, is_read, last_read_at, scroll_progress)
        VALUES (:bookId, :isBookmarked, 0, 0, 0.0)
        ON CONFLICT(book_id) DO UPDATE SET is_bookmarked = :isBookmarked
        """
    )
    suspend fun setBookmarked(bookId: Int, isBookmarked: Boolean)

    @Query(
        """
        INSERT INTO user_book_state(book_id, is_bookmarked, is_read, last_read_at, scroll_progress)
        VALUES (:bookId, 0, :isRead, :timestamp, :progress)
        ON CONFLICT(book_id) DO UPDATE SET
            is_read = :isRead,
            last_read_at = CASE WHEN :timestamp > last_read_at THEN :timestamp ELSE last_read_at END,
            scroll_progress = CASE WHEN :isRead = 1 THEN 1.0 ELSE scroll_progress END
        """
    )
    suspend fun setReadStatus(bookId: Int, isRead: Boolean, timestamp: Long, progress: Float)

    @Query(
        """
        INSERT INTO user_book_state(book_id, is_bookmarked, is_read, last_read_at, scroll_progress)
        VALUES (:bookId, 0, 0, :timestamp, 0.0)
        ON CONFLICT(book_id) DO UPDATE SET
            last_read_at = :timestamp
        """
    )
    suspend fun touchLastReadAt(bookId: Int, timestamp: Long)

    @Query(
        """
        INSERT INTO user_book_state(book_id, is_bookmarked, is_read, last_read_at, scroll_progress)
        VALUES (:bookId, 0, 0, :timestamp, :progress)
        ON CONFLICT(book_id) DO UPDATE SET
            last_read_at = :timestamp,
            scroll_progress = :progress
        """
    )
    suspend fun updateReadingProgress(bookId: Int, timestamp: Long, progress: Float)

    @Query("SELECT * FROM reading_positions WHERE book_id = :bookId LIMIT 1")
    suspend fun getReadingPosition(bookId: Int): ReadingPositionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadingPosition(position: ReadingPositionEntity)

    @Query("SELECT * FROM quotes ORDER BY created_at DESC, id DESC")
    fun observeQuotes(): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes WHERE book_id = :bookId AND quote_text = :quoteText LIMIT 1")
    suspend fun findQuote(bookId: Int, quoteText: String): QuoteEntity?

    @Insert
    suspend fun insertQuote(quote: QuoteEntity): Long

    @Query("DELETE FROM quotes WHERE id = :quoteId")
    suspend fun deleteQuote(quoteId: Int)
}
