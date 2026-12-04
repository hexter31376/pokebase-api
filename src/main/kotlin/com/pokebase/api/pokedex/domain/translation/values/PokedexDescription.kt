package com.pokebase.api.pokedex.domain.translation.values

import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules

data class PokedexDescription(val value: String) {
    init {
        PokedexTranslationRules.validateDescription(value)
    }
}
