package com.adil.almanac

import com.adil.almanac.ui.siteOf
import com.adil.almanac.ui.sizeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ModelWordsTest {
    @Test
    fun sizesAreShort() {
        assertEquals("487 MB", sizeOf(486_539_264))
        assertEquals("2.5 GB", sizeOf(2_481_831_936))
        assertEquals("0.9", sizeOf(943_000_000, like = 2_481_831_936))
        assertEquals("0", sizeOf(0, like = 486_539_264))
    }

    @Test
    fun theSiteIsNamedWithoutTheRest() {
        assertEquals("bbc.com", siteOf("https://www.bbc.com/news/articles/x?a=1"))
        assertEquals("epoch.ai", siteOf("https://epoch.ai"))
        assertEquals("a.org", siteOf("http://a.org?x=/y"))
    }

    /** Compose shows "%%" as it is, unlike Android's own texts. */
    @Test
    fun noTextHasTwoPercentSigns() {
        assertFalse("%%" in java.io.File("src/commonMain/composeResources/values/strings.xml").readText())
    }
}
