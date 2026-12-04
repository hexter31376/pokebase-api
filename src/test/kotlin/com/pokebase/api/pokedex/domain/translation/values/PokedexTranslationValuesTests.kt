package com.pokebase.api.pokedex.domain.translation.values

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PokedexTranslationValuesTests {
    @Test
    fun `copying a locale cannot bypass supported language validation`() {
        val locale = PokedexLocale("en")

        assertFailsWith<IllegalArgumentException> { locale.copy(value = "fr") }
        assertEquals("en", locale.value)
    }

    @Test
    fun `copying a name cannot create a blank name or change the original`() {
        val name = PokedexName("Fire")

        assertFailsWith<IllegalArgumentException> { name.copy(value = " ") }
        assertEquals("Flame", name.copy(value = "Flame").value)
        assertEquals("Fire", name.value)
    }

    @Test
    fun `description can be cleared without mutating the original`() {
        val description = PokedexDescription("Hot")

        assertEquals("", description.copy(value = "").value)
        assertFailsWith<IllegalArgumentException> { description.copy(value = " \t") }
        assertEquals("Hot", description.value)
    }
}
