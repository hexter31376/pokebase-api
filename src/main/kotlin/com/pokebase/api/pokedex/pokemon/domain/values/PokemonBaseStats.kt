package com.pokebase.api.pokedex.pokemon.domain.values

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class PokemonBaseStats(
    @field:Column(name = "base_hp", nullable = false) val hp: Int,
    @field:Column(name = "base_attack", nullable = false) val attack: Int,
    @field:Column(name = "base_defense", nullable = false) val defense: Int,
    @field:Column(name = "base_special_attack", nullable = false) val specialAttack: Int,
    @field:Column(name = "base_special_defense", nullable = false) val specialDefense: Int,
    @field:Column(name = "base_speed", nullable = false) val speed: Int,
) {

    init {
        require(listOf(hp, attack, defense, specialAttack, specialDefense, speed).all { it > 0 }) {
            "종족값은 양수여야 합니다."
        }
    }
}
