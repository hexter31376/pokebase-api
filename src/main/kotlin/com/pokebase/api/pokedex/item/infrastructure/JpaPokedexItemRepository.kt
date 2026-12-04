package com.pokebase.api.pokedex.item.infrastructure

import com.pokebase.api.pokedex.item.domain.PokedexItem
import com.pokebase.api.pokedex.item.domain.PokedexItemRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokedexItemRepository(stores: VersionedEntryStoreFactory) : PokedexItemRepository {
    private val store = stores.create(VersionAbsence.Kind.ITEM, PokedexItem::class.java, "itemKey")

    @Transactional
    override fun save(item: PokedexItem): PokedexItem = store.save(item, item.itemKey, item.versionId)

    override fun findById(id: UUID): PokedexItem? = store.findById(id)

    override fun findInVersion(itemKey: UUID, versionId: UUID): PokedexItem? = store.findInVersion(itemKey, versionId)

    @Transactional
    override fun markAbsent(itemKey: UUID, versionId: UUID) = store.markAbsent(itemKey, versionId)

    @Transactional
    override fun clearAbsence(itemKey: UUID, versionId: UUID) = store.clearAbsence(itemKey, versionId)

    @Transactional
    override fun applyRoster(itemKeys: Set<UUID>, versionId: UUID): RosterResult =
        store.applyRoster(itemKeys, versionId)
}
