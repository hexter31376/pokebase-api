package com.pokebase.api.pokedex.pokemon.domain

import java.util.UUID

interface PokemonAbilitySlotRepository {
    // 요청 버전에서 조회되는 포켓몬의 특성 슬롯을 슬롯 순서로 반환하고, 요청 버전에 없는 특성은 제외한다. 포켓몬이 없으면 비어 있다.
    fun findInVersion(pokemonKey: UUID, versionId: UUID): List<PokemonAbilitySlot>
}
