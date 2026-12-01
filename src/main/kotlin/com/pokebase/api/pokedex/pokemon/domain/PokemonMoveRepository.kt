package com.pokebase.api.pokedex.pokemon.domain

import java.util.UUID

interface PokemonMoveRepository {
    // 요청 버전에서 조회되는 포켓몬의 습득 정보를 반환하고, 요청 버전에 없는 기술은 제외한다.
    fun findInVersion(pokemonKey: UUID, versionId: UUID): List<PokemonMove>
}
