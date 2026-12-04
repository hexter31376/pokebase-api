package com.pokebase.api.pokedex.pokemon.domain

import java.util.UUID

interface PokemonEvolutionRepository {
    // 한 버전에서 포켓몬의 진화 전체를 바꾼다. 부모의 진화와 합성하지 않으며, 빈 목록이면 진화하지 않는다.
    fun save(definition: PokemonEvolutionDefinition): List<PokemonEvolution>

    // 요청 버전에 진화 정의가 없으면 부모를 따라가며 조회하고, 요청 버전에 없는 진화 대상은 제외한다.
    fun findFrom(pokemonKey: UUID, versionId: UUID): List<PokemonEvolution>
}
