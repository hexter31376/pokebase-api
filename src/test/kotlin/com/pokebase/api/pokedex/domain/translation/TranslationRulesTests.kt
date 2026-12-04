package com.pokebase.api.pokedex.domain.translation

import com.pokebase.api.common.domain.BaseEntity
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class TranslationRulesTests {
    private val parentId = UUID.randomUUID()
    private val childId = UUID.randomUUID()

    @Test
    fun `copies translations for each owner`() {
        val parent = copyTranslations(parentId, listOf(SampleTranslation("en", "Fire", "Hot")))
        val child = copyTranslations(childId, parent)

        assertNotSame(parent.single(), child.single())
        assertEquals(TranslationRules.idOf(parentId, "en"), parent.single().id)
        assertEquals(TranslationRules.idOf(childId, "en"), child.single().id)

        child.single().rename("Flame")
        child.single().changeDescription("Warm")

        assertEquals("Fire", parent.single().name)
        assertEquals("Hot", parent.single().description)
    }

    @Test
    fun `copies an added translation without changing the original`() {
        val parent = copyTranslations(
            parentId,
            listOf(SampleTranslation("en", "Fire"), SampleTranslation("ko", "불꽃", "뜨겁다")),
        )
        val child = copyTranslations(childId, listOf(SampleTranslation("en", "Flame")))
        val korean = parent.single { it.locale == "ko" }

        TranslationRules.add(childId, child, emptyList(), korean)
        child.single { it.locale == "ko" }.rename("화염")

        assertEquals("불꽃", korean.name)
        assertEquals(TranslationRules.idOf(parentId, "ko"), korean.id)
        assertEquals("뜨겁다", child.single { it.locale == "ko" }.description)
    }

    @Test
    fun `restores a removed translation with new content`() {
        val entries = copyTranslations(
            parentId,
            listOf(SampleTranslation("en", "Fire"), SampleTranslation("ko", "불꽃", "뜨겁다")),
        )
        val removed = TranslationRules.remove(entries, "ko")

        TranslationRules.add(parentId, entries, removed, SampleTranslation("ko", "화염"))

        assertSame(removed.single(), entries.single { it.locale == "ko" })
        assertEquals("화염", removed.single().name)
        assertEquals("", removed.single().description)
    }

    private fun copyTranslations(ownerId: UUID, translations: List<SampleTranslation>): MutableList<SampleTranslation> {
        TranslationRules.validateTranslations(translations)
        return translations.mapTo(mutableListOf()) { it.copyFor(ownerId) }
    }

    private class SampleTranslation(
        override val locale: String,
        override var name: String,
        override var description: String = "",
        val id: UUID = UUID.randomUUID(),
    ) : BaseEntity(), Translation<SampleTranslation>, Describable {
        override fun copyFor(ownerId: UUID) =
            SampleTranslation(locale, name, description, TranslationRules.idOf(ownerId, locale))

        override fun rename(name: String) {
            this.name = name
        }

        override fun changeDescription(description: String) {
            this.description = description
        }
    }
}
