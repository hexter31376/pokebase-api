package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.pokedex.ability.domain.AbilityRepository
import com.pokebase.api.pokedex.move.domain.MoveRepository
import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonAbility
import com.pokebase.api.pokedex.pokemon.domain.PokemonDefinition
import com.pokebase.api.pokedex.pokemon.domain.PokemonMove
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonType
import com.pokebase.api.pokedex.reference.domain.TypeRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.infrastructure.VersionedEntryStoreFactory
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokemonRepository(
    private val entityManager: EntityManager,
    private val types: TypeRepository,
    private val abilities: AbilityRepository,
    private val moves: MoveRepository,
    stores: VersionedEntryStoreFactory,
) : PokemonRepository {
    private val store = stores.create(VersionAbsence.Kind.POKEMON, Pokemon::class.java, "pokemonKey")

    @Transactional
    override fun save(definition: PokemonDefinition): Pokemon {
        val pokemon = definition.pokemon
        requireExistingReferences(definition)

        val saved = store.save(pokemon, pokemon.pokemonKey, pokemon.versionId)
        replaceAll(definition.types, PokemonType::hasSameContentAs, saved.id)
        replaceAll(definition.abilities, PokemonAbility::hasSameContentAs, saved.id)
        replaceAll(definition.moves, PokemonMove::hasSameContentAs, saved.id)
        return saved
    }

    override fun findById(id: UUID): Pokemon? = store.findById(id)

    override fun findInVersion(pokemonKey: UUID, versionId: UUID): Pokemon? =
        store.findInVersion(pokemonKey, versionId)

    @Transactional
    override fun markAbsent(pokemonKey: UUID, versionId: UUID) = store.markAbsent(pokemonKey, versionId)

    @Transactional
    override fun clearAbsence(pokemonKey: UUID, versionId: UUID) = store.clearAbsence(pokemonKey, versionId)

    @Transactional
    override fun applyRoster(pokemonKeys: Set<UUID>, versionId: UUID): RosterResult =
        store.applyRoster(pokemonKeys, versionId)

    private fun requireExistingReferences(definition: PokemonDefinition) {
        val versionId = definition.pokemon.versionId
        val typeKeys = definition.types.map { it.typeKey }.toSet()
        requireNoneMissing("타입", typeKeys, types.findExistingKeys(typeKeys, versionId))
        val abilityKeys = definition.abilities.map { it.abilityKey }.toSet()
        requireNoneMissing("특성", abilityKeys, abilities.findExistingKeys(abilityKeys, versionId))
        val moveKeys = definition.moves.map { it.moveKey }.toSet()
        requireNoneMissing("기술", moveKeys, moves.findExistingKeys(moveKeys, versionId))
    }

    private fun requireNoneMissing(label: String, expected: Set<UUID>, existing: Set<UUID>) {
        val missing = expected - existing
        require(missing.isEmpty()) { "해당 버전에 존재하지 않는 $label: $missing" }
    }

    // JPA는 삭제보다 추가를 먼저 실행하므로, 슬롯이 겹치지 않도록 삭제를 먼저 반영한다.
    private inline fun <reified T : Any> replaceAll(desired: List<T>, isSame: (T, T) -> Boolean, pokemonId: UUID) {
        val existing = entityManager.createQuery(
            "select r from ${T::class.simpleName} r where r.pokemonId = :pokemonId",
            T::class.java,
        )
            .setParameter("pokemonId", pokemonId)
            .resultList
        val added = desired.filter { candidate -> existing.none { isSame(it, candidate) } }
        existing
            .filter { stored -> desired.none { isSame(it, stored) } }
            .forEach(entityManager::remove)
        entityManager.flush()
        // 식별자로만 저장하므로, 같은 트랜잭션에서도 연관 객체를 읽을 수 있게 다시 조회한다.
        val saved = added.map(entityManager::merge)
        entityManager.flush()
        saved.forEach(entityManager::refresh)
    }
}
