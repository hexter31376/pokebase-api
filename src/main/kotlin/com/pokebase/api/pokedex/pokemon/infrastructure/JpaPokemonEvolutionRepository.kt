package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.pokedex.pokemon.domain.PokemonEvolution
import com.pokebase.api.pokedex.pokemon.domain.PokemonEvolutionDefinition
import com.pokebase.api.pokedex.pokemon.domain.PokemonEvolutionRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonEvolutionSet
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.domain.VersionAbsenceRepository
import com.pokebase.api.pokedex.version.domain.VersionInheritance
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokemonEvolutionRepository(
    private val entityManager: EntityManager,
    private val inheritance: VersionInheritance,
    private val absences: VersionAbsenceRepository,
    private val pokemons: PokemonRepository,
) : PokemonEvolutionRepository {
    @Transactional
    override fun save(definition: PokemonEvolutionDefinition): List<PokemonEvolution> {
        val fromPokemonKey = definition.fromPokemonKey
        val versionId = definition.versionId
        inheritance.lockForChange(versionId)
        require(existsInVersion(fromPokemonKey, versionId)) {
            "해당 버전에 없는 포켓몬에는 진화를 저장할 수 없습니다: $fromPokemonKey"
        }
        definition.evolutions.map { it.toPokemonKey }.distinct().forEach {
            require(existsInVersion(it, versionId)) { "해당 버전에 없는 포켓몬으로 진화할 수 없습니다: $it" }
        }
        if (!isDefined(fromPokemonKey, versionId)) {
            entityManager.persist(PokemonEvolutionSet(fromPokemonKey, versionId))
        }
        entityManager.replaceRows(
            existing = definitionsFrom(fromPokemonKey, versionId),
            desired = definition.evolutions,
            isSame = PokemonEvolution::hasSameContentAs,
        )
        return definitionsFrom(fromPokemonKey, versionId)
    }

    override fun findFrom(pokemonKey: UUID, versionId: UUID): List<PokemonEvolution> {
        if (!existsInVersion(pokemonKey, versionId)) return emptyList()
        val definingVersionId = findDefiningVersion(pokemonKey, versionId) ?: return emptyList()
        return definitionsFrom(pokemonKey, definingVersionId).filter { existsInVersion(it.toPokemonKey, versionId) }
    }

    // 진화를 정의한 뒤 포켓몬이 없음으로 표시될 수 있으므로, 없음 표시를 정의보다 먼저 확인한다.
    private fun findDefiningVersion(pokemonKey: UUID, versionId: UUID): UUID? {
        for (candidateId in inheritance.lineageFrom(versionId)) {
            if (absences.exists(VersionAbsence.Kind.POKEMON, pokemonKey, candidateId)) return null
            if (isDefined(pokemonKey, candidateId)) return candidateId
        }
        return null
    }

    private fun isDefined(pokemonKey: UUID, versionId: UUID): Boolean =
        entityManager.createQuery(
            "select s.id from PokemonEvolutionSet s where s.fromPokemonKey = :key and s.versionId = :versionId",
            UUID::class.java,
        )
            .setParameter("key", pokemonKey)
            .setParameter("versionId", versionId)
            .resultList
            .isNotEmpty()

    private fun existsInVersion(pokemonKey: UUID, versionId: UUID): Boolean =
        pokemons.findInVersion(pokemonKey, versionId) != null

    private fun definitionsFrom(pokemonKey: UUID, versionId: UUID): List<PokemonEvolution> =
        entityManager.createQuery(
            "select e from PokemonEvolution e where e.fromPokemonKey = :key and e.versionId = :versionId",
            PokemonEvolution::class.java,
        )
            .setParameter("key", pokemonKey)
            .setParameter("versionId", versionId)
            .resultList
}
