package com.mrboora.plate

import com.mrboora.plate.data.Spelling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Words spelled more than one way find each other (Design 1.2 audit, Dec 15). */
class SpellingTwinsTest {
    private val groups = Spelling.parseTwins(File("src/main/assets/spelling_twins.txt").readLines())

    @Test
    fun daalFindsDal() {
        val v = Spelling.twins("daal makhani", groups)
        assertEquals("daal makhani", v.first())
        assertTrue("dal makhani" in v)
    }

    @Test
    fun wholeWordsOnly() {
        // "dal" inside "sandal" isn't a dal.
        assertEquals(listOf("sandal"), Spelling.twins("sandal", groups))
        assertTrue("roti" in Spelling.twins("chapati", groups))
        assertTrue("aloo sabji" in Spelling.twins("aloo sabzi", groups))
    }
}
