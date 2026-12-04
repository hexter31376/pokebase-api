package com.pokebase.api.pokedex.version.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PokedexVersionTests {
    @Test
    fun `accepts generation numbers and lowercase codes`() {
        for (pokedexVersionCode in listOf("1", "4", "10", "champions", "champions-2", "gen4-pt", "0-beta", "a".repeat(50))) {
            assertEquals(
                pokedexVersionCode,
                PokedexVersion(pokedexVersionCode, "버전").pokedexVersionCode,
            )
        }
    }

    @Test
    fun `rejects malformed codes`() {
        val malformed = listOf(
            "", " ", "4세대", "Champions", "gen 4", " 4", "4\n", "-4", "4-", "champions--2", "champions_2",
            "0", "04", "-1", "４", "a".repeat(51),
        )
        for (malformedPokedexVersionCode in malformed) {
            assertFailsWith<IllegalArgumentException>(malformedPokedexVersionCode) {
                PokedexVersion(malformedPokedexVersionCode, "버전")
            }
        }
    }

    @Test
    fun `renames only to a non-blank name`() {
        val pokedexVersion = PokedexVersion("4", "4세대")

        pokedexVersion.renameDisplayName("DP")

        assertEquals("DP", pokedexVersion.pokedexVersionDisplayName)
        assertFailsWith<IllegalArgumentException> { pokedexVersion.renameDisplayName(" ") }
        assertEquals("DP", pokedexVersion.pokedexVersionDisplayName)
    }
}
