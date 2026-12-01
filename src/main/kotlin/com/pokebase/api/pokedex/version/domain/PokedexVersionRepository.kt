package com.pokebase.api.pokedex.version.domain

import java.util.UUID

interface PokedexVersionRepository {
    fun save(version: PokedexVersion): PokedexVersion
    fun findById(id: UUID): PokedexVersion?
    fun findByCode(code: String): PokedexVersion?

    // 진행 중인 트랜잭션이 끝날 때까지 버전을 배타적으로 잠근다. 없는 버전이면 null이다.
    fun lock(id: UUID): PokedexVersion?
}
