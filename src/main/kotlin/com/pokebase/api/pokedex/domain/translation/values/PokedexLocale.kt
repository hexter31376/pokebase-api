package com.pokebase.api.pokedex.domain.translation.values

import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules

data class PokedexLocale(val value: String) {
    init {
        PokedexTranslationRules.validateLocale(value)
    }
}
