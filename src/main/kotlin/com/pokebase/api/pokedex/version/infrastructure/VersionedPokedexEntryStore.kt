package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.findTranslationByLocale
import com.pokebase.api.pokedex.version.domain.PokedexVersionInheritance
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsenceRepository
import com.pokebase.api.pokedex.version.domain.VersionRosterUpdateResult
import jakarta.persistence.EntityManager
import java.util.UUID

/**
 * 버전 상속을 사용하는 도감 항목의 공통 조회 및 저장 기능을 제공한다.
 * 버전별 완전 정의와 없음 표시를 조합해 요청 버전의 항목을 계산한다.
 * 쓰기 메소드는 호출자가 시작한 트랜잭션 안에서 실행해야 한다.
 */
class VersionedPokedexEntryStore<T : TranslatedPokedexEntry<*>>(
    private val entityManager: EntityManager,
    private val versionInheritance: PokedexVersionInheritance,
    private val pokedexVersionEntryAbsences: PokedexVersionEntryAbsenceRepository,
    private val pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
    private val entryEntityType: Class<T>,
    private val pokedexEntryKeyAttribute: String,
) {
    private val pokedexEntryEntityName = entityManager.metamodel.entity(entryEntityType).name

    /**
     * 한 버전의 완전 정의를 저장한다. 기존 행은 키와 버전이 유지되는지 확인한 뒤 병합하고,
     * 새 정의는 영속화한다. 없음 표시가 있는 버전에는 저장할 수 없다.
     */
    fun save(pokedexEntry: T, pokedexEntryKey: UUID, pokedexVersionId: Long): T {
        versionInheritance.lockForChange(pokedexVersionId)
        require(!pokedexVersionEntryAbsences.exists(pokedexEntryKind, pokedexEntryKey, pokedexVersionId)) {
            "없음으로 표시된 도감 버전에는 저장할 수 없습니다: ${pokedexEntryKind.displayLabel} $pokedexEntryKey"
        }
        persistenceIdentifierOf(pokedexEntry)?.let { pokedexEntryId ->
            requireNotNull(findEntryById(pokedexEntryId)) { "존재하지 않는 도감 항목입니다: $pokedexEntryId" }
        }?.let { storedPokedexEntry ->
            requireSameIdentity(storedPokedexEntry, pokedexEntryKey, pokedexVersionId)
            keepCreationTimes(pokedexEntry, storedPokedexEntry)
        }
        return persistenceIdentifierOf(pokedexEntry)?.let { entityManager.merge(pokedexEntry) }
            ?: pokedexEntry.also(entityManager::persist)
    }

    /** 기본 키로 항목 하나를 조회하며, 번역 엔티티도 함께 가져온다. */
    fun findEntryById(pokedexEntryId: Long): T? =
        entityManager.createQuery(
            "select pokedexEntry from $pokedexEntryEntityName pokedexEntry " +
                "left join fetch pokedexEntry.translationEntries where pokedexEntry.id = :pokedexEntryId",
            entryEntityType,
        )
            .setParameter("pokedexEntryId", pokedexEntryId)
            .resultList
            .firstOrNull()

    /** 요청 버전부터 부모 순서로 처음 발견한 완전 정의를 반환하며, 없음 표시를 만나면 상속을 멈춘다. */
    fun findEntryInVersion(pokedexEntryKey: UUID, pokedexVersionId: Long): T? =
        versionInheritance.resolveDefinition(
            pokedexVersionId,
            isAbsentInVersion = { candidatePokedexVersionId ->
                pokedexVersionEntryAbsences.exists(pokedexEntryKind, pokedexEntryKey, candidatePokedexVersionId)
            },
            findDefinitionInVersion = { candidatePokedexVersionId -> findDefinition(pokedexEntryKey, candidatePokedexVersionId) },
        )

    /** 전달한 키 중 상속과 없음 표시를 반영했을 때 요청 버전에 존재하는 키만 반환한다. */
    fun findExistingEntryKeys(pokedexEntryKeys: Set<UUID>, pokedexVersionId: Long): Set<UUID> =
        versionInheritance.existingPokedexEntryKeys(
            pokedexEntryKeys,
            pokedexVersionId,
            findDefinedEntryKeysInVersion = ::findDefinedEntryKeysInVersion,
            findAbsentEntryKeysInVersion = { unresolvedPokedexEntryKeys, candidatePokedexVersionId ->
                pokedexVersionEntryAbsences.findAbsentEntryKeys(
                    pokedexEntryKind,
                    unresolvedPokedexEntryKeys,
                    candidatePokedexVersionId,
                )
            },
        )

    /** 해당 버전에 로컬 완전 정의가 없는 항목을 없음으로 표시한다. */
    fun markAbsent(pokedexEntryKey: UUID, pokedexVersionId: Long) {
        versionInheritance.lockForChange(pokedexVersionId)
        require(findDefinition(pokedexEntryKey, pokedexVersionId) == null) {
            "정의된 도감 버전은 없음으로 표시할 수 없습니다: ${pokedexEntryKind.displayLabel} $pokedexEntryKey"
        }
        pokedexVersionEntryAbsences.mark(pokedexEntryKind, pokedexEntryKey, pokedexVersionId)
    }

    /** 해당 버전에 설정된 항목 없음 표시를 해제해 상위 정의의 상속을 허용한다. */
    fun clearAbsence(pokedexEntryKey: UUID, pokedexVersionId: Long) =
        pokedexVersionEntryAbsences.clear(pokedexEntryKind, pokedexEntryKey, pokedexVersionId)

    /**
     * 버전의 항목 목록 스냅샷을 상속 항목과 대조해 없음 표시를 갱신한다.
     * 빈 목록은 상속 항목을 모두 없음 처리한다. 이미 로컬 정의된 항목을 목록에서 빼면 실패한다.
     * 부모 변경 후 새 상속 항목을 반영하려면 이 메소드를 다시 호출해야 하며,
     * 결과는 별도 정의가 필요한 새 키를 호출자에게 알린다.
     */
    fun applyEntryRoster(
        rosterPokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
    ): VersionRosterUpdateResult {
        versionInheritance.lockForChange(pokedexVersionId)
        val ancestorPokedexVersionIds = versionInheritance.versionLineageFrom(pokedexVersionId).drop(1)
        val locallyDefinedPokedexEntryKeys = findDefinedEntryKeys(pokedexVersionId)
        val unlistedPokedexEntryKeys = locallyDefinedPokedexEntryKeys - rosterPokedexEntryKeys
        require(unlistedPokedexEntryKeys.isEmpty()) {
            "목록에 없는 항목이 이미 정의되어 있습니다: ${pokedexEntryKind.displayLabel} $unlistedPokedexEntryKeys"
        }

        val inheritedPokedexEntryKeys = findVisibleEntryKeys(ancestorPokedexVersionIds)
        val absenceMarkedPokedexEntryKeys = pokedexVersionEntryAbsences.findAllAbsentEntryKeys(pokedexEntryKind, pokedexVersionId)
        val rosterUpdateResult = VersionRosterUpdateResult(
            newlyAbsentEntryKeys =
                inheritedPokedexEntryKeys - rosterPokedexEntryKeys - absenceMarkedPokedexEntryKeys,
            restoredEntryKeys = absenceMarkedPokedexEntryKeys intersect rosterPokedexEntryKeys,
            entryKeysRequiringDefinition =
                rosterPokedexEntryKeys - locallyDefinedPokedexEntryKeys - inheritedPokedexEntryKeys,
        )
        pokedexVersionEntryAbsences.markAll(pokedexEntryKind, rosterUpdateResult.newlyAbsentEntryKeys, pokedexVersionId)
        pokedexVersionEntryAbsences.clearAll(pokedexEntryKind, rosterUpdateResult.restoredEntryKeys, pokedexVersionId)
        return rosterUpdateResult
    }

    /** ID로 찾은 저장 행과 입력 정의의 키·버전이 같은지 확인해 잘못된 병합을 막는다. */
    private fun requireSameIdentity(
        storedPokedexEntry: T,
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
    ) {
        val storedDefinition = findDefinition(pokedexEntryKey, pokedexVersionId)
        require(
            storedDefinition != null &&
                persistenceIdentifierOf(storedDefinition) == persistenceIdentifierOf(storedPokedexEntry),
        ) {
            "저장된 항목의 키와 도감 버전은 변경할 수 없습니다: ${pokedexEntryKind.displayLabel} $pokedexEntryKey"
        }
    }

    /** 입력 정의에 생성 시각이 없으면 저장 행과 로케일이 같은 번역에서 생성 시각을 복원한다. */
    private fun keepCreationTimes(pokedexEntry: T, storedPokedexEntry: T) {
        // 조회한 항목은 이미 생성 시각을 가지고 있다.
        if (pokedexEntry.createdAt != null) return
        pokedexEntry.keepCreationTimeOf(storedPokedexEntry)
        pokedexEntry.translations.forEach { translation ->
            storedPokedexEntry.translations.findTranslationByLocale(translation.localeCode)
                ?.let(translation::keepCreationTimeOf)
        }
    }

    /** JPA 메타데이터에서 엔티티의 영속 ID를 가져온다. 아직 저장되지 않았으면 null이다. */
    private fun persistenceIdentifierOf(pokedexEntry: T): Long? =
        entityManager.entityManagerFactory.persistenceUnitUtil.getIdentifier(pokedexEntry) as Long?

    /** 가까운 조상부터 순회하며 각 키의 첫 정의 또는 없음 표시를 반영한 상속 키를 구한다. */
    private fun findVisibleEntryKeys(pokedexVersionLineage: List<Long>): Set<UUID> {
        val visiblePokedexEntryKeys = mutableSetOf<UUID>()
        val resolvedPokedexEntryKeys = mutableSetOf<UUID>()
        for (candidatePokedexVersionId in pokedexVersionLineage) {
            val definedPokedexEntryKeys = findDefinedEntryKeys(candidatePokedexVersionId)
            visiblePokedexEntryKeys += definedPokedexEntryKeys - resolvedPokedexEntryKeys
            resolvedPokedexEntryKeys += definedPokedexEntryKeys +
                pokedexVersionEntryAbsences.findAllAbsentEntryKeys(pokedexEntryKind, candidatePokedexVersionId)
        }
        return visiblePokedexEntryKeys
    }

    /** 항목 키와 버전이 모두 일치하는 로컬 완전 정의를 조회하고 번역도 함께 가져온다. */
    private fun findDefinition(pokedexEntryKey: UUID, pokedexVersionId: Long): T? =
        entityManager.createQuery(
            "select pokedexEntry from $pokedexEntryEntityName pokedexEntry " +
                "left join fetch pokedexEntry.translationEntries " +
                "where pokedexEntry.$pokedexEntryKeyAttribute = :pokedexEntryKey " +
                "and pokedexEntry.versionId = :pokedexVersionId",
            entryEntityType,
        )
            .setParameter("pokedexEntryKey", pokedexEntryKey)
            .setParameter("pokedexVersionId", pokedexVersionId)
            .resultList
            .firstOrNull()

    /** 지정 버전에 로컬 완전 정의가 저장된 모든 항목 키를 조회한다. */
    private fun findDefinedEntryKeys(pokedexVersionId: Long): Set<UUID> =
        entityManager.createQuery(
            "select pokedexEntry.$pokedexEntryKeyAttribute from $pokedexEntryEntityName pokedexEntry " +
                "where pokedexEntry.versionId = :pokedexVersionId",
            UUID::class.java,
        )
            .setParameter("pokedexVersionId", pokedexVersionId)
            .resultList
            .toSet()

    /** 지정 버전과 입력 키 집합에 모두 해당하는 로컬 완전 정의 키를 조회한다. */
    private fun findDefinedEntryKeysInVersion(
        pokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
    ): Set<UUID> =
        entityManager.createQuery(
            "select pokedexEntry.$pokedexEntryKeyAttribute from $pokedexEntryEntityName pokedexEntry " +
                "where pokedexEntry.$pokedexEntryKeyAttribute in :pokedexEntryKeys " +
                "and pokedexEntry.versionId = :pokedexVersionId",
            UUID::class.java,
        )
            .setParameter("pokedexEntryKeys", pokedexEntryKeys)
            .setParameter("pokedexVersionId", pokedexVersionId)
            .resultList
            .toSet()
}
