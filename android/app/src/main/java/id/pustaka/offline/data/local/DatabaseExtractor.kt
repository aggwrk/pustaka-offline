package id.pustaka.offline.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * Extracts the pre-populated, gzip-compressed SQLite FTS5 database from
 * `assets/databases/books.db.gz` on first app launch using an atomic rename.
 */
object DatabaseExtractor {
    private const val ASSET_PATH = "databases/books.db.bin"
    private const val DB_NAME = "books.db"
    private const val PREFS_NAME = "pustaka_db_meta"
    private const val KEY_DB_VERSION = "extracted_db_version"
    private const val CURRENT_DB_VERSION = 1

    fun isReady(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val version = prefs.getInt(KEY_DB_VERSION, 0)
        val dbFile = context.getDatabasePath(DB_NAME)
        return version == CURRENT_DB_VERSION && dbFile.exists() && dbFile.length() > 1_000_000L
    }

    suspend fun ensureExtracted(
        context: Context,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(DB_NAME)
        if (isReady(context)) {
            onProgress(1f)
            return@withContext dbFile
        }

        dbFile.parentFile?.mkdirs()
        val tmpFile = File(dbFile.parentFile, "$DB_NAME.tmp")
        if (tmpFile.exists()) tmpFile.delete()
        if (dbFile.exists()) dbFile.delete()
        File(dbFile.parentFile, "$DB_NAME-wal").delete()
        File(dbFile.parentFile, "$DB_NAME-shm").delete()
        File(dbFile.parentFile, "$DB_NAME-journal").delete()

        val assetManager = context.assets
        val compressedSize = runCatching {
            assetManager.openFd(ASSET_PATH).use { it.length }
        }.getOrDefault(88_123_581L)

        // Approximate uncompressed size (~199 MB) for smooth progress feedback
        val estimatedOutBytes = (compressedSize * 2.37).toLong().coerceAtLeast(1L)
        var bytesWritten = 0L

        assetManager.open(ASSET_PATH).use { rawIn ->
            GZIPInputStream(rawIn, 64 * 1024).use { gzIn ->
                tmpFile.outputStream().buffered(64 * 1024).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = gzIn.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        bytesWritten += read
                        onProgress((bytesWritten.toFloat() / estimatedOutBytes).coerceIn(0f, 0.98f))
                    }
                    out.flush()
                }
            }
        }

        if (!tmpFile.renameTo(dbFile)) {
            tmpFile.copyTo(dbFile, overwrite = true)
            tmpFile.delete()
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DB_VERSION, CURRENT_DB_VERSION)
            .apply()

        onProgress(1f)
        dbFile
    }
}
