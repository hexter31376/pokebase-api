package com.pokebase.api.pokedex.pokemon.domain

import java.util.UUID

// 한 버전의 포켓몬에 속한 관계
interface PokemonRelation {
    val pokemonId: UUID

    // 저장 직후에도 다시 조회하지 않고 포켓몬을 읽을 수 있게 연결한다.
    fun attachTo(pokemon: Pokemon)
}
