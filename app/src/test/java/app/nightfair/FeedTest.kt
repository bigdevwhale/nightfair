package app.nightfair

import app.nightfair.data.Book
import app.nightfair.data.PetState
import app.nightfair.data.Profile
import org.junit.Assert.assertEquals
import org.junit.Test

/** A pet with every spark lit can still be fed: the treat goes into friendship (#2). */
class FeedTest {
    @Test fun fullPetStillGetsFriendship() {
        val p = Profile(sweets = 50, pets = mapOf(10 to PetState(charges = 3)))
        val q = Book.feed(p, 10)!!
        assertEquals(45, q.sweets)
        assertEquals(3, q.pets[10]!!.charges)
        assertEquals(3, q.pets[10]!!.xp)
    }
}
