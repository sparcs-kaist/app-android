package org.sparcs.soap.friendsTests

import org.junit.Assert.assertEquals
import org.junit.Test
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.features.friends.matching

class FriendSearchTest {
    private val friends = listOf("Sujin Park", "Minho Lee", "José Álvarez", "혁원 권", "SEO INSEONG")
        .mapIndexed { index, name -> Friend(index, name, isFavorite = false, hasScheduleNow = false) }

    private fun names(query: String) = friends.matching(query).map { it.name }

    @Test fun `a blank query keeps everyone`() {
        assertEquals(friends, friends.matching(""))
        assertEquals(friends, friends.matching("   "))
    }

    @Test fun `names match anywhere, ignoring case`() {
        assertEquals(listOf("Sujin Park"), names("park"))
        assertEquals(listOf("SEO INSEONG"), names("inseong"))
        assertEquals(listOf("Minho Lee", "José Álvarez", "SEO INSEONG"), names("e"))
    }

    @Test fun `accents are ignored on either side`() {
        assertEquals(listOf("José Álvarez"), names("jose alvarez"))
        assertEquals(listOf("José Álvarez"), names("ÁLV"))
    }

    @Test fun `hangul matches whole and half-typed syllables`() {
        assertEquals(listOf("혁원 권"), names("혁원"))
        assertEquals(listOf("혁원 권"), names(" 권 "))
        // Still typing 혁: ㅎ + ㅕ so far.
        assertEquals(listOf("혁원 권"), names("혀"))
    }

    @Test fun `no match is empty`() {
        assertEquals(emptyList<String>(), names("zzz"))
    }
}
