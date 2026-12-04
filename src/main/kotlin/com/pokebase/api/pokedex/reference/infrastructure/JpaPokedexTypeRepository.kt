package com.pokebase.api.pokedex.reference.infrastructure

import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokedexTypeRepository(stores: VersionedEntryStoreFactory) : PokedexTypeRepository {
    private val store = stores.create(VersionAbsence.Kind.TYPE, PokedexType::class.java, "typeKey")

    @Transactional
    override fun save(type: PokedexType): PokedexType = store.save(type, type.typeKey, type.versionId)

    override fun findById(id: UUID): PokedexType? = store.findById(id)

    override fun findInVersion(typeKey: UUID, versionId: UUID): PokedexType? = store.findInVersion(typeKey, versionId)

    override fun findExistingKeys(typeKeys: Set<UUID>, versionId: UUID): Set<UUID> =
        store.findExistingKeys(typeKeys, versionId)

    @Transactional
    override fun markAbsent(typeKey: UUID, versionId: UUID) = store.markAbsent(typeKey, versionId)

    @Transactional
    override fun clearAbsence(typeKey: UUID, versionId: UUID) = store.clearAbsence(typeKey, versionId)

    @Transactional
    override fun applyRoster(typeKeys: Set<UUID>, versionId: UUID): RosterResult =
        store.applyRoster(typeKeys, versionId)
}
