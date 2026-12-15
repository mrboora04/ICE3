package com.mrboora.plate

import com.mrboora.plate.data.Premium
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The premium switch shows only in test builds; public builds (from main) never offer it. */
class PremiumTest {
    @Test
    fun switchOnlyInTestBuilds() {
        assertTrue(Premium.testBuild("testing"))
        assertFalse(Premium.testBuild("main"))
    }
}
