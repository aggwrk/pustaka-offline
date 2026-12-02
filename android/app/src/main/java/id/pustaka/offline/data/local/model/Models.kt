package id.pustaka.offline.data.local.model

import androidx.room.ColumnInfo

/**
 * Lightweight list projection: intentionally excludes `content_md` and `key_takeaways`
 * so Paging 3 keeps memory usage minimal across 7,000+ books.
 */
data class BookListItem(
    val id: Int,
    val slug: String,
    val title: String,
    val author: String,
    val subtitle: String,
    @ColumnInfo(name = "primary_collection") val primaryCollection: String,
    @ColumnInfo(name = "read_minutes") val readMinutes: Int,
    @ColumnInfo(name = "word_count") val wordCount: Int,
    @ColumnInfo(name = "cover_palette") val coverPalette: Int,
    @ColumnInfo(name = "is_bookmarked") val isBookmarked: Boolean,
    @ColumnInfo(name = "is_read") val isRead: Boolean,
    @ColumnInfo(name = "last_read_at") val lastReadAt: Long,
    @ColumnInfo(name = "scroll_progress") val scrollProgress: Float
)

/**
 * Full book summary loaded lazily only when the user opens the Reader View.
 */
data class BookDetail(
    val id: Int,
    val slug: String,
    val title: String,
    val author: String,
    val subtitle: String,
    @ColumnInfo(name = "primary_collection") val primaryCollection: String,
    val categories: String,
    @ColumnInfo(name = "read_minutes") val readMinutes: Int,
    @ColumnInfo(name = "word_count") val wordCount: Int,
    @ColumnInfo(name = "key_takeaways") val keyTakeaways: String,
    @ColumnInfo(name = "content_md") val contentMd: String,
    @ColumnInfo(name = "cover_palette") val coverPalette: Int,
    @ColumnInfo(name = "is_bookmarked") val isBookmarked: Boolean,
    @ColumnInfo(name = "is_read") val isRead: Boolean,
    @ColumnInfo(name = "last_read_at") val lastReadAt: Long,
    @ColumnInfo(name = "scroll_progress") val scrollProgress: Float
)

data class AuthorSummary(
    val author: String,
    @ColumnInfo(name = "book_count") val bookCount: Int
)

data class LibraryStats(
    @ColumnInfo(name = "total_books") val totalBooks: Int,
    @ColumnInfo(name = "bookmarked_count") val bookmarkedCount: Int,
    @ColumnInfo(name = "read_count") val readCount: Int,
    @ColumnInfo(name = "history_count") val historyCount: Int,
    @ColumnInfo(name = "quotes_count") val quotesCount: Int = 0
)

enum class LibraryFilter {
    ALL,
    BOOKMARKED,
    HISTORY,
    READ,
    QUOTES
}

enum class ReaderTheme(val label: String) {
    LIGHT("Cerah"),
    SEPIA("Sepia"),
    DARK("Gelap")
}

enum class ReaderFont(val label: String) {
    SERIF("Serif"),
    SANS("Sans")
}

data class ReaderPrefs(
    val fontSizeSp: Float = 17f,
    val theme: ReaderTheme = ReaderTheme.SEPIA,
    val font: ReaderFont = ReaderFont.SERIF
)
