package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.TranslationDescription
import com.pokebase.api.pokedex.domain.translation.findTranslationByLocale
import com.pokebase.api.pokedex.version.domain.PokedexVersionInheritance
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsenceRepository
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryOverride
import com.pokebase.api.pokedex.version.domain.VersionRosterUpdateResult
import jakarta.persistence.EntityManager
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.node.ObjectNode
import java.lang.reflect.Field
import java.util.UUID

/**
 * 버전 상속을 사용하는 도감 항목의 공통 조회 및 저장 기능을 제공한다.
 * 버전별 완전 정의와 필드 오버라이드, 없음 표시를 조합해 요청 버전의 항목을 계산한다.
 * 쓰기 메소드는 호출자가 시작한 트랜잭션 안에서 실행해야 한다.
 */
class VersionedPokedexEntryStore<T : TranslatedPokedexEntry<*>>(
    private val entityManager: EntityManager,
    private val versionInheritance: PokedexVersionInheritance,
    private val pokedexVersionEntryAbsences: PokedexVersionEntryAbsenceRepository,
    private val pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
    private val entryEntityType: Class<T>,
    private val pokedexEntryKeyAttribute: String,
    private val objectMapper: ObjectMapper,
) {
    private val pokedexEntryEntityName = entityManager.metamodel.entity(entryEntityType).name

    // 조회 쿼리와 같은 `translationEntries` 매핑을 사용한다. 다시 만든 항목의 번역 목록을 저장 행 기준으로 바꿀 때 쓴다.
    private val translationEntriesField: Field by lazy {
        (entityManager.metamodel.entity(entryEntityType).getAttribute("translationEntries").javaMember as Field)
            .apply { isAccessible = true }
    }

    /**
     * 지정 버전의 항목 필드를 수정한다.
     * 부모 정의가 있으면 수정 결과와 부모를 비교해 달라진 필드만 JSON 오버라이드로 저장하고,
     * 루트 버전이면 해당 버전의 완전 정의를 갱신한다. 식별자와 감사 필드는 오버라이드 대상이 아니다.
     * 번역은 개별 필드가 아니라 `translationEntries` 목록 전체를 비교·저장한다.
     * 없음 표시 항목은 수정할 수 없으며, 호출자는 트랜잭션 안에서 실행해야 한다.
     */
    fun updateFieldsInVersion(
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
        copyDefinitionForVersion: (T, Long) -> T,
        updateFields: T.() -> Unit,
    ): T {
        versionInheritance.lockForChange(pokedexVersionId)
        require(!pokedexVersionEntryAbsences.exists(pokedexEntryKind, pokedexEntryKey, pokedexVersionId)) {
            "없음으로 표시된 도감 항목은 수정할 수 없습니다: ${pokedexEntryKind.displayLabel} $pokedexEntryKey"
        }
        val versionLineage = versionInheritance.versionLineageFrom(pokedexVersionId)
        val parentVersionId = versionLineage.getOrNull(1)
        val parentDefinition = parentVersionId?.let { findEntryInVersion(pokedexEntryKey, it) }
        if (parentDefinition == null) {
            val localDefinition = requireNotNull(findDefinition(pokedexEntryKey, pokedexVersionId)) {
                "기본 도감 항목을 먼저 저장해야 버전별 값을 수정할 수 있습니다: $pokedexEntryKey"
            }
            localDefinition.updateFields()
            return save(localDefinition, pokedexEntryKey, pokedexVersionId)
        }

        val definitionToUpdate = copyDefinitionForVersion(
            findDefinition(pokedexEntryKey, pokedexVersionId)
                ?: requireNotNull(findEntryInVersion(pokedexEntryKey, pokedexVersionId)) {
                    "수정할 도감 항목이 없습니다: $pokedexEntryKey"
                },
            pokedexVersionId,
        )
        require(definitionToUpdate !== parentDefinition && persistenceIdentifierOf(definitionToUpdate) == null) {
            "부모 정의는 저장 식별자가 없는 새 객체로 복사해야 합니다."
        }
        require(versionIdOf(definitionToUpdate) == pokedexVersionId) {
            "복사한 도감 항목은 수정 대상 버전에 속해야 합니다: $pokedexVersionId"
        }
        require(definitionToUpdate.translations.none { copiedTranslation ->
            parentDefinition.translations.any { it === copiedTranslation } ||
                entityManager.entityManagerFactory.persistenceUnitUtil.getIdentifier(copiedTranslation) != null
        }) {
            "부모 번역도 저장 식별자가 없는 새 객체로 복사해야 합니다."
        }
        definitionToUpdate.updateFields()

        val fieldOverrides = fieldOverridesBetween(parentDefinition, definitionToUpdate)
        val existingOverride = findFieldOverride(pokedexEntryKey, pokedexVersionId)
        if (fieldOverrides.isEmpty) {
            existingOverride?.let(entityManager::remove)
        } else if (existingOverride == null) {
            entityManager.persist(
                PokedexVersionEntryOverride(
                    pokedexEntryKind,
                    pokedexEntryKey,
                    pokedexVersionId,
                    objectMapper.writeValueAsString(fieldOverrides),
                ),
            )
        } else {
            existingOverride.replaceFieldOverrides(objectMapper.writeValueAsString(fieldOverrides))
        }
        entityManager.flush()
        return applyFieldOverrides(parentDefinition, fieldOverrides, pokedexVersionId)
    }

    /**
     * 한 버전의 완전 정의를 저장한다. 기존 행은 키와 버전이 유지되는지 확인한 뒤 병합하고,
     * 새 정의는 영속화한다. 없음 표시가 있는 버전에는 저장할 수 없다.
     * 다시 만든 항목의 번역은 같은 언어의 저장된 번역 행을 갱신하고, 없는 언어만 새로 추가한다.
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
            reuseStoredTranslationRows(pokedexEntry, storedPokedexEntry)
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

    /**
     * 조상 버전부터 요청 버전까지 순회해 항목을 합성한다.
     * 각 단계에서 없음 표시는 이전 정의를 지우고, 완전 정의와 필드 오버라이드는 뒤이어 적용한다.
     */
    fun findEntryInVersion(pokedexEntryKey: UUID, pokedexVersionId: Long): T? {
        var resolvedDefinition: T? = null
        for (candidatePokedexVersionId in versionInheritance.versionLineageFrom(pokedexVersionId).asReversed()) {
            if (pokedexVersionEntryAbsences.exists(pokedexEntryKind, pokedexEntryKey, candidatePokedexVersionId)) {
                resolvedDefinition = null
            }
            findDefinition(pokedexEntryKey, candidatePokedexVersionId)?.let { resolvedDefinition = it }
            findFieldOverride(pokedexEntryKey, candidatePokedexVersionId)?.let { fieldOverride ->
                val inheritedDefinition = requireNotNull(resolvedDefinition) {
                    "상속할 기본 정의가 없는 버전 변경값입니다: $pokedexEntryKey"
                }
                resolvedDefinition = applyFieldOverrides(
                    inheritedDefinition,
                    objectMapper.readTree(fieldOverride.fieldOverridesJson) as ObjectNode,
                    candidatePokedexVersionId,
                )
            }
        }
        return resolvedDefinition
    }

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

    /** 두 정의의 직렬화 결과를 비교해 변경된 저장 대상 필드만 JSON 객체로 만든다. */
    private fun fieldOverridesBetween(parentDefinition: T, modifiedDefinition: T): ObjectNode {
        val parentFields = objectMapper.valueToTree<ObjectNode>(parentDefinition)
        val modifiedFields = objectMapper.valueToTree<ObjectNode>(modifiedDefinition)
        val fieldOverrides = objectMapper.createObjectNode()
        val fieldsToIgnore = setOf("id", "createdAt", "updatedAt", "versionId", pokedexEntryKeyAttribute, "translations")
        modifiedFields.properties().forEach { (fieldName, modifiedValue) ->
            if (fieldName !in fieldsToIgnore && parentFields.get(fieldName) != modifiedValue) {
                fieldOverrides.set(fieldName, modifiedValue)
            }
        }
        return fieldOverrides
    }

    /** 상속 정의에 JSON 필드 변경을 덮어씌워 대상 버전의 합성 결과를 만든다. */
    private fun applyFieldOverrides(
        inheritedDefinition: T,
        fieldOverrides: ObjectNode,
        pokedexVersionId: Long,
    ): T {
        val mergedFields = objectMapper.valueToTree<ObjectNode>(inheritedDefinition).deepCopy()
        fieldOverrides.properties().forEach { (fieldName, overrideValue) ->
            mergedFields.set(fieldName, overrideValue)
        }
        // 합성한 버전 데이터는 DB 행이 아니므로 기본 정의의 ID를 노출하지 않는다.
        mergedFields.putNull("id")
        mergedFields.put("versionId", pokedexVersionId)
        return objectMapper.treeToValue(mergedFields, entryEntityType)
    }

    /** 항목 종류·키·버전이 일치하는 필드 오버라이드 행을 조회한다. */
    private fun findFieldOverride(pokedexEntryKey: UUID, pokedexVersionId: Long): PokedexVersionEntryOverride? =
        entityManager.createQuery(
            "select fieldOverride from PokedexVersionEntryOverride fieldOverride " +
                "where fieldOverride.pokedexEntryKind = :pokedexEntryKind " +
                "and fieldOverride.pokedexEntryKey = :pokedexEntryKey " +
                "and fieldOverride.pokedexVersionId = :pokedexVersionId",
            PokedexVersionEntryOverride::class.java,
        )
            .setParameter("pokedexEntryKind", pokedexEntryKind)
            .setParameter("pokedexEntryKey", pokedexEntryKey)
            .setParameter("pokedexVersionId", pokedexVersionId)
            .resultList
            .firstOrNull()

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

    /**
     * 병합하면 ID 없는 번역은 새 행으로 추가되는데, JPA는 고아 행 삭제보다 추가를 먼저 실행한다.
     * 같은 언어의 행을 새로 추가하면 (항목, 언어) 유니크 제약을 위반하므로, 저장된 번역 행에 값을 옮겨 그 행을 대신 병합한다.
     */
    private fun reuseStoredTranslationRows(pokedexEntry: T, storedPokedexEntry: T) {
        // 조회한 엔티티를 그대로 저장하면 영속 컬렉션을 유지해야 하므로 바꾸지 않는다.
        if (pokedexEntry === storedPokedexEntry) return
        val translationsToMerge = pokedexEntry.translations.map { translation ->
            storedPokedexEntry.translations.findTranslationByLocale(translation.localeCode)
                ?.apply {
                    renameTranslation(translation.translatedName)
                    if (this is TranslationDescription && translation is TranslationDescription) {
                        changeTranslationDescription(translation.translatedDescription)
                    }
                }
                ?: translation
        }
        @Suppress("UNCHECKED_CAST")
        (translationEntriesField.get(pokedexEntry) as MutableList<Any>).apply {
            clear()
            addAll(translationsToMerge)
        }
    }

    /** JPA 메타데이터에서 엔티티의 영속 ID를 가져온다. 아직 저장되지 않았으면 null이다. */
    private fun persistenceIdentifierOf(pokedexEntry: T): Long? =
        entityManager.entityManagerFactory.persistenceUnitUtil.getIdentifier(pokedexEntry) as Long?

    /** 엔티티의 `versionId` 프로퍼티를 읽어 복사본의 대상 버전을 검증한다. */
    private fun versionIdOf(pokedexEntry: T): Long =
        entryEntityType.getMethod("getVersionId").invoke(pokedexEntry) as Long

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
