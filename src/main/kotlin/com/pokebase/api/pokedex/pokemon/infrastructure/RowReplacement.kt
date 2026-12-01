package com.pokebase.api.pokedex.pokemon.infrastructure

import jakarta.persistence.EntityManager

// 한 소유자의 행 전체를 원하는 목록으로 바꾼다. 내용이 같은 행은 그대로 둔다.
internal inline fun <reified T : Any> EntityManager.replaceRows(
    existing: List<T>,
    desired: List<T>,
    isSame: (T, T) -> Boolean,
    beforeAdd: (T) -> Unit = {},
) {
    val added = desired.filter { candidate -> existing.none { isSame(it, candidate) } }
    existing
        .filter { stored -> desired.none { isSame(it, stored) } }
        .forEach(::remove)
    // JPA는 삭제보다 추가를 먼저 실행하므로, 값이 겹치지 않도록 삭제를 먼저 반영한다.
    flush()
    requireUnusedIds(T::class.java, added)
    // 새 행임을 확인했으므로, 행마다 먼저 조회하는 병합 대신 바로 추가한다.
    added.forEach {
        beforeAdd(it)
        persist(it)
    }
}

internal fun <T : Any> EntityManager.requireUnusedIds(type: Class<T>, rows: List<T>) {
    if (rows.isEmpty()) return
    val ids = rows.map(entityManagerFactory.persistenceUnitUtil::getIdentifier)
    val used = createQuery("select r.id from ${type.simpleName} r where r.id in :ids", Any::class.java)
        .setParameter("ids", ids)
        .resultList
    require(used.isEmpty()) { "이미 사용 중인 식별자입니다: $used" }
}
