package id.pustaka.offline.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "collections",
    indices = [
        Index(value = ["slug"], unique = true, name = "idx_collections_slug"),
        Index(value = ["name"], name = "idx_collections_name")
    ]
)
data class CollectionEntity(
    @PrimaryKey val id: Int,
    val slug: String,
    val name: String,
    @ColumnInfo(name = "book_count") val bookCount: Int
)

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["slug"], unique = true, name = "idx_books_slug"),
        Index(value = ["title"], name = "idx_books_title"),
        Index(value = ["author"], name = "idx_books_author"),
        Index(value = ["primary_collection"], name = "idx_books_collection")
    ]
)
data class BookEntity(
    @PrimaryKey val id: Int,
    val slug: String,
    val title: String,
    val author: String,
    val subtitle: String,
    @ColumnInfo(name = "primary_collection") val primaryCollection: String,
    val categories: String,
    @ColumnInfo(name = "read_minutes") val readMinutes: Int,
    @ColumnInfo(name = "word_count") val wordCount: Int,
    @ColumnInfo(name = "published_at") val publishedAt: String,
    @ColumnInfo(name = "key_takeaways") val keyTakeaways: String,
    @ColumnInfo(name = "content_md") val contentMd: String,
    @ColumnInfo(name = "cover_palette") val coverPalette: Int
)

@Entity(
    tableName = "book_collections",
    primaryKeys = ["book_id", "collection_id"],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collection_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["collection_id"], name = "idx_book_collections_collection_id")
    ]
)
data class BookCollectionCrossRef(
    @ColumnInfo(name = "book_id") val bookId: Int,
    @ColumnInfo(name = "collection_id") val collectionId: Int
)

@Entity(
    tableName = "user_book_state",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["is_bookmarked"], name = "idx_user_state_bookmarked"),
        Index(value = ["is_read"], name = "idx_user_state_read"),
        Index(value = ["last_read_at"], name = "idx_user_state_last_read")
    ]
)
data class UserBookStateEntity(
    @PrimaryKey @ColumnInfo(name = "book_id") val bookId: Int,
    @ColumnInfo(name = "is_bookmarked") val isBookmarked: Boolean = false,
    @ColumnInfo(name = "is_read") val isRead: Boolean = false,
    @ColumnInfo(name = "last_read_at") val lastReadAt: Long = 0L,
    @ColumnInfo(name = "scroll_progress") val scrollProgress: Float = 0f
)

@Entity(
    tableName = "reading_positions",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReadingPositionEntity(
    @PrimaryKey @ColumnInfo(name = "book_id") val bookId: Int,
    @ColumnInfo(name = "item_index") val itemIndex: Int = 0,
    @ColumnInfo(name = "item_offset") val itemOffset: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0L
)

@Entity(
    tableName = "quotes",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["book_id"], name = "idx_quotes_book_id"),
        Index(value = ["created_at"], name = "idx_quotes_created_at")
    ]
)
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "book_id") val bookId: Int,
    @ColumnInfo(name = "book_title") val bookTitle: String,
    @ColumnInfo(name = "book_author") val bookAuthor: String,
    @ColumnInfo(name = "quote_text") val quoteText: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)
