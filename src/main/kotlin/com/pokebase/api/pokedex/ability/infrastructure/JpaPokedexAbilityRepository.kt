package com.pokebase.api.pokedex.ability.infrastructure

import com.pokebase.api.pokedex.ability.domain.PokedexAbility
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityRepository
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence.PokedexEntryKind
import com.pokebase.api.pokedex.version.domain.VersionRosterUpdateResult
import com.pokebase.api.pokedex.version.infrastructure.VersionedPokedexEntryStoreFactory
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokedexAbilityRepository(stores: VersionedPokedexEntryStoreFactory) : PokedexAbilityRepository {
    private val store = stores.create(PokedexEntryKind.ABILITY, PokedexAbility::class.java, "abilityKey")

    @Transactional
    override fun save(ability: PokedexAbility): PokedexAbility = store.save(ability, ability.abilityKey, ability.versionId)

    override fun findById(id: Long): PokedexAbility? = store.findEntryById(id)

    override fun findInVersion(abilityKey: UUID, versionId: Long): PokedexAbility? =
        store.findEntryInVersion(abilityKey, versionId)

    override fun findExistingKeys(abilityKeys: Set<UUID>, versionId: Long): Set<UUID> =
        store.findExistingEntryKeys(abilityKeys, versionId)

    @Transactional
    override fun markAbsent(abilityKey: UUID, versionId: Long) = store.markAbsent(abilityKey, versionId)

    @Transactional
    override fun clearAbsence(abilityKey: UUID, versionId: Long) = store.clearAbsence(abilityKey, versionId)

    @Transactional
    override fun applyRoster(abilityKeys: Set<UUID>, versionId: Long): VersionRosterUpdateResult =
        store.applyEntryRoster(abilityKeys, versionId)
}
