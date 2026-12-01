package com.pokebase.api.pokedex.item.infrastructure

import com.pokebase.api.pokedex.item.domain.Item
import com.pokebase.api.pokedex.item.domain.ItemRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaItemRepository(stores: VersionedEntryStoreFactory) : ItemRepository {
    private val store = stores.create(VersionAbsence.Kind.ITEM, Item::class.java, "itemKey")

    @Transactional
    override fun save(item: Item): Item = store.save(item, item.itemKey, item.versionId)

    override fun findById(id: UUID): Item? = store.findById(id)

    override fun findInVersion(itemKey: UUID, versionId: UUID): Item? = store.findInVersion(itemKey, versionId)

    @Transactional
    override fun markAbsent(itemKey: UUID, versionId: UUID) = store.markAbsent(itemKey, versionId)

    @Transactional
    override fun clearAbsence(itemKey: UUID, versionId: UUID) = store.clearAbsence(itemKey, versionId)

    @Transactional
    override fun applyRoster(itemKeys: Set<UUID>, versionId: UUID): RosterResult =
        store.applyRoster(itemKeys, versionId)
}
