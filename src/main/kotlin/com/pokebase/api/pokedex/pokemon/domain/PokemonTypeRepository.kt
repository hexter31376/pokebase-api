package com.pokebase.api.pokedex.pokemon.domain

import java.util.UUID

interface PokemonTypeRepository {
    // 요청 버전에서 조회되는 포켓몬의 타입을 슬롯 순서로 반환하고, 요청 버전에 없는 타입은 제외한다. 포켓몬이 없으면 비어 있다.
    fun findInVersion(pokemonKey: UUID, versionId: UUID): List<PokemonType>
}
