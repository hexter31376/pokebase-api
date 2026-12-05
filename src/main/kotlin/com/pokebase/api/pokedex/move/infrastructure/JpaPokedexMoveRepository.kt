package com.pokebase.api.pokedex.move.infrastructure

import com.pokebase.api.pokedex.move.domain.PokedexMove
import com.pokebase.api.pokedex.move.domain.PokedexMoveRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokedexMoveRepository(
    private val types: PokedexTypeRepository,
    stores: VersionedEntryStoreFactory,
) : PokedexMoveRepository {
    private val store = stores.create(VersionAbsence.Kind.MOVE, PokedexMove::class.java, "moveKey")

    @Transactional
    override fun save(move: PokedexMove): PokedexMove {
        requireNotNull(types.findInVersion(move.typeKey, move.versionId)) {
            "해당 버전에 존재하지 않는 타입: ${move.typeKey}"
        }
        return store.save(move, move.moveKey, move.versionId)
    }

    override fun findById(id: UUID): PokedexMove? = store.findById(id)

    override fun findInVersion(moveKey: UUID, versionId: UUID): PokedexMove? = store.findInVersion(moveKey, versionId)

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
