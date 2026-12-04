package com.pokebase.api.pokedex.domain.translation

import com.pokebase.api.common.domain.BaseEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

class PokedexTranslationRulesTests {

    @Test
    fun `copies translations for each owner`() {
        val sourceTranslations = copyTranslations(listOf(SampleTranslation("en", "Fire", "Hot")))
        val copiedTranslations = copyTranslations(sourceTranslations)

        assertNotSame(sourceTranslations.single(), copiedTranslations.single())
        assertNull(sourceTranslations.single().id)
        assertNull(copiedTranslations.single().id)

        copiedTranslations.single().renameTranslation("Flame")
        copiedTranslations.single().changeTranslationDescription("Warm")

        assertEquals("Fire", sourceTranslations.single().translatedName)
        assertEquals("Hot", sourceTranslations.single().translatedDescription)
    }

    @Test
    fun `copies an added translation without changing the original`() {
        val sourceTranslations = copyTranslations(
            listOf(SampleTranslation("en", "Fire"), SampleTranslation("ko", "불꽃", "뜨겁다")),
        )
        val copiedTranslations = copyTranslations(listOf(SampleTranslation("en", "Flame")))
        val koreanTranslation = sourceTranslations.single { it.localeCode == "ko" }

        PokedexTranslationRules.addTranslation(copiedTranslations, emptyList(), koreanTranslation)
        copiedTranslations.single { it.localeCode == "ko" }.renameTranslation("화염")

        assertEquals("불꽃", koreanTranslation.translatedName)
        assertNull(koreanTranslation.id)
        assertEquals("뜨겁다", copiedTranslations.single { it.localeCode == "ko" }.translatedDescription)
    }

    @Test
    fun `restores a removed translation with new content`() {
        val entries = mutableListOf(
            SampleTranslation("en", "Fire", id = 1L),
            SampleTranslation("ko", "불꽃", "뜨겁다", id = 2L),
        )
        val removedTranslations = PokedexTranslationRules.removeTranslation(entries, "ko")

        PokedexTranslationRules.addTranslation(
            entries,
            removedTranslations,
            SampleTranslation("ko", "화염"),
        )

        assertSame(removedTranslations.single(), entries.single { it.localeCode == "ko" })
        assertEquals(2L, removedTranslations.single().id)
        assertEquals("화염", removedTranslations.single().translatedName)
        assertEquals("", removedTranslations.single().translatedDescription)
    }

    private fun copyTranslations(
        translations: List<SampleTranslation>,
    ): MutableList<SampleTranslation> {
        PokedexTranslationRules.validateTranslations(translations)
        return translations.mapTo(mutableListOf()) { it.copyAsNewTranslation() }
    }

    private class SampleTranslation(
        override val localeCode: String,
        override var translatedName: String,
        override var translatedDescription: String = "",
        val id: Long? = null,
    ) : BaseEntity(), PokedexTranslation<SampleTranslation>, TranslationDescription {
        override fun copyAsNewTranslation() =
            SampleTranslation(
                localeCode,
                translatedName,
                translatedDescription,
            )

        override fun renameTranslation(translatedName: String) {
            this.translatedName = translatedName
        }

        override fun changeTranslationDescription(translatedDescription: String) {
            this.translatedDescription = translatedDescription
        }
    }
}
