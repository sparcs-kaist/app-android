package org.sparcs.soap.friendsTests

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.sparcs.soap.app.features.friends.components.avatarPaletteIndex
import org.sparcs.soap.app.features.friends.components.avatarPalettes
import org.sparcs.soap.app.features.friends.components.initials

class InitialsAvatarTest {
    @Test fun `there are sixteen two-colour gradients, as on iOS`() {
        assertEquals(16, avatarPalettes.size)
        assertTrue(avatarPalettes.all { it.size == 2 })
    }

    @Test fun `a name picks the same gradient as on iOS`() {
        // iOS sums the name's unicode scalars, modulo the sixteen palettes.
        assertEquals(7, avatarPaletteIndex("Sujin Park"))
        assertEquals(12, avatarPaletteIndex("김수진"))
        assertEquals(13, avatarPaletteIndex("혁원 권"))
        assertEquals(1, avatarPaletteIndex("Minho Lee"))
        assertEquals(0, avatarPaletteIndex(""))
    }

    @Test fun `initials follow the iOS rules`() {
        assertEquals("수진", initials("김수진"))
        assertEquals("ML", initials("Minho Lee"))
        assertEquals("H", initials("Haeun"))
        assertEquals("?", initials("  "))
    }
}
