package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.pokemon.definedWith
import com.pokebase.api.pokedex.pokemon.domain.Evolution
import com.pokebase.api.pokedex.pokemon.domain.EvolutionDefinition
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
import kotlin.test.assertNotNull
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
        define(child.id, Evolution(from, first, child.id, Evolution.Method.LEVEL, level = 30))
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
        define(child.id, Evolution(from, first, child.id, Evolution.Method.LEVEL, level = 30))
        pokemons.markAbsent(from, child.id)
        flushAndClear()

        assertTrue(evolutions.findFrom(from, child.id).isEmpty())
    }

    @Test
    fun `rejects evolutions of pokemon missing from the version`() {
        saveBaseline()
        pokemons.markAbsent(second, child.id)

        assertFailsWith<InvalidDataAccessApiUsageException> {
            define(child.id, Evolution(from, second, child.id, Evolution.Method.TRADE))
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            val unknown = UUID.randomUUID()
            evolutions.save(
                EvolutionDefinition(
                    unknown,
                    latest.id,
                    listOf(Evolution(unknown, first, latest.id, Evolution.Method.TRADE)),
                ),
            )
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            val unknown = UUID.randomUUID()
            define(unknown, Evolution(from, first, unknown, Evolution.Method.TRADE))
        }
        assertFailsWith<InvalidDataAccessApiUsageException> { evolutions.findFrom(from, UUID.randomUUID()) }
    }

    @Test
    fun `keeps several conditions for one target but rejects identical evolutions`() {
        saveBaseline()
        fun byBeauty() = Evolution(from, first, child.id, Evolution.Method.LEVEL_EXTRA, condition = "아름다움")
        fun byTrade(id: UUID = UUID.randomUUID()) = Evolution(from, first, child.id, Evolution.Method.TRADE, id = id)
        define(child.id, byBeauty(), byTrade())
        flushAndClear()

        assertEquals(2, evolutions.findFrom(from, child.id).size)
        assertFailsWith<IllegalArgumentException> { EvolutionDefinition(from, child.id, listOf(byTrade(), byTrade())) }
        val sharedId = UUID.randomUUID()
        assertFailsWith<IllegalArgumentException> {
            EvolutionDefinition(
                from,
                child.id,
                listOf(byTrade(sharedId), Evolution(from, second, child.id, Evolution.Method.TRADE, id = sharedId)),
            )
        }
    }

    @Test
    fun `replaces the whole set and keeps unchanged rows`() {
        saveBaseline()
        fun toFirst() = Evolution(from, first, child.id, Evolution.Method.LEVEL, level = 30)
        val kept = define(child.id, toFirst(), Evolution(from, second, child.id, Evolution.Method.TRADE))
            .single { it.toPokemonKey == first }
        flushAndClear()

        define(child.id, toFirst(), Evolution(from, second, child.id, Evolution.Method.LEVEL, level = 40))
        flushAndClear()

        val found = evolutions.findFrom(from, child.id)
        assertEquals(kept.id, found.single { it.toPokemonKey == first }.id)
        assertEquals(40, found.single { it.toPokemonKey == second }.level)
        assertEquals(2, found.size)
        assertEquals(20, evolutions.findFrom(from, latest.id).single { it.toPokemonKey == first }.level)
    }

    @Test
    fun `an empty set stops inheritance without hiding the pokemon`() {
        saveBaseline()
        define(child.id)
        flushAndClear()

        assertTrue(evolutions.findFrom(from, child.id).isEmpty())
        assertTrue(evolutions.findFrom(from, grandchild.id).isEmpty())
        assertEquals(2, evolutions.findFrom(from, latest.id).size)
        assertNotNull(pokemons.findInVersion(from, child.id))
        assertNotNull(pokemons.findInVersion(first, child.id))

        define(grandchild.id, Evolution(from, first, grandchild.id, Evolution.Method.TRADE))
        define(grandchild.id)
        flushAndClear()
        assertTrue(evolutions.findFrom(from, grandchild.id).isEmpty())
    }

    @Test
    fun `rejects evolutions of another source or version and ids used elsewhere`() {
        saveBaseline()
        val stored = evolutions.findFrom(from, latest.id).single { it.toPokemonKey == first }

        assertFailsWith<IllegalArgumentException> { EvolutionDefinition(from, child.id, listOf(stored)) }
        assertFailsWith<IllegalArgumentException> { EvolutionDefinition(second, latest.id, listOf(stored)) }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            define(child.id, Evolution(from, first, child.id, Evolution.Method.LEVEL, level = 30, id = stored.id))
        }
        entityManager.clear()
        assertEquals(20, evolutions.findFrom(from, latest.id).single { it.toPokemonKey == first }.level)
    }

    @Test
    fun `does not expose evolutions hidden by an absent source after it is restored`() {
        saveBaseline()
        define(child.id, Evolution(from, first, child.id, Evolution.Method.LEVEL, level = 30))
        pokemons.markAbsent(from, child.id)
        pokemons.save(pokemon(from, grandchild.id).definedWith(typeKey))
        flushAndClear()

        assertTrue(evolutions.findFrom(from, child.id).isEmpty())
        assertTrue(evolutions.findFrom(from, grandchild.id).isEmpty())
    }

    private fun saveBaseline() {
        listOf(from, first, second).forEach { pokemons.save(pokemon(it, latest.id).definedWith(typeKey)) }
        define(
            latest.id,
            Evolution(from, first, latest.id, Evolution.Method.LEVEL, level = 20),
            Evolution(from, second, latest.id, Evolution.Method.TRADE),
        )
    }

    private fun define(versionId: UUID, vararg definitions: Evolution) =
        evolutions.save(EvolutionDefinition(from, versionId, definitions.toList()))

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
