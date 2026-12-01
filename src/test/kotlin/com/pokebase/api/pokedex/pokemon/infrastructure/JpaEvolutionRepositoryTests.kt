package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.pokemon.definedWith
import com.pokebase.api.pokedex.pokemon.domain.Evolution
import com.pokebase.api.pokedex.pokemon.domain.EvolutionRepository
import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonTranslation
import com.pokebase.api.pokedex.pokemon.domain.values.BaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.FormeCategory
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.reference.domain.Type
import com.pokebase.api.pokedex.reference.domain.TypeRepository
import com.pokebase.api.pokedex.reference.domain.TypeTranslation
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.pokedexVersion
import jakarta.persistence.EntityManager
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@JpaIntegrationTest
@Transactional
class JpaEvolutionRepositoryTests @Autowired constructor(
    private val evolutions: EvolutionRepository,
    private val pokemons: PokemonRepository,
    private val types: TypeRepository,
    private val versions: PokedexVersionRepository,
    private val entityManager: EntityManager,
) {
    private val typeKey = UUID.randomUUID()

    private val from = UUID.randomUUID()
    private val first = UUID.randomUUID()
    private val second = UUID.randomUUID()
    private val latest by lazy {
        versions.save(pokedexVersion("최신 기준")).also {
            types.save(Type(typeKey, it.id, listOf(TypeTranslation("en", "Normal"))))
        }
    }
    private val child by lazy { versions.save(pokedexVersion("과거 버전", latest.id)) }
    private val grandchild by lazy { versions.save(pokedexVersion("더 과거 버전", child.id)) }

    @Test
    fun `inherited evolution points to the target redefined in the requested version`() {
        saveBaseline()
        val redefined = pokemons.save(pokemon(first, child.id).definedWith(typeKey))
        flushAndClear()

        val inherited = evolutions.findFrom(from, child.id).single { it.toPokemonKey == first }
        assertEquals(redefined.id, pokemons.findInVersion(inherited.toPokemonKey, child.id)?.id)
    }

    @Test
    fun `nearest version replaces all inherited evolutions`() {
        saveBaseline()
        evolutions.save(Evolution(from, first, child.id, Evolution.Method.LEVEL, level = 30))
        flushAndClear()

        assertEquals(listOf(first), evolutions.findFrom(from, grandchild.id).map { it.toPokemonKey })
        assertEquals(30, evolutions.findFrom(from, grandchild.id).single().level)
        assertEquals(setOf(first, second), evolutions.findFrom(from, latest.id).map { it.toPokemonKey }.toSet())
    }

    @Test
    fun `excludes absent targets and stops at an absent source`() {
        saveBaseline()
        pokemons.markAbsent(second, child.id)
        flushAndClear()
        assertEquals(listOf(first), evolutions.findFrom(from, child.id).map { it.toPokemonKey })

        pokemons.markAbsent(from, child.id)
        pokemons.save(pokemon(from, grandchild.id).definedWith(typeKey))
        flushAndClear()
        assertTrue(evolutions.findFrom(from, child.id).isEmpty())
        assertTrue(evolutions.findFrom(from, grandchild.id).isEmpty())
        assertEquals(2, evolutions.findFrom(from, latest.id).size)
    }

    @Test
    fun `hides evolutions when their source is marked absent afterwards`() {
        saveBaseline()
        evolutions.save(Evolution(from, first, child.id, Evolution.Method.LEVEL, level = 30))
        pokemons.markAbsent(from, child.id)
        flushAndClear()

        assertTrue(evolutions.findFrom(from, child.id).isEmpty())
    }

    @Test
    fun `rejects evolutions of pokemon missing from the version`() {
        saveBaseline()
        pokemons.markAbsent(second, child.id)

        assertFailsWith<InvalidDataAccessApiUsageException> {
            evolutions.save(Evolution(from, second, child.id, Evolution.Method.TRADE))
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            evolutions.save(Evolution(UUID.randomUUID(), first, latest.id, Evolution.Method.TRADE))
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            evolutions.save(Evolution(from, first, UUID.randomUUID(), Evolution.Method.TRADE))
        }
        assertFailsWith<InvalidDataAccessApiUsageException> { evolutions.findFrom(from, UUID.randomUUID()) }
    }

    @Test
    fun `keeps several conditions for one target but rejects identical evolutions`() {
        saveBaseline()
        fun byBeauty(id: UUID = UUID.randomUUID()) =
            Evolution(from, first, child.id, Evolution.Method.LEVEL_EXTRA, condition = "아름다움", id = id)
        val saved = evolutions.save(byBeauty())
        evolutions.save(Evolution(from, first, child.id, Evolution.Method.TRADE))
        flushAndClear()

        assertEquals(2, evolutions.findFrom(from, child.id).size)
        assertFailsWith<InvalidDataAccessApiUsageException> { evolutions.save(byBeauty()) }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            evolutions.save(Evolution(from, first, child.id, Evolution.Method.TRADE))
        }
        evolutions.save(byBeauty(saved.id))
        flushAndClear()
        assertEquals(2, evolutions.findFrom(from, child.id).size)
    }

    private fun saveBaseline() {
        listOf(from, first, second).forEach { pokemons.save(pokemon(it, latest.id).definedWith(typeKey)) }
        evolutions.save(Evolution(from, first, latest.id, Evolution.Method.LEVEL, level = 20))
        evolutions.save(Evolution(from, second, latest.id, Evolution.Method.TRADE))
    }

    private fun flushAndClear() {
        entityManager.flush()
        entityManager.clear()
    }

    private fun pokemon(key: UUID, versionId: UUID) = Pokemon(
        pokemonKey = key,
        versionId = versionId,
        nationalDexNumber = NationalDexNumber(1),
        baseStats = BaseStats(1, 1, 1, 1, 1, 1),
        translations = listOf(PokemonTranslation("en", "Pokemon")),
        formeCategory = FormeCategory.BASE,
    )
}
