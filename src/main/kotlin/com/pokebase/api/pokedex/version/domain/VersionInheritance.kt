package com.pokebase.api.pokedex.version.domain

import org.springframework.stereotype.Component
import java.util.UUID

@Component
class VersionInheritance(private val versions: PokedexVersionRepository) {
    // 요청 버전부터 부모 순서. 깨진 연결을 정보 없음으로 처리하지 않는다.
    fun lineageFrom(versionId: UUID): List<UUID> {
        val lineage = linkedSetOf<UUID>()
        var currentId: UUID? = versionId
        while (currentId != null) {
            check(lineage.add(currentId)) { "버전 상속에 순환 참조가 있습니다: $currentId" }
            val version = requireNotNull(versions.findById(currentId)) {
                "존재하지 않는 버전입니다: $currentId"
            }
            currentId = version.parentId
        }
        return lineage.toList()
    }

    // 같은 버전의 정의와 없음 표시가 동시에 저장되지 않도록, 확인하거나 저장하기 전에 호출한다.
    fun lockForChange(versionId: UUID) {
        requireNotNull(versions.lock(versionId)) { "존재하지 않는 버전입니다: $versionId" }
        lineageFrom(versionId)
    }

    // 먼저 발견한 완전한 항목을 반환한다. 필드나 언어별로 부모 정보를 합성하지 않는다.
    fun <T : Any> resolve(versionId: UUID, find: (UUID) -> T?): T? =
        resolve(versionId, isAbsent = { false }, find = find)

    // 없음으로 표시된 버전에 도달하면 그 부모는 조회하지 않는다.
    fun <T : Any> resolve(versionId: UUID, isAbsent: (UUID) -> Boolean, find: (UUID) -> T?): T? {
        for (candidateId in lineageFrom(versionId)) {
            find(candidateId)?.let { return it }
            if (isAbsent(candidateId)) return null
        }
        return null
    }

    // 주어진 식별자 중 요청 버전에 존재하는 것만 반환한다. 식별자 수와 무관하게 버전마다 한 번씩 조회한다.
    fun existingKeys(
        keys: Set<UUID>,
        versionId: UUID,
        findDefined: (Set<UUID>, UUID) -> Set<UUID>,
        findAbsent: (Set<UUID>, UUID) -> Set<UUID>,
    ): Set<UUID> {
        val existing = mutableSetOf<UUID>()
        var unresolved = keys
        for (candidateId in lineageFrom(versionId)) {
            if (unresolved.isEmpty()) break
            val defined = findDefined(unresolved, candidateId)
            existing += defined
            unresolved = unresolved - defined - findAbsent(unresolved, candidateId)
        }
        return existing
    }
}
