package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.pokemon.definedWith
import com.pokebase.api.pokedex.pokemon.domain.PokemonTranslation
import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonBaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonFormCategory
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonDimensions
import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeTranslation
import com.pokebase.api.pokedex.version.domain.PokedexVersion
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
import kotlin.test.assertNull

@JpaIntegrationTest
@Transactional
class JpaPokemonRepositoryTests @Autowired constructor(
    private val repository: PokemonRepository,
    private val types: PokedexTypeRepository,
    private val versions: PokedexVersionRepository,
    private val entityManager: EntityManager,
) {
    private val typeKey = UUID.randomUUID()

    @Test
    fun `inherits latest baseline across parents and prefers nearest override`() {
        val latest = saveRootVersion()
        val fourth = versions.save(pokedexVersion("4세대", latest.id))
        val third = versions.save(pokedexVersion("3세대", fourth.id))
        val champions = versions.save(pokedexVersion("챔피언스", latest.id))
        val key = UUID.randomUUID()
        val baseline = repository.save(pokemon(key, latest.id, speed = 100).definedWith(typeKey))
        val override = repository.save(pokemon(key, fourth.id, speed = 90).definedWith(typeKey))
        repository.save(pokemon(UUID.randomUUID(), third.id, speed = 200).definedWith(typeKey))
        entityManager.flush()
        entityManager.clear()

        assertEquals(baseline.id, repository.findInVersion(key, latest.id)?.id)
        assertEquals(override.id, repository.findInVersion(key, fourth.id)?.id)
        assertEquals(override.id, repository.findInVersion(key, third.id)?.id)
        val inherited = repository.findInVersion(key, champions.id)
        assertEquals(100, inherited?.baseStats?.speed)
        assertEquals("리자몽", inherited?.nameIn("ko"))
        assertEquals("リザードン", inherited?.nameIn("ja"))
        assertEquals(2L, entityManager.createQuery(
            "select count(p) from Pokemon p where p.pokemonKey = :key", Long::class.javaObjectType,
        ).setParameter("key", key).singleResult)
    }

    @Test
    fun `reads unknown dimensions after reloading`() {
        val latest = saveRootVersion()
        val unknown = repository.save(pokemon(UUID.randomUUID(), latest.id).definedWith(typeKey))
        val partial = repository.save(
            pokemon(UUID.randomUUID(), latest.id, dimensions = PokemonDimensions(heightMeters = 1.7))
                .definedWith(typeKey),
        )
        entityManager.flush()
        entityManager.clear()

        assertEquals(PokemonDimensions(), repository.findById(unknown.id)?.dimensions)
        assertEquals(PokemonDimensions(heightMeters = 1.7), repository.findById(partial.id)?.dimensions)
    }

    @Test
    fun `does not inherit from children or unrelated branches`() {
        val latest = saveRootVersion()
        val child = versions.save(pokedexVersion("별도 버전", latest.id))
        val sibling = versions.save(pokedexVersion("다른 버전", latest.id))
        val key = UUID.randomUUID()
        val local = repository.save(pokemon(key, child.id).definedWith(typeKey))
        entityManager.flush()
        entityManager.clear()

        assertEquals(local.id, repository.findById(local.id)?.id)
        assertNull(repository.findInVersion(key, latest.id))
        assertNull(repository.findInVersion(key, sibling.id))
        assertNull(repository.findInVersion(UUID.randomUUID(), child.id))
    }

    @Test
    fun `rejects unknown version instead of treating it as empty data`() {
        assertFailsWith<InvalidDataAccessApiUsageException> {
            repository.findInVersion(UUID.randomUUID(), UUID.randomUUID())
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            repository.save(pokemon(UUID.randomUUID(), UUID.randomUUID()).definedWith(typeKey))
        }
    }

    @Test
    fun `rejects missing parent and reparenting of stored versions`() {
        assertFailsWith<InvalidDataAccessApiUsageException> {
            versions.save(pokedexVersion("없는 부모", UUID.randomUUID()))
        }
        val root = saveRootVersion()
        val child = versions.save(pokedexVersion("과거 버전", root.id))
        assertFailsWith<InvalidDataAccessApiUsageException> {
            versions.save(PokedexVersion(root.code, "잘못된 부모 변경", child.id, root.id))
        }
    }

    @Test
    fun `absence hides inherited pokemon until a descendant defines it again`() {
        val latest = saveRootVersion()
        val fourth = versions.save(pokedexVersion("4세대", latest.id))
        val third = versions.save(pokedexVersion("3세대", fourth.id))
        val remake = versions.save(pokedexVersion("재등장 버전", fourth.id))
        val champions = versions.save(pokedexVersion("챔피언스", latest.id))
        val key = UUID.randomUUID()
        val otherKey = UUID.randomUUID()
        val baseline = repository.save(pokemon(key, latest.id).definedWith(typeKey))
        val other = repository.save(pokemon(otherKey, latest.id).definedWith(typeKey))
        repository.markAbsent(key, fourth.id)
        repository.markAbsent(key, fourth.id)
        val redefined = repository.save(pokemon(key, remake.id).definedWith(typeKey))
        entityManager.flush()
        entityManager.clear()

        assertNull(repository.findInVersion(key, fourth.id))
        assertNull(repository.findInVersion(key, third.id))
        assertEquals(redefined.id, repository.findInVersion(key, remake.id)?.id)
        assertEquals(baseline.id, repository.findInVersion(key, latest.id)?.id)
        assertEquals(baseline.id, repository.findInVersion(key, champions.id)?.id)
        assertEquals(other.id, repository.findInVersion(otherKey, fourth.id)?.id)

        repository.clearAbsence(key, fourth.id)
        repository.clearAbsence(key, fourth.id)
        assertEquals(baseline.id, repository.findInVersion(key, third.id)?.id)
    }

    @Test
    fun `rejects contradictory definitions and absences and unknown versions`() {
        val latest = saveRootVersion()
        val child = versions.save(pokedexVersion("과거 버전", latest.id))
        val key = UUID.randomUUID()
        repository.save(pokemon(key, latest.id).definedWith(typeKey))
        repository.markAbsent(key, child.id)

        assertFailsWith<InvalidDataAccessApiUsageException> { repository.markAbsent(key, latest.id) }
        assertFailsWith<InvalidDataAccessApiUsageException> { repository.save(pokemon(key, child.id).definedWith(typeKey)) }
        assertFailsWith<InvalidDataAccessApiUsageException> { repository.markAbsent(key, UUID.randomUUID()) }
    }

    private fun saveRootVersion() = versions.save(pokedexVersion("최신 기준")).also {
        types.save(PokedexType(typeKey, it.id, listOf(PokedexTypeTranslation("en", "Fire"))))
    }

    private fun pokemon(
        key: UUID,
        versionId: UUID,
        speed: Int = 100,
        dimensions: PokemonDimensions = PokemonDimensions(),
    ) = Pokemon(
        pokemonKey = key,
        versionId = versionId,
        nationalDexNumber = NationalDexNumber(6),
        baseStats = PokemonBaseStats(78, 84, 78, 109, 85, speed),
        translations = listOf(
            PokemonTranslation("en", "Charizard"),
            PokemonTranslation("ko", "리자몽"),
            PokemonTranslation("ja", "リザードン"),
        ),
        formeCategory = PokemonFormCategory.BASE,
        dimensions = dimensions,
    )
}
