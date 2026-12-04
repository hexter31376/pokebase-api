package com.pokebase.api.pokedex.version.domain

import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PokedexVersionInheritance(
    private val pokedexVersionRepository: PokedexVersionRepository
) {
    // 요청 버전부터 부모 순서. 깨진 연결을 정보 없음으로 처리하지 않는다.
    fun versionLineageFrom(pokedexVersionId: Long): List<Long> {
        val ancestorPokedexVersionIds = linkedSetOf<Long>()
        var currentPokedexVersionId: Long? = pokedexVersionId
        while (currentPokedexVersionId != null) {
            check(ancestorPokedexVersionIds.add(currentPokedexVersionId)) {
                "도감 버전 상속에 순환 참조가 있습니다: $currentPokedexVersionId"
            }
            val pokedexVersion = requireNotNull(pokedexVersionRepository.findByPokedexVersionId(currentPokedexVersionId)) {
                "존재하지 않는 도감 버전입니다: $currentPokedexVersionId"
            }
            currentPokedexVersionId = pokedexVersion.parentPokedexVersionId
        }
        return ancestorPokedexVersionIds.toList()
    }

    // 같은 버전에 대한 변경을 직렬화해 정의와 없음 표시를 함께 바꾸지 않도록 한다.
    fun lockForChange(pokedexVersionId: Long) {
        requireNotNull(pokedexVersionRepository.lock(pokedexVersionId)) {
            "존재하지 않는 도감 버전입니다: $pokedexVersionId"
        }
        versionLineageFrom(pokedexVersionId)
    }

    // 먼저 발견한 완전한 항목을 반환한다. 필드나 언어별로 부모 정보를 합성하지 않는다.
    fun <T : Any> resolveDefinition(pokedexVersionId: Long, findDefinition: (Long) -> T?): T? =
        resolveDefinition(pokedexVersionId, isAbsentInVersion = { false }, findDefinitionInVersion = findDefinition)

    // 없음으로 표시된 버전에 도달하면 그 부모는 조회하지 않는다.
    fun <T : Any> resolveDefinition(
        pokedexVersionId: Long,
        isAbsentInVersion: (Long) -> Boolean,
        findDefinitionInVersion: (Long) -> T?,
    ): T? {
        for (candidatePokedexVersionId in versionLineageFrom(pokedexVersionId)) {
            findDefinitionInVersion(candidatePokedexVersionId)?.let { return it }
            if (isAbsentInVersion(candidatePokedexVersionId)) return null
        }
        return null
    }

    // 주어진 식별자 중 요청 버전에 존재하는 것만 반환한다. 식별자 수와 무관하게 버전마다 한 번씩 조회한다.
    fun existingPokedexEntryKeys(
        pokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
        findDefinedEntryKeysInVersion: (Set<UUID>, Long) -> Set<UUID>,
        findAbsentEntryKeysInVersion: (Set<UUID>, Long) -> Set<UUID>,
    ): Set<UUID> {
        val existingPokedexEntryKeys = mutableSetOf<UUID>()
        var unresolvedPokedexEntryKeys = pokedexEntryKeys
        for (candidatePokedexVersionId in versionLineageFrom(pokedexVersionId)) {
            if (unresolvedPokedexEntryKeys.isEmpty()) break
            val definedPokedexEntryKeys = findDefinedEntryKeysInVersion(unresolvedPokedexEntryKeys, candidatePokedexVersionId)
            existingPokedexEntryKeys += definedPokedexEntryKeys
            unresolvedPokedexEntryKeys = unresolvedPokedexEntryKeys - definedPokedexEntryKeys -
                findAbsentEntryKeysInVersion(unresolvedPokedexEntryKeys, candidatePokedexVersionId)
        }
        return existingPokedexEntryKeys
    }
}
