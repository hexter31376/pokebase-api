package com.pokebase.api.pokedex.move.infrastructure

import com.pokebase.api.pokedex.move.domain.Move
import com.pokebase.api.pokedex.move.domain.MoveRepository
import com.pokebase.api.pokedex.reference.domain.TypeRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaMoveRepository(
    private val types: TypeRepository,
    stores: VersionedEntryStoreFactory,
) : MoveRepository {
    private val store = stores.create(VersionAbsence.Kind.MOVE, Move::class.java, "moveKey")

    @Transactional
    override fun save(move: Move): Move {
        requireNotNull(types.findInVersion(move.typeKey, move.versionId)) {
            "해당 버전에 존재하지 않는 타입: ${move.typeKey}"
        }
        return store.save(move, move.moveKey, move.versionId)
    }

    override fun findById(id: UUID): Move? = store.findById(id)

    override fun findInVersion(moveKey: UUID, versionId: UUID): Move? = store.findInVersion(moveKey, versionId)

    override fun findExistingKeys(moveKeys: Set<UUID>, versionId: UUID): Set<UUID> =
        store.findExistingKeys(moveKeys, versionId)

    @Transactional
    override fun markAbsent(moveKey: UUID, versionId: UUID) = store.markAbsent(moveKey, versionId)

    @Transactional
    override fun clearAbsence(moveKey: UUID, versionId: UUID) = store.clearAbsence(moveKey, versionId)

    @Transactional
    override fun applyRoster(moveKeys: Set<UUID>, versionId: UUID): RosterResult =
        store.applyRoster(moveKeys, versionId)
}
