package com.pokebase.api.pokedex.reference.infrastructure

import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence.PokedexEntryKind
import com.pokebase.api.pokedex.version.domain.VersionRosterUpdateResult
import com.pokebase.api.pokedex.version.infrastructure.VersionedPokedexEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokedexTypeRepository(stores: VersionedPokedexEntryStoreFactory) : PokedexTypeRepository {
    private val store = stores.create(PokedexEntryKind.TYPE, PokedexType::class.java, "typeKey")

    @Transactional
    override fun save(type: PokedexType): PokedexType = store.save(type, type.typeKey, type.versionId)

    override fun findById(id: Long): PokedexType? = store.findEntryById(id)

    override fun findInVersion(typeKey: UUID, versionId: Long): PokedexType? = store.findEntryInVersion(typeKey, versionId)

    override fun findExistingKeys(typeKeys: Set<UUID>, versionId: Long): Set<UUID> =
        store.findExistingEntryKeys(typeKeys, versionId)

    @Transactional
    override fun markAbsent(typeKey: UUID, versionId: Long) = store.markAbsent(typeKey, versionId)

    @Transactional
    override fun clearAbsence(typeKey: UUID, versionId: Long) = store.clearAbsence(typeKey, versionId)

    @Transactional
    override fun applyRoster(typeKeys: Set<UUID>, versionId: Long): VersionRosterUpdateResult =
        store.applyEntryRoster(typeKeys, versionId)
}
