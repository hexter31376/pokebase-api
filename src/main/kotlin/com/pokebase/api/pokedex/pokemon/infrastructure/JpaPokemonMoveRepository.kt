package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.pokedex.move.domain.PokedexMoveRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonMove
import com.pokebase.api.pokedex.pokemon.domain.PokemonMoveRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokemonMoveRepository(
    private val entityManager: EntityManager,
    private val pokemons: PokemonRepository,
    private val moves: PokedexMoveRepository,
) : PokemonMoveRepository {
    override fun findInVersion(pokemonKey: UUID, versionId: UUID): List<PokemonMove> {
        val pokemon = pokemons.findInVersion(pokemonKey, versionId) ?: return emptyList()
        val entries = entityManager.createQuery(
            "select r from PokemonMove r where r.pokemonId = :pokemonId",
            PokemonMove::class.java,
        )
            .setParameter("pokemonId", pokemon.id)
            .resultList
        val existingKeys = moves.findExistingKeys(entries.map { it.moveKey }.toSet(), versionId)
        return entries
            .filter { it.moveKey in existingKeys }
            .sortedWith(compareBy({ it.method }, { it.level }))
    }
}
