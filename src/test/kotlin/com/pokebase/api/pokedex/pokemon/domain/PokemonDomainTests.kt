package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.pokedex.pokemon.domain.values.PokemonAbilitySlotKind
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonBaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonFormCategory
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonDimensions
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PokemonDomainTests {
    private val stats = PokemonBaseStats(78, 84, 78, 109, 85, 100)

    @Test
    fun `keeps all translated names independently of caller collection`() {
        val translations = mutableListOf(
            PokemonTranslation("en", "Charizard"),
            PokemonTranslation("ko", "리자몽"),
            PokemonTranslation("ja", "リザードン"),
        )
        val pokemon = pokemon(translations = translations)
        translations.clear()

        assertEquals(3, pokemon.translations.size)
        assertEquals("Charizard", pokemon.nameIn("en"))
        assertEquals("리자몽", pokemon.nameIn("ko"))
        assertEquals("リザードン", pokemon.nameIn("ja"))
    }

    @Test
    fun `missing translation returns null without replacing it with another language`() {
        assertNull(pokemon().nameIn("ko"))
        assertNull(pokemon().nameIn("ja"))
    }

    @Test
    fun `keeps searchable forme category`() {
        val pokemon = pokemon(
            formeCategory = PokemonFormCategory.REGIONAL,
        )

        assertEquals(PokemonFormCategory.REGIONAL, pokemon.formeCategory)
    }

    @Test
    fun `rejects nonpositive base stats`() {
        assertFailsWith<IllegalArgumentException> { stats.copy(hp = 0) }
        assertFailsWith<IllegalArgumentException> { stats.copy(speed = -1) }
    }

    @Test
    fun `validates type relationship slot`() {
        PokemonType(UUID.randomUUID(), UUID.randomUUID(), 1)
        assertFailsWith<IllegalArgumentException> {
            PokemonType(UUID.randomUUID(), UUID.randomUUID(), 3)
        }
    }

    @Test
    fun `stores ability relationship with a slot`() {
        val relation = PokemonAbilitySlot(
            UUID.randomUUID(),
            UUID.randomUUID(),
            PokemonAbilitySlotKind.HIDDEN_ABILITY,
        )
        assertEquals(PokemonAbilitySlotKind.HIDDEN_ABILITY, relation.slotKind)
    }

    @Test
    fun `stores learning method level and condition without source encoding`() {
        val pokemonId = UUID.randomUUID()
        val moveKey = UUID.randomUUID()
        val event = PokemonMove(pokemonId, moveKey, PokemonMove.Method.EVENT, condition = "배포 이벤트")
        val levelUp = PokemonMove(pokemonId, moveKey, PokemonMove.Method.LEVEL_UP, level = 24)

        assertEquals("배포 이벤트", event.condition)
        assertNull(event.level)
        assertEquals(24, levelUp.level)
    }

    @Test
    fun `requires appropriate level and event condition`() {
        val pokemonId = UUID.randomUUID()
        val moveKey = UUID.randomUUID()
        for (level in listOf(null, 0, 101)) {
            assertFailsWith<IllegalArgumentException> {
                PokemonMove(pokemonId, moveKey, PokemonMove.Method.LEVEL_UP, level = level)
            }
        }
        assertFailsWith<IllegalArgumentException> {
            PokemonMove(pokemonId, moveKey, PokemonMove.Method.EVENT)
        }
        assertFailsWith<IllegalArgumentException> {
            PokemonMove(pokemonId, moveKey, PokemonMove.Method.MACHINE, level = 24)
        }
    }

    @Test
    fun `requires evolution prerequisites and distinct endpoints`() {
        val from = UUID.randomUUID()
        val to = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        assertFailsWith<IllegalArgumentException> { PokemonEvolution(from, from, versionId, PokemonEvolution.Method.OTHER) }
        assertFailsWith<IllegalArgumentException> { PokemonEvolution(from, to, versionId, PokemonEvolution.Method.LEVEL) }
        assertFailsWith<IllegalArgumentException> { PokemonEvolution(from, to, versionId, PokemonEvolution.Method.USE_ITEM) }
        assertFailsWith<IllegalArgumentException> { PokemonEvolution(from, to, versionId, PokemonEvolution.Method.LEVEL_MOVE) }
        assertFailsWith<IllegalArgumentException> { PokemonEvolution(from, to, versionId, PokemonEvolution.Method.OTHER) }

        val itemKey = UUID.randomUUID()
        val evolution = PokemonEvolution(from, to, versionId, PokemonEvolution.Method.USE_ITEM, itemKey = itemKey)
        assertEquals(itemKey, evolution.itemKey)

        val otherEvolution = PokemonEvolution(from, to, versionId, PokemonEvolution.Method.OTHER, condition = "낮에 특정 장소에서 레벨업")
        assertEquals("낮에 특정 장소에서 레벨업", otherEvolution.condition)
    }

    @Test
    fun `requires prerequisites for held item and extra condition evolutions within level range`() {
        val from = UUID.randomUUID()
        val to = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        assertFailsWith<IllegalArgumentException> { PokemonEvolution(from, to, versionId, PokemonEvolution.Method.LEVEL_HOLD) }
        assertFailsWith<IllegalArgumentException> { PokemonEvolution(from, to, versionId, PokemonEvolution.Method.LEVEL_EXTRA) }
        for (level in listOf(0, 101)) {
            assertFailsWith<IllegalArgumentException> {
                PokemonEvolution(from, to, versionId, PokemonEvolution.Method.LEVEL, level = level)
            }
        }
    }

    @Test
    fun `rejects nonpositive dex numbers and invalid dimensions`() {
        assertFailsWith<IllegalArgumentException> { NationalDexNumber(0) }
        for (value in listOf(-0.1, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> { PokemonDimensions(heightMeters = value) }
            assertFailsWith<IllegalArgumentException> { PokemonDimensions(weightKilograms = value) }
        }
        PokemonDimensions(heightMeters = 0.0, weightKilograms = 0.0)
    }

    @Test
    fun `checks the evolution region format`() {
        fun evolution(region: String?) = PokemonEvolution(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), PokemonEvolution.Method.TRADE, region = region,
        )
        assertEquals("alola", evolution("alola").region)
        assertNull(evolution(null).region)
        for (region in listOf("", " ", "Alola", "알로라", "new region", "alola-")) {
            assertFailsWith<IllegalArgumentException>(region) { evolution(region) }
        }
    }

    private fun pokemon(
        translations: List<PokemonTranslation> = listOf(PokemonTranslation("en", "Charizard")),
        formeCategory: PokemonFormCategory = PokemonFormCategory.BASE,
    ): Pokemon = Pokemon(
        pokemonKey = UUID.randomUUID(),
        versionId = UUID.randomUUID(),
        nationalDexNumber = NationalDexNumber(6),
        baseStats = stats,
        translations = translations,
        formeCategory = formeCategory,
    )
}
