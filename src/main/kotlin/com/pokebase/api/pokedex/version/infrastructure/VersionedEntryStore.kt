package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.domain.VersionAbsenceRepository
import com.pokebase.api.pokedex.version.domain.VersionInheritance
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component
import java.util.UUID

// 버전별로 정의하는 항목의 저장·조회를 공유한다. 저장소가 상속 대신 조합해서 사용하며, 트랜잭션은 저장소가 관리한다.
class VersionedEntryStore<T : Any>(
    private val entityManager: EntityManager,
    private val inheritance: VersionInheritance,
    private val absences: VersionAbsenceRepository,
    private val kind: VersionAbsence.Kind,
    private val entityType: Class<T>,
    private val keyAttribute: String,
) {
    private val entityName = entityType.simpleName

    fun save(entry: T, entryKey: UUID, versionId: UUID): T {
        inheritance.lockForChange(versionId)
        require(!absences.exists(kind, entryKey, versionId)) {
            "없음으로 표시된 버전에는 저장할 수 없습니다: ${kind.label} $entryKey"
        }
        return entityManager.merge(entry)
    }

    fun findById(id: UUID): T? =
        entityManager.createQuery(
            "select e from $entityName e left join fetch e.entries where e.id = :id",
            entityType,
        )
            .setParameter("id", id)
            .resultList
            .firstOrNull()

    fun findInVersion(entryKey: UUID, versionId: UUID): T? =
        inheritance.resolve(
            versionId,
            isAbsent = { absences.exists(kind, entryKey, it) },
            find = { findDefinition(entryKey, it) },
        )

    fun findExistingKeys(entryKeys: Set<UUID>, versionId: UUID): Set<UUID> =
        inheritance.existingKeys(
            entryKeys,
            versionId,
            findDefined = ::findDefinedKeys,
            findAbsent = { keys, candidateId -> absences.findKeys(kind, keys, candidateId) },
        )

    fun markAbsent(entryKey: UUID, versionId: UUID) {
        inheritance.lockForChange(versionId)
        require(findDefinition(entryKey, versionId) == null) {
            "정의된 버전은 없음으로 표시할 수 없습니다: ${kind.label} $entryKey"
        }
        absences.mark(kind, entryKey, versionId)
    }

    fun clearAbsence(entryKey: UUID, versionId: UUID) =
        absences.clear(kind, entryKey, versionId)

    fun applyRoster(rosterKeys: Set<UUID>, versionId: UUID): RosterResult {
        inheritance.lockForChange(versionId)
        val ancestors = inheritance.lineageFrom(versionId).drop(1)
        val defined = findDefinedKeys(versionId)
        val unlisted = defined - rosterKeys
        require(unlisted.isEmpty()) { "목록에 없는 항목이 이미 정의되어 있습니다: ${kind.label} $unlisted" }

        val inherited = findVisibleKeys(ancestors)
        val marked = absences.findAllKeys(kind, versionId)
        val result = RosterResult(
            markedAbsent = inherited - rosterKeys - marked,
            restored = marked intersect rosterKeys,
            undefined = rosterKeys - defined - inherited,
        )
        absences.markAll(kind, result.markedAbsent, versionId)
        absences.clearAll(kind, result.restored, versionId)
        return result
    }

    // 항목마다 가장 가까운 버전의 정의 또는 없음 표시를 따른다.
    private fun findVisibleKeys(lineage: List<UUID>): Set<UUID> {
        val visible = mutableSetOf<UUID>()
        val decided = mutableSetOf<UUID>()
        for (candidateId in lineage) {
            val defined = findDefinedKeys(candidateId)
            visible += defined - decided
            decided += defined + absences.findAllKeys(kind, candidateId)
        }
        return visible
    }

    private fun findDefinition(entryKey: UUID, versionId: UUID): T? =
        entityManager.createQuery(
            "select e from $entityName e left join fetch e.entries " +
                "where e.$keyAttribute = :key and e.versionId = :versionId",
            entityType,
        )
            .setParameter("key", entryKey)
            .setParameter("versionId", versionId)
            .resultList
            .firstOrNull()

    private fun findDefinedKeys(versionId: UUID): Set<UUID> =
        entityManager.createQuery(
            "select e.$keyAttribute from $entityName e where e.versionId = :versionId",
            UUID::class.java,
        )
            .setParameter("versionId", versionId)
            .resultList
            .toSet()

    private fun findDefinedKeys(entryKeys: Set<UUID>, versionId: UUID): Set<UUID> =
        entityManager.createQuery(
            "select e.$keyAttribute from $entityName e " +
                "where e.$keyAttribute in :keys and e.versionId = :versionId",
            UUID::class.java,
        )
            .setParameter("keys", entryKeys)
            .setParameter("versionId", versionId)
            .resultList
            .toSet()
}

@Component
class VersionedEntryStoreFactory(
    private val entityManager: EntityManager,
    private val inheritance: VersionInheritance,
    private val absences: VersionAbsenceRepository,
) {
    fun <T : Any> create(kind: VersionAbsence.Kind, entityType: Class<T>, keyAttribute: String) =
        VersionedEntryStore(entityManager, inheritance, absences, kind, entityType, keyAttribute)
}
