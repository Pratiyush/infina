package dev.infinna

import android.view.KeyEvent.*
import org.junit.Assert.*
import org.junit.Test

class KeysTest {
    @Test fun appShortcuts() {
        assertEquals(Action.NewTab, shortcut(KEYCODE_T, true, true, false))
        assertEquals(Action.Copy, shortcut(KEYCODE_C, true, true, false))
        assertEquals(Action.NextTab, shortcut(KEYCODE_TAB, true, false, false))
        assertEquals(Action.PreviousTab, shortcut(KEYCODE_TAB, true, true, false))
    }

    @Test fun shellKeysAreNeverTaken() {
        for (k in listOf(KEYCODE_C, KEYCODE_V, KEYCODE_W, KEYCODE_T, KEYCODE_0)) assertNull(shortcut(k, true, false, false))
        assertNull(shortcut(KEYCODE_TAB, false, false, false))
        assertNull(shortcut(KEYCODE_SPACE, true, false, false)) // tmux prefix
        assertNull(shortcut(KEYCODE_1, false, false, true))     // tmux windows
        assertNull(shortcut(KEYCODE_C, true, true, true))
    }

    @Test fun stickyModifierCycle() {
        assertEquals(Sticky.Once, Sticky.Off.tapped())
        assertEquals(Sticky.Off, Sticky.Once.used())
        assertEquals(Sticky.Locked, Sticky.Once.tapped())
        assertEquals(Sticky.Locked, Sticky.Locked.used())
        assertEquals(Sticky.Off, Sticky.Locked.tapped())
    }

    @Test fun fontSizeStaysReadable() {
        assertEquals(8, FontSize.clamp(1)); assertEquals(32, FontSize.clamp(99))
        assertNull(FontSize.pinch(14, 1.05f))
        assertEquals(15, FontSize.pinch(14, 1.2f)); assertEquals(8, FontSize.pinch(8, 0.5f))
    }
}
