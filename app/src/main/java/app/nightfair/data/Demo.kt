package app.nightfair.data

/** Sample progress for screenshots (-Pdemo): a few weeks into the road, in the third town. */
object Demo {
    suspend fun seed(store: Store) {
        store.update { p ->
            if (p.greeted) return@update p
            fun run(n: Int, seed: Int) = (1..n).joinToString("") { k -> "${listOf(3, 3, 2, 3, 1, 3, 2, 3)[(k + seed) % 8]}" }
            Book.freshWishes(p.copy(
                greeted = true, town = 4, tickets = 146, sweets = 38,
                stars = mapOf("caramel" to run(44, 0), "gallery" to run(37, 1), "balloons" to run(29, 2), "mirrors" to run(18, 3), "wagons" to run(24, 4), "garlands" to run(16, 5), "flags" to run(6, 6)),
                pets = mapOf(10 to PetState(3, 30), 0 to PetState(2, 50), 4 to PetState(1, 14), 2 to PetState(3, 20), 3 to PetState(2, 8)),
                helpers = mapOf("caramel" to 0, "gallery" to 2, "balloons" to 4, "mirrors" to 10, "wagons" to 3, "garlands" to 2, "flags" to 0),
                days = (0L..5L).map { today() - it }, last = "garlands",
            ))
        }
    }
}
