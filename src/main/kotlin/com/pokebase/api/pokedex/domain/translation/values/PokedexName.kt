package com.pokebase.api.pokedex.domain.translation.values

import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules

data class PokedexName(val value: String) {
    init {
        PokedexTranslationRules.validateName(value)
    }
}
