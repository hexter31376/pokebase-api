package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.ability.domain.PokedexAbility
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityRepository
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTranslation
import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeTranslation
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

@JpaIntegrationTest
@Transactional
class VersionedEntryIdentityTests @Autowired constructor(
    private val versions: PokedexVersionRepository,
    private val types: PokedexTypeRepository,
    private val abilities: PokedexAbilityRepository,
    private val entityManager: EntityManager,
) {
    private val key = UUID.randomUUID()
    private val parentId by lazy { requireNotNull(versions.save(pokedexVersion("부모")).id) }
    private val childId by lazy { requireNotNull(versions.save(pokedexVersion("자식", parentId)).id) }

    @Test
    fun `rejects reusing an id for another version or key`() {
        val stored = types.save(type(parentId, "Fire"))

        for (clearContext in listOf(false, true)) {
            if (clearContext) flushAndClear()
            assertFailsWith<InvalidDataAccessApiUsageException> { types.save(type(childId, "Child", stored.id)) }
            assertFailsWith<InvalidDataAccessApiUsageException> {
                types.save(PokedexType(UUID.randomUUID(), parentId, "water", names("Other"), pokedexTypeId = stored.id))
            }
        }

        flushAndClear()
        assertEquals("Fire", types.findInVersion(key, parentId)?.translatedNameIn("en"))
        assertEquals("Fire", types.findInVersion(key, childId)?.translatedNameIn("en"))
    }

    @Test
    fun `rejects reusing an id of a different definition even when the version already has one`() {
        val parent = types.save(type(parentId, "Fire"))
        types.save(type(childId, "Flame"))

        assertFailsWith<InvalidDataAccessApiUsageException> { types.save(type(childId, "Child", parent.id)) }

        flushAndClear()
        assertEquals("Fire", types.findInVersion(key, parentId)?.translatedNameIn("en"))
        assertEquals("Flame", types.findInVersion(key, childId)?.translatedNameIn("en"))
    }

    @Test
    fun `keeps creation times when saving a rebuilt entry`() {
        val stored = types.save(type(parentId, "Fire"))
        val createdAt = assertNotNull(stored.createdAt)
        val translatedAt = assertNotNull(stored.translations.single().createdAt)

        val rebuilt = PokedexType(key, parentId, "fire", names("Flame") + PokedexTypeTranslation("ko", "불꽃"), pokedexTypeId = stored.id)
        val saved = types.save(rebuilt)

        assertEquals("Flame", saved.translatedNameIn("en"))
        assertEquals(createdAt, saved.createdAt)
        assertEquals(translatedAt, saved.translations.single { it.localeCode == "en" }.createdAt)
        assertNotNull(saved.translations.single { it.localeCode == "ko" }.createdAt)
        assertEquals(createdAt, types.findInVersion(key, parentId)?.createdAt)
    }

    @Test
    fun `defines a child version from stored translations without changing the parent`() {
        val parent = abilities.save(
            PokedexAbility(key, parentId, "blaze", listOf(PokedexAbilityTranslation("en", "Blaze", "Powers up Fire moves."))),
        )
        flushAndClear()
        val stored = assertNotNull(abilities.findById(requireNotNull(parent.id)))

        val child = abilities.save(PokedexAbility(key, childId, "blaze", stored.translations))
        child.renameTranslation("en", "Child Blaze")
        child.changeTranslationDescription("en", "Changed")
        flushAndClear()

        val reloaded = assertNotNull(abilities.findInVersion(key, parentId))
        assertEquals("Blaze", reloaded.translatedNameIn("en"))
        assertEquals("Powers up Fire moves.", reloaded.translatedDescriptionIn("en"))
        assertEquals("Child Blaze", abilities.findInVersion(key, childId)?.translatedNameIn("en"))
    }

    private fun flushAndClear() {
        entityManager.flush()
        entityManager.clear()
    }

    private fun names(english: String) = listOf(PokedexTypeTranslation("en", english))

    private fun type(versionId: Long, english: String, id: Long? = null) =
        PokedexType(key, versionId, "fire", names(english), pokedexTypeId = id)
}
