package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.domain.VersionAbsenceRepository
import com.pokebase.api.pokedex.version.domain.VersionInheritance
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaVersionAbsenceRepository(
    private val entityManager: EntityManager,
    private val inheritance: VersionInheritance,
) : VersionAbsenceRepository {
    override fun exists(kind: VersionAbsence.Kind, entryKey: UUID, versionId: UUID): Boolean =
        find(kind, entryKey, versionId) != null

    override fun findKeys(kind: VersionAbsence.Kind, entryKeys: Set<UUID>, versionId: UUID): Set<UUID> =
        entityManager.createQuery(
            "select a.entryKey from VersionAbsence a " +
                "where a.kind = :kind and a.entryKey in :keys and a.versionId = :versionId",
            UUID::class.java,
        )
            .setParameter("kind", kind)
            .setParameter("keys", entryKeys)
            .setParameter("versionId", versionId)
            .resultList
            .toSet()

    override fun findAllKeys(kind: VersionAbsence.Kind, versionId: UUID): Set<UUID> =
        findAll(kind, versionId).map { it.entryKey }.toSet()

    @Transactional
    override fun mark(kind: VersionAbsence.Kind, entryKey: UUID, versionId: UUID) {
        inheritance.lockForChange(versionId)
        if (!exists(kind, entryKey, versionId)) {
            entityManager.persist(VersionAbsence(kind, entryKey, versionId))
        }
    }

    @Transactional
    override fun markAll(kind: VersionAbsence.Kind, entryKeys: Set<UUID>, versionId: UUID) {
        inheritance.lockForChange(versionId)
        (entryKeys - findAllKeys(kind, versionId)).forEach {
            entityManager.persist(VersionAbsence(kind, it, versionId))
        }
    }

    @Transactional
    override fun clear(kind: VersionAbsence.Kind, entryKey: UUID, versionId: UUID) {
        inheritance.lockForChange(versionId)
        find(kind, entryKey, versionId)?.let(entityManager::remove)
    }

    @Transactional
    override fun clearAll(kind: VersionAbsence.Kind, entryKeys: Set<UUID>, versionId: UUID) {
        inheritance.lockForChange(versionId)
        findAll(kind, versionId)
            .filter { it.entryKey in entryKeys }
            .forEach(entityManager::remove)
    }

    private fun findAll(kind: VersionAbsence.Kind, versionId: UUID): List<VersionAbsence> =
        entityManager.createQuery(
            "select a from VersionAbsence a where a.kind = :kind and a.versionId = :versionId",
            VersionAbsence::class.java,
        )
            .setParameter("kind", kind)
            .setParameter("versionId", versionId)
            .resultList

    private fun find(kind: VersionAbsence.Kind, entryKey: UUID, versionId: UUID): VersionAbsence? =
        entityManager.createQuery(
            "select a from VersionAbsence a where a.kind = :kind and a.entryKey = :key and a.versionId = :versionId",
            VersionAbsence::class.java,
        )
            .setParameter("kind", kind)
            .setParameter("key", entryKey)
            .setParameter("versionId", versionId)
            .resultList
            .firstOrNull()
}
