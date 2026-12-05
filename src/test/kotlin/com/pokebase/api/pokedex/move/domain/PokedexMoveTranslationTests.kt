package com.pokebase.api.pokedex.move.domain

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.version.domain.PokedexVersion
import com.pokebase.api.pokedex.version.pokedexVersion
import jakarta.persistence.EntityManager
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@JpaIntegrationTest
@Transactional
class PokedexMoveTranslationTests @Autowired constructor(private val entityManager: EntityManager, private val repository: PokedexMoveRepository) {
    @Test
    fun `persists names and descriptions for each language and inherited version`() {
        val translations = mutableListOf(
            PokedexMoveTranslation("en", "Test move", "English description"),
            PokedexMoveTranslation("ko", "테스트 기술", "한국어 설명"),
            PokedexMoveTranslation("ja", "テスト技", "日本語の説明"),
        )
        val original = move(translations)
        val revised = move(listOf(PokedexMoveTranslation("en", "Revised move")), original.moveKey, version = pokedexVersion("과거 버전", original.versionId))
        translations.clear()
        entityManager.persist(original)
        entityManager.persist(revised)
        entityManager.flush()
        entityManager.clear()

        val loaded = entityManager.find(PokedexMove::class.java, original.id)
        assertEquals("Test move", loaded.nameIn("en"))
        assertEquals("테스트 기술", loaded.nameIn("ko"))
        assertEquals("テスト技", loaded.nameIn("ja"))
        assertEquals("English description", loaded.descriptionIn("en"))
        assertEquals("한국어 설명", loaded.descriptionIn("ko"))
        assertEquals("日本語の説明", loaded.descriptionIn("ja"))
        val updated = requireNotNull(repository.findInVersion(original.moveKey, revised.versionId))
        assertEquals("Revised move", updated.nameIn("en"))
        assertEquals("", updated.descriptionIn("en"))
        assertNull(updated.nameIn("ko"))
        assertNull(updated.descriptionIn("ko"))
        val inheriting = pokedexVersion("상속만 하는 버전", original.versionId)
        entityManager.persist(inheriting)
        entityManager.flush()
        entityManager.clear()
        assertEquals(original.id, repository.findInVersion(original.moveKey, inheriting.id)?.id)
        assertNull(repository.findInVersion(UUID.randomUUID(), inheriting.id))
    }

    private fun move(
        translations: List<PokedexMoveTranslation>,
        key: UUID = UUID.randomUUID(),
        version: PokedexVersion = pokedexVersion("최신 기준"),
    ): PokedexMove {
        entityManager.persist(version)
        return PokedexMove(
            moveKey = key,
            versionId = version.id,
            translations = translations,
            typeKey = UUID.randomUUID(),
            category = PokedexMove.Category.SPECIAL,
        )
    }
}
