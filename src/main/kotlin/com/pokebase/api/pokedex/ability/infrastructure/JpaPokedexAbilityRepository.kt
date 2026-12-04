package com.pokebase.api.pokedex.ability.infrastructure

import com.pokebase.api.pokedex.ability.domain.PokedexAbility
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokedexAbilityRepository(stores: VersionedEntryStoreFactory) : PokedexAbilityRepository {
    private val store = stores.create(VersionAbsence.Kind.ABILITY, PokedexAbility::class.java, "abilityKey")

    @Transactional
    override fun save(ability: PokedexAbility): PokedexAbility = store.save(ability, ability.abilityKey, ability.versionId)

    override fun findById(id: UUID): PokedexAbility? = store.findById(id)

    override fun findInVersion(abilityKey: UUID, versionId: UUID): PokedexAbility? = store.findInVersion(abilityKey, versionId)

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
