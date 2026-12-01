package com.pokebase.api.pokedex.pokemon.domain

import java.util.UUID

interface EvolutionRepository {
    // 한 버전에 진화를 하나라도 정의하면 부모의 진화를 합성하지 않으므로, 달라진 포켓몬의 진화 전체를 저장한다.
    fun save(evolution: Evolution): Evolution

    // 요청 버전의 진화가 없으면 부모를 따라가며 조회하고, 요청 버전에 없는 진화 대상은 제외한다.
    fun findFrom(pokemonKey: UUID, versionId: UUID): List<Evolution>
}
