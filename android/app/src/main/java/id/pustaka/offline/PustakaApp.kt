package id.pustaka.offline

import android.app.Application
import id.pustaka.offline.data.local.DatabaseExtractor
import id.pustaka.offline.data.local.PustakaDatabase
import id.pustaka.offline.data.local.ReaderPreferences
import id.pustaka.offline.data.repository.BookRepository

class PustakaApp : Application() {
    val readerPreferences: ReaderPreferences by lazy {
        ReaderPreferences(this)
    }

    @Volatile
    private var repository: BookRepository? = null

    suspend fun getOrInitRepository(onProgress: (Float) -> Unit = {}): BookRepository {
        repository?.let {
            onProgress(1f)
            return it
        }
        val dbFile = DatabaseExtractor.ensureExtracted(this, onProgress)
        return repository ?: synchronized(this) {
            repository ?: BookRepository(
                PustakaDatabase.getInstance(this, dbFile).bookDao()
            ).also { repository = it }
        }
    }
}
