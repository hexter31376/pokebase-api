package com.pokebase.api.pokedex.pokemon.domain

import java.util.UUID

// 한 버전에서 포켓몬의 진화 전체를 정의한다. 진화가 없으면 빈 목록을 사용한다.
class PokemonEvolutionDefinition(
    val fromPokemonKey: UUID,
    val versionId: UUID,
    evolutions: List<PokemonEvolution>,
) {
    val evolutions: List<PokemonEvolution> = evolutions.toList()

    init {
        require(evolutions.all { it.fromPokemonKey == fromPokemonKey && it.versionId == versionId }) {
            "다른 포켓몬이나 버전의 진화를 함께 저장할 수 없습니다."
        }
        require(evolutions.distinctBy { it.id }.size == evolutions.size) {
            "서로 다른 진화가 같은 식별자를 사용할 수 없습니다."
        }
        require(evolutions.indices.none { i -> evolutions.drop(i + 1).any(evolutions[i]::hasSameContentAs) }) {
            "같은 조건의 진화는 중복될 수 없습니다."
        }
    }
}
