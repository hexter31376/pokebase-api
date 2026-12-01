package com.pokebase.api.pokedex.ability.infrastructure

import com.pokebase.api.pokedex.ability.domain.Ability
import com.pokebase.api.pokedex.ability.domain.AbilityRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaAbilityRepository(stores: VersionedEntryStoreFactory) : AbilityRepository {
    private val store = stores.create(VersionAbsence.Kind.ABILITY, Ability::class.java, "abilityKey")

    @Transactional
    override fun save(ability: Ability): Ability = store.save(ability, ability.abilityKey, ability.versionId)

    override fun findById(id: UUID): Ability? = store.findById(id)

    override fun findInVersion(abilityKey: UUID, versionId: UUID): Ability? = store.findInVersion(abilityKey, versionId)

    override fun findExistingKeys(abilityKeys: Set<UUID>, versionId: UUID): Set<UUID> =
        store.findExistingKeys(abilityKeys, versionId)

    @Transactional
    override fun markAbsent(abilityKey: UUID, versionId: UUID) = store.markAbsent(abilityKey, versionId)

    @Transactional
    override fun clearAbsence(abilityKey: UUID, versionId: UUID) = store.clearAbsence(abilityKey, versionId)

    @Transactional
    override fun applyRoster(abilityKeys: Set<UUID>, versionId: UUID): RosterResult =
        store.applyRoster(abilityKeys, versionId)
}
