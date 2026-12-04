package com.pokebase.api.pokedex.move.domain

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFailsWith

class PokedexMoveDomainTests {
    @Test
    fun `accepts boundary values`() {
        move(power = 1, accuracy = 0, pp = 1, priority = -7)
        move(accuracy = 100, priority = 7)
    }

    @Test
    fun `rejects values outside their range`() {
        assertFailsWith<IllegalArgumentException> { move(power = 0) }
        assertFailsWith<IllegalArgumentException> { move(accuracy = -1) }
        assertFailsWith<IllegalArgumentException> { move(accuracy = 101) }
        assertFailsWith<IllegalArgumentException> { move(pp = 0) }
        assertFailsWith<IllegalArgumentException> { move(priority = -8) }
        assertFailsWith<IllegalArgumentException> { move(priority = 8) }
    }

    private fun move(power: Int? = null, accuracy: Int? = null, pp: Int? = null, priority: Int = 0) = PokedexMove(
        moveKey = UUID.randomUUID(),
        versionId = UUID.randomUUID(),
        translations = listOf(PokedexMoveTranslation("en", "Tackle")),
        typeKey = UUID.randomUUID(),
        category = PokedexMove.Category.PHYSICAL,
        power = power,
        accuracy = accuracy,
        pp = pp,
        priority = priority,
    )
}
