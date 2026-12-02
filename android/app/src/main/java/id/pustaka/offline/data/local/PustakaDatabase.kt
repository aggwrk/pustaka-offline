package id.pustaka.offline.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import id.pustaka.offline.data.local.dao.BookDao
import id.pustaka.offline.data.local.entity.BookCollectionCrossRef
import id.pustaka.offline.data.local.entity.BookEntity
import id.pustaka.offline.data.local.entity.CollectionEntity
import id.pustaka.offline.data.local.entity.QuoteEntity
import id.pustaka.offline.data.local.entity.ReadingPositionEntity
import id.pustaka.offline.data.local.entity.UserBookStateEntity
import kotlinx.coroutines.Dispatchers
import java.io.File

@Database(
    entities = [
        CollectionEntity::class,
        BookEntity::class,
        BookCollectionCrossRef::class,
        UserBookStateEntity::class,
        ReadingPositionEntity::class,
        QuoteEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class PustakaDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        @Volatile
        private var instance: PustakaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reading_positions` (`book_id` INTEGER NOT NULL, `item_index` INTEGER NOT NULL, `item_offset` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`book_id`), FOREIGN KEY(`book_id`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `quotes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `book_id` INTEGER NOT NULL, `book_title` TEXT NOT NULL, `book_author` TEXT NOT NULL, `quote_text` TEXT NOT NULL, `created_at` INTEGER NOT NULL, FOREIGN KEY(`book_id`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS `idx_quotes_book_id` ON `quotes` (`book_id`)"
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS `idx_quotes_created_at` ON `quotes` (`created_at`)"
                )
            }
        }

        fun getInstance(context: Context, @Suppress("UNUSED_PARAMETER") extractedDbFile: File): PustakaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PustakaDatabase::class.java,
                    "books.db"
                )
                    .setDriver(BundledSQLiteDriver())
                    .setQueryCoroutineContext(Dispatchers.IO)
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
