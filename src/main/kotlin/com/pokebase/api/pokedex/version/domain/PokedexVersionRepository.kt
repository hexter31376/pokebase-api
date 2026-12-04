package com.pokebase.api.pokedex.version.domain

/** 도감 버전을 코드나 ID로 조회하고 저장하며, 변경 중인 버전을 잠그는 기능을 제공한다. */
interface PokedexVersionRepository {
    /** 새 버전을 저장하거나 기존 버전의 표시 이름을 갱신한다. 코드와 부모 연결은 저장 후 변경할 수 없다. */
    fun save(pokedexVersion: PokedexVersion): PokedexVersion

    /** ID에 해당하는 버전을 조회한다. 없으면 [null]을 반환한다. */
    fun findByPokedexVersionId(pokedexVersionId: Long): PokedexVersion?

    /** 고유 코드에 해당하는 버전을 조회한다. 없으면 [null]을 반환한다. */
    fun findByPokedexVersionCode(pokedexVersionCode: String): PokedexVersion?

    /**
     * 현재 트랜잭션이 끝날 때까지 버전을 배타적으로 잠근다.
     * 호출자는 이미 트랜잭션을 시작해야 하며, 버전이 없으면 [null]을 반환한다.
     */
    fun lock(pokedexVersionId: Long): PokedexVersion?
}
