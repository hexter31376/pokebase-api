package com.pokebase.api.pokedex.pokemon.domain.values

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class PokemonDimensions(
    @field:Column(name = "height_meters")
    val heightMeters: Double? = null,
    @field:Column(name = "weight_kilograms")
    val weightKilograms: Double? = null,
) {
    init {
        require(heightMeters?.let { it.isFinite() && it >= 0 } ?: true) {
            "키는 유한한 음이 아닌 값이어야 합니다."
        }
        require(weightKilograms?.let { it.isFinite() && it >= 0 } ?: true) {
            "몸무게는 유한한 음이 아닌 값이어야 합니다."
        }
    }
}
