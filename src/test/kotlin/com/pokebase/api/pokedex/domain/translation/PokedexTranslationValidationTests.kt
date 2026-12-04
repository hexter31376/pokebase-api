package com.pokebase.api.pokedex.domain.translation

import kotlin.test.Test
import kotlin.test.assertFailsWith

class PokedexTranslationValidationTests {
    @Test
    fun `accepts supported languages and rejects unsupported languages`() {
        listOf("en", "ko", "ja").forEach(PokedexTranslationRules::validateTranslationLocaleCode)
        assertFailsWith<IllegalArgumentException> { PokedexTranslationRules.validateTranslationLocaleCode("fr") }
    }

    @Test
    fun `requires a nonblank translated name`() {
        PokedexTranslationRules.validateTranslatedName("Fire")
        assertFailsWith<IllegalArgumentException> { PokedexTranslationRules.validateTranslatedName(" ") }
    }

    @Test
    fun `description may be empty but not whitespace only`() {
        PokedexTranslationRules.validateTranslatedDescription("Hot")
        PokedexTranslationRules.validateTranslatedDescription("")
        assertFailsWith<IllegalArgumentException> { PokedexTranslationRules.validateTranslatedDescription(" \t") }
    }
}
