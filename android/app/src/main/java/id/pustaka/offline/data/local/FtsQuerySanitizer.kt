package id.pustaka.offline.data.local

/**
 * Sanitizes raw user search text into a safe SQLite FTS5 MATCH expression.
 * Uses prefix matching (`token*`) with implicit AND across tokens while stripping
 * FTS5 syntax characters so arbitrary punctuation never throws SQLiteException.
 */
object FtsQuerySanitizer {
    private val TOKEN_REGEX = Regex("[\\p{L}\\p{N}]+")
    private val RESERVED_OPERATORS = setOf("AND", "OR", "NOT", "NEAR")

    fun extractTokens(rawQuery: String): List<String> {
        return TOKEN_REGEX.findAll(rawQuery.trim())
            .map { it.value.lowercase() }
            .filter { it.isNotEmpty() && it.uppercase() !in RESERVED_OPERATORS }
            .distinct()
            .take(8)
            .toList()
    }

    fun toMatchExpression(rawQuery: String): String? {
        val tokens = extractTokens(rawQuery)
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { token -> "$token*" }
    }

    /** Escapes SQL LIKE wildcards (`\`, `%`, `_`) for safe literal substring matching. */
    fun escapeLike(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
    }
}
