package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.pokedex.version.domain.RosterResult
import java.util.UUID

interface PokemonRepository {
    // 해당 버전에서 달라진 항목과 그 관계 전체를 저장한다. 변경 여부는 호출자가 판단한다.
    fun save(definition: PokemonDefinition): Pokemon

    fun findById(id: UUID): Pokemon?

    // 요청 버전의 정보가 없으면 부모를 따라가며 조회하고, 없음으로 표시된 버전에서 멈춘다.
    fun findInVersion(pokemonKey: UUID, versionId: UUID): Pokemon?

    // 해당 버전과 이를 상속하는 버전에 포켓몬이 없음을 표시한다. 하위 버전에서 다시 정의할 수 있다.
    fun markAbsent(pokemonKey: UUID, versionId: UUID)

    fun clearAbsence(pokemonKey: UUID, versionId: UUID)

    // 해당 버전에 존재하는 전체 목록을 받아, 상속되지만 목록에 없는 항목을 없음으로 표시한다.
    // 빈 목록이면 상속되는 항목 전체가 없음이 된다. 부모에 항목이 추가되면 다시 적용해야 한다.
    fun applyRoster(pokemonKeys: Set<UUID>, versionId: UUID): RosterResult
}
