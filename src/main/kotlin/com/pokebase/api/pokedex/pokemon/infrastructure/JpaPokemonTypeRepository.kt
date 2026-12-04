package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonType
import com.pokebase.api.pokedex.pokemon.domain.PokemonTypeRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokemonTypeRepository(
    private val entityManager: EntityManager,
    private val pokemons: PokemonRepository,
    private val types: PokedexTypeRepository,
) : PokemonTypeRepository {
    override fun findInVersion(pokemonKey: UUID, versionId: UUID): List<PokemonType> {
        val pokemon = pokemons.findInVersion(pokemonKey, versionId) ?: return emptyList()
        val relations = entityManager.createQuery(
            "select r from PokemonType r where r.pokemonId = :pokemonId",
            PokemonType::class.java,
        )
            .setParameter("pokemonId", pokemon.id)
            .resultList
        val existingKeys = types.findExistingKeys(relations.map { it.typeKey }.toSet(), versionId)
        return relations
            .filter { it.typeKey in existingKeys }
            .sortedBy { it.slot }
    }
}
