package com.pokebase.api.pokedex.pokemon.domain.values

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class NationalDexNumber(
    @field:Column(name = "national_dex_number", nullable = false) val value: Int,
) {
    init {
        require(value > 0) { "도감 번호는 양수여야 합니다." }
    }
}
