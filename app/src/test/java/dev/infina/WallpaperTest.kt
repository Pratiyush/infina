package dev.infina

import org.junit.Assert.*
import org.junit.Test

class WallpaperTest {
    private fun c(rgb: Int) = 0xFF000000.toInt() or rgb
    @Test fun darkAndLightPictures() {
        assertFalse(isLight(intArrayOf(c(0x000000)))); assertTrue(isLight(intArrayOf(c(0xFFFFFF)))); assertFalse(isLight(intArrayOf()))
        assertFalse("night sky with a few stars", isLight(IntArray(100) { if (it < 5) c(0xFFFFFF) else c(0x101530) }))
        assertTrue("bright sky", isLight(IntArray(100) { c(0x9CC8F0) }))
    }
    @Test fun onlyTheShownPartCounts() {
        assertArrayEquals(intArrayOf(0, 0, 100, 200), shownPart(100, 200, 400, 800))
        assertArrayEquals("wide picture, tall screen", intArrayOf(75, 0, 50, 100), shownPart(200, 100, 400, 800))
        assertArrayEquals("tall picture, wide screen", intArrayOf(0, 75, 100, 50), shownPart(100, 200, 800, 400))
    }
}
