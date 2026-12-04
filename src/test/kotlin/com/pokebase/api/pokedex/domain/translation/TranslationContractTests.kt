package com.pokebase.api.pokedex.domain.translation

import com.pokebase.api.pokedex.ability.domain.PokedexAbility
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTranslation
import com.pokebase.api.pokedex.item.domain.PokedexItem
import com.pokebase.api.pokedex.item.domain.PokedexItemTranslation
import com.pokebase.api.pokedex.item.domain.values.PokedexItemCategory
import com.pokebase.api.pokedex.move.domain.PokedexMove
import com.pokebase.api.pokedex.move.domain.PokedexMoveTranslation
import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonTranslation
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonBaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonFormCategory
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeTranslation
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

// 엔티티마다 직접 구현하는 번역 규칙이 누락되지 않았는지 확인한다.
class TranslationContractTests {
    @Test
    fun `type follows the translation contract`() =
        assertTranslated(::PokedexTypeTranslation, ::type)

    @Test
    fun `pokemon follows the translation contract`() =
        assertTranslated(::PokemonTranslation, ::pokemon)

    @Test
    fun `move follows the translation contract`() {
        assertTranslated({ locale, name -> PokedexMoveTranslation(locale, name) }, ::move)
        assertDescribed(::PokedexMoveTranslation, ::move)
    }

    @Test
    fun `item follows the translation contract`() {
        assertTranslated({ locale, name -> PokedexItemTranslation(locale, name) }, ::item)
        assertDescribed(::PokedexItemTranslation, ::item)
    }

    @Test
    fun `ability follows the translation contract`() {
        assertTranslated({ locale, name -> PokedexAbilityTranslation(locale, name) }, ::ability)
        assertDescribed(::PokedexAbilityTranslation, ::ability)
    }

    private fun <T : PokedexTranslation<T>> assertTranslated(
        translation: (String, String) -> T,
        owner: (List<T>) -> TranslatedPokedexEntry<T>,
    ) {
        for (locale in listOf("fr", "EN", "")) {
            assertFailsWith<IllegalArgumentException> { translation(locale, "Name") }
        }
        assertFailsWith<IllegalArgumentException> { translation("en", " ") }
        assertFailsWith<IllegalArgumentException> { owner(emptyList()) }
        assertFailsWith<IllegalArgumentException> { owner(listOf(translation("ko", "이름"))) }
        assertFailsWith<IllegalArgumentException> {
            owner(listOf(translation("en", "First"), translation("en", "Second")))
        }

        val source = mutableListOf(translation("en", "Name"))
        val entity = owner(source)
        source.clear()
        entity.addTranslation(translation("ko", "이름"))
        assertEquals("이름", entity.nameIn("ko"))
        assertFailsWith<IllegalArgumentException> { entity.addTranslation(translation("ko", "중복")) }

        entity.rename("ko", "새 이름")
        assertEquals("새 이름", entity.nameIn("ko"))
        assertFailsWith<IllegalArgumentException> { entity.rename("ko", " ") }
        assertEquals("새 이름", entity.nameIn("ko"))
        assertFailsWith<IllegalArgumentException> { entity.rename("ja", "名前") }

        assertFailsWith<IllegalArgumentException> { entity.removeTranslation("en") }
        entity.removeTranslation("ko")
        assertNull(entity.nameIn("ko"))
        assertEquals(listOf("en"), entity.translations.map { it.locale })
    }

    private fun <T> assertDescribed(
        translation: (String, String, String) -> T,
        owner: (List<T>) -> DescribedPokedexEntry<T>,
    ) where T : PokedexTranslation<T>, T : TranslationDescription {
        assertFailsWith<IllegalArgumentException> { translation("en", "Name", " ") }

        val entity = owner(listOf(translation("en", "Name", "Before")))
        entity.changeDescription("en", "After")
        assertEquals("After", entity.descriptionIn("en"))
        assertFailsWith<IllegalArgumentException> { entity.changeDescription("en", " ") }
        assertEquals("After", entity.descriptionIn("en"))
        assertFailsWith<IllegalArgumentException> { entity.changeDescription("ko", "설명") }
        entity.changeDescription("en", "")
        assertEquals("", entity.descriptionIn("en"))
    }

    private fun ability(translations: List<PokedexAbilityTranslation>) =
        PokedexAbility(UUID.randomUUID(), UUID.randomUUID(), translations)

    private fun type(translations: List<PokedexTypeTranslation>) =
        PokedexType(UUID.randomUUID(), UUID.randomUUID(), translations)

    private fun pokemon(translations: List<PokemonTranslation>) = Pokemon(
        pokemonKey = UUID.randomUUID(),
        versionId = UUID.randomUUID(),
        nationalDexNumber = NationalDexNumber(6),
        baseStats = PokemonBaseStats(78, 84, 78, 109, 85, 100),
        translations = translations,
        formeCategory = PokemonFormCategory.BASE,
    )

    private fun move(translations: List<PokedexMoveTranslation>) = PokedexMove(
        moveKey = UUID.randomUUID(),
        versionId = UUID.randomUUID(),
        translations = translations,
        typeKey = UUID.randomUUID(),
        category = PokedexMove.Category.SPECIAL,
    )

    private fun item(translations: List<PokedexItemTranslation>) =
        PokedexItem(UUID.randomUUID(), UUID.randomUUID(), PokedexItemCategory.BERRY, translations)
}
