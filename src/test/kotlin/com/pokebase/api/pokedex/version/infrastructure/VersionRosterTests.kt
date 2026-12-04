package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.ability.domain.PokedexAbility
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityRepository
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTranslation
import com.pokebase.api.pokedex.item.domain.PokedexItem
import com.pokebase.api.pokedex.item.domain.PokedexItemRepository
import com.pokebase.api.pokedex.item.domain.PokedexItemTranslation
import com.pokebase.api.pokedex.item.domain.values.PokedexItemCategory
import com.pokebase.api.pokedex.move.domain.PokedexMove
import com.pokebase.api.pokedex.move.domain.PokedexMoveRepository
import com.pokebase.api.pokedex.move.domain.PokedexMoveTranslation
import com.pokebase.api.pokedex.pokemon.definedWith
import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonTranslation
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonBaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonFormCategory
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeTranslation
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.domain.RosterResult
import com.pokebase.api.pokedex.version.pokedexVersion
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@JpaIntegrationTest
@Transactional
class VersionRosterTests @Autowired constructor(
    private val types: PokedexTypeRepository,
    private val abilities: PokedexAbilityRepository,
    private val moves: PokedexMoveRepository,
    private val items: PokedexItemRepository,
    private val pokemons: PokemonRepository,
    private val versions: PokedexVersionRepository,
) {
    private val latest by lazy { versions.save(pokedexVersion("최신 기준")) }
    private val fourth by lazy { versions.save(pokedexVersion("4세대", latest.id)) }
    private val third by lazy { versions.save(pokedexVersion("3세대", fourth.id)) }
    private val kept = UUID.randomUUID()
    private val future = UUID.randomUUID()

    @Test
    fun `marks inherited entries missing from the roster`() {
        saveItems(latest.id, kept, future)

        assertEquals(result(markedAbsent = setOf(future)), items.applyRoster(setOf(kept), fourth.id))
        assertNotNull(items.findInVersion(kept, fourth.id))
        assertNull(items.findInVersion(future, fourth.id))
        assertNull(items.findInVersion(future, third.id))
        assertNotNull(items.findInVersion(future, latest.id))
        assertFailsWith<InvalidDataAccessApiUsageException> { saveItems(fourth.id, future) }
    }

    @Test
    fun `applying the same roster again changes nothing`() {
        saveItems(latest.id, kept, future)
        items.applyRoster(setOf(kept), fourth.id)

        assertEquals(result(), items.applyRoster(setOf(kept), fourth.id))
    }

    @Test
    fun `restores entries returned to the roster`() {
        saveItems(latest.id, kept, future)
        items.applyRoster(setOf(kept), fourth.id)

        assertEquals(result(restored = setOf(future)), items.applyRoster(setOf(kept, future), fourth.id))
        assertNotNull(items.findInVersion(future, fourth.id))
    }

    @Test
    fun `marks entries added to the parent when applied again`() {
        saveItems(latest.id, kept)
        items.applyRoster(setOf(kept), fourth.id)
        saveItems(latest.id, future)
        assertNotNull(items.findInVersion(future, fourth.id))

        assertEquals(result(markedAbsent = setOf(future)), items.applyRoster(setOf(kept), fourth.id))
        assertNull(items.findInVersion(future, fourth.id))
    }

    @Test
    fun `reports roster entries that must be defined in the version`() {
        val onlyInThird = UUID.randomUUID()
        saveItems(latest.id, kept, future)
        items.applyRoster(setOf(kept), fourth.id)

        // 부모에서 이미 없는 항목은 다시 표시하지 않고, 되살리려면 정의가 필요하다.
        assertEquals(
            result(undefined = setOf(future, onlyInThird)),
            items.applyRoster(setOf(kept, future, onlyInThird), third.id),
        )
        saveItems(third.id, future, onlyInThird)
        assertEquals(result(), items.applyRoster(setOf(kept, future, onlyInThird), third.id))
        assertNotNull(items.findInVersion(future, third.id))
    }

    @Test
    fun `rejects rosters contradicting definitions and unknown versions`() {
        saveItems(latest.id, kept)
        saveItems(fourth.id, future)

        assertFailsWith<InvalidDataAccessApiUsageException> { items.applyRoster(setOf(kept), fourth.id) }
        assertFailsWith<InvalidDataAccessApiUsageException> { items.applyRoster(setOf(kept), UUID.randomUUID()) }
        assertNotNull(items.findInVersion(kept, fourth.id))
    }

    @Test
    fun `an empty roster hides every inherited entry`() {
        saveItems(latest.id, kept, future)

        assertEquals(result(markedAbsent = setOf(kept, future)), items.applyRoster(emptySet(), fourth.id))
    }

    @Test
    fun `rejects saving into an old version what its rosters exclude`() {
        val fire = saveType("Fire")
        val fairy = saveType("Fairy")
        val blaze = abilities.save(PokedexAbility(UUID.randomUUID(), latest.id, listOf(PokedexAbilityTranslation("en", "Blaze"))))
        saveMove(kept, fire, latest.id)
        saveMove(future, fairy, latest.id)
        savePokemon(kept, fire, latest.id)
        savePokemon(future, fairy, latest.id)

        types.applyRoster(setOf(fire), fourth.id)
        abilities.applyRoster(emptySet(), fourth.id)
        moves.applyRoster(setOf(kept), fourth.id)
        pokemons.applyRoster(setOf(kept), fourth.id)

        assertNull(types.findInVersion(fairy, fourth.id))
        assertNull(abilities.findInVersion(blaze.abilityKey, fourth.id))
        assertNull(moves.findInVersion(future, fourth.id))
        assertNull(pokemons.findInVersion(future, fourth.id))
        assertFailsWith<InvalidDataAccessApiUsageException> { savePokemon(future, fire, fourth.id) }
        assertFailsWith<InvalidDataAccessApiUsageException> { savePokemon(kept, fairy, fourth.id) }
        assertFailsWith<InvalidDataAccessApiUsageException> { saveMove(kept, fairy, fourth.id) }
        savePokemon(kept, fire, fourth.id)
    }

    private fun result(
        markedAbsent: Set<UUID> = emptySet(),
        restored: Set<UUID> = emptySet(),
        undefined: Set<UUID> = emptySet(),
    ) = RosterResult(markedAbsent, restored, undefined)

    private fun saveItems(versionId: UUID, vararg keys: UUID) = keys.forEach {
        items.save(PokedexItem(it, versionId, PokedexItemCategory.BERRY, listOf(PokedexItemTranslation("en", "Berry"))))
    }

    private fun saveType(name: String) =
        types.save(PokedexType(UUID.randomUUID(), latest.id, listOf(PokedexTypeTranslation("en", name)))).typeKey

    private fun saveMove(key: UUID, typeKey: UUID, versionId: UUID) = moves.save(
        PokedexMove(
            moveKey = key,
            versionId = versionId,
            translations = listOf(PokedexMoveTranslation("en", "PokedexMove")),
            typeKey = typeKey,
            category = PokedexMove.Category.PHYSICAL,
        ),
    )

    private fun savePokemon(key: UUID, typeKey: UUID, versionId: UUID) = pokemons.save(
        Pokemon(
            pokemonKey = key,
            versionId = versionId,
            nationalDexNumber = NationalDexNumber(1),
            baseStats = PokemonBaseStats(1, 1, 1, 1, 1, 1),
            translations = listOf(PokemonTranslation("en", "Pokemon")),
            formeCategory = PokemonFormCategory.BASE,
        ).definedWith(typeKey),
    )
}
