package com.pokebase.api.pokedex.domain.translation

import com.pokebase.api.pokedex.ability.domain.Ability
import com.pokebase.api.pokedex.ability.domain.AbilityTranslation
import com.pokebase.api.pokedex.item.domain.Item
import com.pokebase.api.pokedex.item.domain.ItemTranslation
import com.pokebase.api.pokedex.item.domain.values.ItemCategory
import com.pokebase.api.pokedex.move.domain.Move
import com.pokebase.api.pokedex.move.domain.MoveTranslation
import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonTranslation
import com.pokebase.api.pokedex.pokemon.domain.values.BaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.FormeCategory
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.reference.domain.Type
import com.pokebase.api.pokedex.reference.domain.TypeTranslation
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

// 엔티티마다 직접 구현하는 번역 규칙이 누락되지 않았는지 확인한다.
class TranslationContractTests {
    @Test
    fun `type follows the translation contract`() =
        assertTranslated(::TypeTranslation, ::type)

    @Test
    fun `pokemon follows the translation contract`() =
        assertTranslated(::PokemonTranslation, ::pokemon)

    @Test
    fun `move follows the translation contract`() {
        assertTranslated({ locale, name -> MoveTranslation(locale, name) }, ::move)
        assertDescribed(::MoveTranslation, ::move)
    }

    @Test
    fun `item follows the translation contract`() {
        assertTranslated({ locale, name -> ItemTranslation(locale, name) }, ::item)
        assertDescribed(::ItemTranslation, ::item)
    }

    @Test
    fun `ability follows the translation contract`() {
        assertTranslated({ locale, name -> AbilityTranslation(locale, name) }, ::ability)
        assertDescribed(::AbilityTranslation, ::ability)
    }

    private fun <T : Translation<T>> assertTranslated(
        translation: (String, String) -> T,
        owner: (List<T>) -> Translated<T>,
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
        assertFailsWith<IllegalArgumentException> { entity.rename("ja", "名前") }

        assertFailsWith<IllegalArgumentException> { entity.removeTranslation("en") }
        entity.removeTranslation("ko")
        assertNull(entity.nameIn("ko"))
        assertEquals(listOf("en"), entity.translations.map { it.locale })
    }

    private fun <T> assertDescribed(
        translation: (String, String, String) -> T,
        owner: (List<T>) -> Described<T>,
    ) where T : Translation<T>, T : Describable {
        assertFailsWith<IllegalArgumentException> { translation("en", "Name", " ") }

        val entity = owner(listOf(translation("en", "Name", "Before")))
        entity.changeDescription("en", "After")
        assertEquals("After", entity.descriptionIn("en"))
        assertFailsWith<IllegalArgumentException> { entity.changeDescription("en", " ") }
        assertFailsWith<IllegalArgumentException> { entity.changeDescription("ko", "설명") }
        entity.changeDescription("en", "")
        assertEquals("", entity.descriptionIn("en"))
    }

    private fun ability(translations: List<AbilityTranslation>) =
        Ability(UUID.randomUUID(), UUID.randomUUID(), translations)

    private fun type(translations: List<TypeTranslation>) =
        Type(UUID.randomUUID(), UUID.randomUUID(), translations)

    private fun pokemon(translations: List<PokemonTranslation>) = Pokemon(
        pokemonKey = UUID.randomUUID(),
        versionId = UUID.randomUUID(),
        nationalDexNumber = NationalDexNumber(6),
        baseStats = BaseStats(78, 84, 78, 109, 85, 100),
        translations = translations,
        formeCategory = FormeCategory.BASE,
    )

    private fun move(translations: List<MoveTranslation>) = Move(
        moveKey = UUID.randomUUID(),
        versionId = UUID.randomUUID(),
        translations = translations,
        typeKey = UUID.randomUUID(),
        category = Move.Category.SPECIAL,
    )

    private fun item(translations: List<ItemTranslation>) =
        Item(UUID.randomUUID(), UUID.randomUUID(), ItemCategory.BERRY, translations)
}
