package com.pokebase.api.pokedex.reference.infrastructure

import com.pokebase.api.pokedex.reference.domain.Type
import com.pokebase.api.pokedex.reference.domain.TypeRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaTypeRepository(stores: VersionedEntryStoreFactory) : TypeRepository {
    private val store = stores.create(VersionAbsence.Kind.TYPE, Type::class.java, "typeKey")

    @Transactional
    override fun save(type: Type): Type = store.save(type, type.typeKey, type.versionId)

    override fun findById(id: UUID): Type? = store.findById(id)

    override fun findInVersion(typeKey: UUID, versionId: UUID): Type? = store.findInVersion(typeKey, versionId)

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
