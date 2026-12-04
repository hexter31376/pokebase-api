package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsenceRepository
import com.pokebase.api.pokedex.version.domain.PokedexVersionInheritance
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 없음 표시를 버전·항목 종류·항목 키로 조회하고, 버전 잠금 아래에서 생성·삭제한다. */
@Repository
@Transactional(readOnly = true)
class JpaPokedexVersionEntryAbsenceRepository(
    private val entityManager: EntityManager,
    private val versionInheritance: PokedexVersionInheritance,
) : PokedexVersionEntryAbsenceRepository {
    /** 단일 없음 표시 행을 조회해 존재 여부를 반환한다. */
    override fun exists(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
    ): Boolean =
        findAbsence(pokedexEntryKind, pokedexEntryKey, pokedexVersionId) != null

    /** 키 집합을 JPQL의 `IN` 조건으로 조회해 해당 버전의 없음 표시 키만 반환한다. */
    override fun findAbsentEntryKeys(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
    ): Set<UUID> =
        entityManager.createQuery(
            "select absence.pokedexEntryKey from PokedexVersionEntryAbsence absence " +
                "where absence.pokedexEntryKind = :pokedexEntryKind " +
                "and absence.pokedexEntryKey in :pokedexEntryKeys " +
                "and absence.pokedexVersionId = :pokedexVersionId",
            UUID::class.java,
        )
            .setParameter("pokedexEntryKind", pokedexEntryKind)
            .setParameter("pokedexEntryKeys", pokedexEntryKeys)
            .setParameter("pokedexVersionId", pokedexVersionId)
            .resultList
            .toSet()

    /** 버전과 종류로 없음 표시 행 전체를 조회한 뒤 키 집합으로 변환한다. */
    override fun findAllAbsentEntryKeys(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexVersionId: Long,
    ): Set<UUID> =
        findAllAbsences(pokedexEntryKind, pokedexVersionId).map { it.pokedexEntryKey }.toSet()

    /** 버전을 잠근 뒤 중복 행이 없을 때만 새 없음 표시 행을 영속화한다. */
    @Transactional
    override fun mark(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
    ) {
        versionInheritance.lockForChange(pokedexVersionId)
        if (!exists(pokedexEntryKind, pokedexEntryKey, pokedexVersionId)) {
            entityManager.persist(PokedexVersionEntryAbsence(pokedexEntryKind, pokedexEntryKey, pokedexVersionId))
        }
    }

    /** 버전을 한 번 잠그고, 아직 표시되지 않은 키에 대해서만 행을 생성한다. */
    @Transactional
    override fun markAll(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
    ) {
        versionInheritance.lockForChange(pokedexVersionId)
        (pokedexEntryKeys - findAllAbsentEntryKeys(pokedexEntryKind, pokedexVersionId)).forEach { pokedexEntryKey ->
            entityManager.persist(PokedexVersionEntryAbsence(pokedexEntryKind, pokedexEntryKey, pokedexVersionId))
        }
    }

    /** 버전을 잠근 뒤 대상 행이 있으면 삭제한다. */
    @Transactional
    override fun clear(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
    ) {
        versionInheritance.lockForChange(pokedexVersionId)
        findAbsence(pokedexEntryKind, pokedexEntryKey, pokedexVersionId)?.let(entityManager::remove)
    }

    /** 버전을 잠근 뒤 해당 키 집합에 포함된 표시 행만 조회해 삭제한다. */
    @Transactional
    override fun clearAll(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
    ) {
        versionInheritance.lockForChange(pokedexVersionId)
        findAllAbsences(pokedexEntryKind, pokedexVersionId)
            .filter { absence -> absence.pokedexEntryKey in pokedexEntryKeys }
            .forEach(entityManager::remove)
    }

    /** 버전과 항목 종류에 속한 없음 표시 엔티티를 JPQL로 조회한다. */
    private fun findAllAbsences(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexVersionId: Long,
    ): List<PokedexVersionEntryAbsence> =
        entityManager.createQuery(
            "select absence from PokedexVersionEntryAbsence absence " +
                "where absence.pokedexEntryKind = :pokedexEntryKind " +
                "and absence.pokedexVersionId = :pokedexVersionId",
            PokedexVersionEntryAbsence::class.java,
        )
            .setParameter("pokedexEntryKind", pokedexEntryKind)
            .setParameter("pokedexVersionId", pokedexVersionId)
            .resultList

    /** 버전·종류·키가 모두 일치하는 단일 없음 표시 엔티티를 조회한다. */
    private fun findAbsence(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
    ): PokedexVersionEntryAbsence? =
        entityManager.createQuery(
            "select absence from PokedexVersionEntryAbsence absence " +
                "where absence.pokedexEntryKind = :pokedexEntryKind " +
                "and absence.pokedexEntryKey = :pokedexEntryKey " +
                "and absence.pokedexVersionId = :pokedexVersionId",
            PokedexVersionEntryAbsence::class.java,
        )
            .setParameter("pokedexEntryKind", pokedexEntryKind)
            .setParameter("pokedexEntryKey", pokedexEntryKey)
            .setParameter("pokedexVersionId", pokedexVersionId)
            .resultList
            .firstOrNull()
}
