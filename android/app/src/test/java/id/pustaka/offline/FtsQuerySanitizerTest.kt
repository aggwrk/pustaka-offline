package id.pustaka.offline.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FtsQuerySanitizerTest {
    @Test
    fun `empty or punctuation only returns null`() {
        assertNull(FtsQuerySanitizer.toMatchExpression("   "))
        assertNull(FtsQuerySanitizer.toMatchExpression("--- *** ()"))
    }

    @Test
    fun `converts multi word query to safe prefix tokens`() {
        assertEquals("atomic* habits*", FtsQuerySanitizer.toMatchExpression("Atomic Habits"))
        assertEquals("1* 2* 3* magic*", FtsQuerySanitizer.toMatchExpression("1-2-3 Magic!"))
    }

    @Test
    fun `strips reserved fts5 operators`() {
        assertEquals("kerja* cerdas*", FtsQuerySanitizer.toMatchExpression("kerja AND cerdas OR NOT"))
    }

    @Test
    fun `escapes sql like wildcards`() {
        assertEquals("100\\%\\_test\\\\x", FtsQuerySanitizer.escapeLike("100%_test\\x"))
    }
}
