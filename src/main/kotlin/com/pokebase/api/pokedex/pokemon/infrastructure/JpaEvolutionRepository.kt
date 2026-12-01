package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.pokedex.pokemon.domain.Evolution
import com.pokebase.api.pokedex.pokemon.domain.EvolutionRepository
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
class JpaEvolutionRepository(
    private val entityManager: EntityManager,
    private val inheritance: VersionInheritance,
    private val absences: VersionAbsenceRepository,
    private val pokemons: PokemonRepository,
) : EvolutionRepository {
    @Transactional
    override fun save(evolution: Evolution): Evolution {
        require(existsInVersion(evolution.fromPokemonKey, evolution.versionId)) {
            "해당 버전에 없는 포켓몬에는 진화를 저장할 수 없습니다: ${evolution.fromPokemonKey}"
        }
        require(existsInVersion(evolution.toPokemonKey, evolution.versionId)) {
            "해당 버전에 없는 포켓몬으로 진화할 수 없습니다: ${evolution.toPokemonKey}"
        }
        val siblings = definitionsFrom(evolution.fromPokemonKey, evolution.versionId).filter { it.id != evolution.id }
        require(siblings.none(evolution::hasSameContentAs)) { "같은 조건의 진화는 중복될 수 없습니다." }
        return entityManager.merge(evolution)
    }

    override fun findFrom(pokemonKey: UUID, versionId: UUID): List<Evolution> {
        if (!existsInVersion(pokemonKey, versionId)) return emptyList()
        return inheritance.resolve(
            versionId,
            isAbsent = { absences.exists(VersionAbsence.Kind.POKEMON, pokemonKey, it) },
            find = { definitionsFrom(pokemonKey, it).ifEmpty { null } },
        )
            .orEmpty()
            .filter { existsInVersion(it.toPokemonKey, versionId) }
    }

    private fun existsInVersion(pokemonKey: UUID, versionId: UUID): Boolean =
        pokemons.findInVersion(pokemonKey, versionId) != null

    private fun definitionsFrom(pokemonKey: UUID, versionId: UUID): List<Evolution> =
        entityManager.createQuery(
            "select e from Evolution e where e.fromPokemonKey = :key and e.versionId = :versionId",
            Evolution::class.java,
        )
            .setParameter("key", pokemonKey)
            .setParameter("versionId", versionId)
            .resultList
}
