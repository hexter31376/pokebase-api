package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.pokedex.ability.domain.PokedexAbilityRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonAbility
import com.pokebase.api.pokedex.pokemon.domain.PokemonAbilityRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokemonAbilityRepository(
    private val entityManager: EntityManager,
    private val pokemons: PokemonRepository,
    private val abilities: PokedexAbilityRepository,
) : PokemonAbilityRepository {
    override fun findInVersion(pokemonKey: UUID, versionId: UUID): List<PokemonAbility> {
        val pokemon = pokemons.findInVersion(pokemonKey, versionId) ?: return emptyList()
        val relations = entityManager.createQuery(
            "select r from PokemonAbility r where r.pokemonId = :pokemonId",
            PokemonAbility::class.java,
        )
            .setParameter("pokemonId", pokemon.id)
            .resultList
        val existingKeys = abilities.findExistingKeys(relations.map { it.abilityKey }.toSet(), versionId)
        return relations
            .filter { it.abilityKey in existingKeys }
            .sortedBy { it.slot }
    }
}
