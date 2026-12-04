package com.pokebase.api.pokedex.item.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.item.domain.PokedexItemTranslation
import com.pokebase.api.pokedex.item.domain.PokedexItem
import com.pokebase.api.pokedex.item.domain.PokedexItemRepository
import com.pokebase.api.pokedex.item.domain.values.PokedexItemCategory
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.pokedexVersion
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceException
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@JpaIntegrationTest
@Transactional
class JpaPokedexItemRepositoryTests @Autowired constructor(
    private val repository: PokedexItemRepository,
    private val versions: PokedexVersionRepository,
    private val entityManager: EntityManager,
) {
    @Test
    fun `inherits translated effects and isolates branch overrides`() {
        val latest = versions.save(pokedexVersion("최신 기준"))
        val fourth = versions.save(pokedexVersion("4세대", latest.id))
        val third = versions.save(pokedexVersion("3세대", fourth.id))
        val champions = versions.save(pokedexVersion("챔피언스", latest.id))
        val patch = versions.save(pokedexVersion("챔피언스 업데이트 2", champions.id))
        val key = UUID.randomUUID()
        val baseline = repository.save(item(key, latest.id, "최대 HP의 1/4 회복"))
        val historical = repository.save(item(key, third.id, "HP 30 회복"))
        val patched = repository.save(item(key, patch.id, "변경 효과"))
        entityManager.flush()
        entityManager.clear()

        val inherited = repository.findInVersion(key, fourth.id)
        assertEquals(baseline.id, inherited?.id)
        assertEquals("최대 HP의 1/4 회복", inherited?.descriptionIn("ko"))
        assertEquals("Sitrus Berry", inherited?.nameIn("en"))
        assertEquals("English effect", inherited?.descriptionIn("en"))
        assertEquals("자뭉열매", inherited?.nameIn("ko"))
        assertEquals("オボンのみ", inherited?.nameIn("ja"))
        assertEquals("日本語の効果説明", inherited?.descriptionIn("ja"))
        assertEquals(PokedexItemCategory.BERRY, inherited?.category)
        assertEquals(historical.id, repository.findInVersion(key, third.id)?.id)
        assertEquals("HP 30 회복", repository.findById(historical.id)?.descriptionIn("ko"))
        assertEquals(baseline.id, repository.findInVersion(key, champions.id)?.id)
        assertEquals(patched.id, repository.findInVersion(key, patch.id)?.id)
        assertNull(repository.findInVersion(UUID.randomUUID(), third.id))
        assertNull(repository.findById(UUID.randomUUID()))
    }

    @Test
    fun `baseline edits reach inheritors but do not replace explicit overrides`() {
        val root = versions.save(pokedexVersion("최신 기준"))
        val inherited = versions.save(pokedexVersion("상속 버전", root.id))
        val overridden = versions.save(pokedexVersion("덮어쓴 버전", root.id))
        val key = UUID.randomUUID()
        val baseline = repository.save(item(key, root.id, "기존 설명"))
        repository.save(item(key, overridden.id, "별도 설명"))
        entityManager.flush()
        entityManager.clear()

        val managed = requireNotNull(repository.findById(baseline.id))
        managed.rename("en", "Berry")
        managed.rename("ko", "열매")
        managed.changeDescription("ko", "수정 설명")
        managed.removeTranslation("ja")
        entityManager.flush()
        entityManager.clear()
        val updated = repository.findInVersion(key, inherited.id)
        assertEquals("Berry", updated?.nameIn("en"))
        assertEquals("열매", updated?.nameIn("ko"))
        assertNull(updated?.nameIn("ja"))
        assertEquals("수정 설명", repository.findInVersion(key, inherited.id)?.descriptionIn("ko"))
        assertEquals("별도 설명", repository.findInVersion(key, overridden.id)?.descriptionIn("ko"))
    }

    @Test
    fun `rejects duplicate item definitions in the same version`() {
        val version = versions.save(pokedexVersion("최신 기준"))
        val key = UUID.randomUUID()
        repository.save(item(key, version.id))
        entityManager.flush()
        assertFailsWith<PersistenceException> {
            repository.save(item(key, version.id))
            entityManager.flush()
        }
    }

    private fun item(key: UUID, versionId: UUID, description: String = "효과 설명") = PokedexItem(
        itemKey = key,
        versionId = versionId,
        category = PokedexItemCategory.BERRY,
        translations = listOf(
            PokedexItemTranslation("en", "Sitrus Berry", "English effect"),
            PokedexItemTranslation("ko", "자뭉열매", description),
            PokedexItemTranslation("ja", "オボンのみ", "日本語の効果説明"),
        ),
    )
}
