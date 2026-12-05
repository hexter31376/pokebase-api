package com.pokebase.api.pokedex.item.domain

import com.pokebase.api.pokedex.item.domain.values.PokedexItemCategory
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PokedexItemDomainTests {
    @Test
    fun `copies translations and returns null for unavailable text`() {
        val names = mutableListOf(PokedexItemTranslation("en", "Berry"))
        val item = item(names)
        names.clear()

        assertEquals("Berry", item.nameIn("en"))
        assertEquals(1, item.translations.size)
        assertEquals("", item.descriptionIn("en"))
        assertNull(item.nameIn("ko"))
        assertNull(item.descriptionIn("ja"))
    }

    private fun item(
        translations: List<PokedexItemTranslation> = listOf(PokedexItemTranslation("en", "Berry")),
    ) = PokedexItem(UUID.randomUUID(), UUID.randomUUID(), PokedexItemCategory.BERRY, translations)
}
