package com.pokebase.api.pokedex.reference.domain

import com.pokebase.api.JpaIntegrationTest
import jakarta.persistence.EntityManager
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@JpaIntegrationTest
@Transactional
class PokedexTypeTranslationTests @Autowired constructor(private val entityManager: EntityManager) {
    @Test
    fun `persists translated names independently of caller collection`() {
        val names = mutableListOf(
            PokedexTypeTranslation("en", "Fire"),
            PokedexTypeTranslation("ko", "불꽃"),
            PokedexTypeTranslation("ja", "ほのお"),
        )
        val type = PokedexType(UUID.randomUUID(), UUID.randomUUID(), names)
        names.clear()
        entityManager.persist(type)
        entityManager.flush()
        entityManager.clear()

        val loaded = entityManager.find(PokedexType::class.java, type.id)
        assertEquals("Fire", loaded.nameIn("en"))
        assertEquals("불꽃", loaded.nameIn("ko"))
        assertEquals("ほのお", loaded.nameIn("ja"))
        assertEquals(3, loaded.translations.size)
    }

    @Test
    fun `returns null for missing translation`() {
        val type = PokedexType(UUID.randomUUID(), UUID.randomUUID(), listOf(PokedexTypeTranslation("en", "Fire")))
        assertNull(type.nameIn("ko"))
        assertNull(type.nameIn("ja"))
    }
}
