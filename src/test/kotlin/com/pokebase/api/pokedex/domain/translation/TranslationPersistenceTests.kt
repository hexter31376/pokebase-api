package com.pokebase.api.pokedex.domain.translation

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.item.domain.PokedexItem
import com.pokebase.api.pokedex.item.domain.PokedexItemRepository
import com.pokebase.api.pokedex.item.domain.PokedexItemTranslation
import com.pokebase.api.pokedex.item.domain.values.PokedexItemCategory
import com.pokebase.api.pokedex.move.domain.PokedexMove
import com.pokebase.api.pokedex.move.domain.PokedexMoveRepository
import com.pokebase.api.pokedex.move.domain.PokedexMoveTranslation
import com.pokebase.api.pokedex.pokemon.definedWith
import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonTranslation
import com.pokebase.api.pokedex.pokemon.domain.PokemonType
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonBaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonFormCategory
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeTranslation
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.pokedexVersion
import jakarta.persistence.EntityManager
import org.hibernate.Hibernate
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// 호출자의 트랜잭션 경계가 결과를 바꾸지 않는지 확인하므로 테스트 전체를 트랜잭션으로 감싸지 않는다.
@JpaIntegrationTest
class TranslationPersistenceTests @Autowired constructor(
    private val items: PokedexItemRepository,
    private val moves: PokedexMoveRepository,
    private val pokemons: PokemonRepository,
    private val types: PokedexTypeRepository,
    private val versions: PokedexVersionRepository,
    private val entityManager: EntityManager,
    private val transaction: TransactionTemplate,
) {
    private val typeKey = UUID.randomUUID()

    @Test
    fun `reads translations after the repository transaction ends`() {
        val version = saveRootVersion()
        val item = items.save(item(version.id))
        val move = moves.save(move(version.id))
        val pokemon = pokemons.save(pokemon(version.id).definedWith(typeKey))

        assertEquals("Berry", items.findById(item.id)?.nameIn("en"))
        assertEquals("열매", items.findInVersion(item.itemKey, version.id)?.nameIn("ko"))
        assertEquals("Tackle", moves.findById(move.id)?.nameIn("en"))
        assertEquals("Tackle", moves.findInVersion(move.moveKey, version.id)?.nameIn("en"))
        assertEquals("Charizard", pokemons.findById(pokemon.id)?.nameIn("en"))
        assertEquals("Charizard", pokemons.findInVersion(pokemon.pokemonKey, version.id)?.nameIn("en"))
    }

    @Test
    fun `saving a rebuilt entity updates adds and removes its translations`() {
        val version = saveRootVersion()
        val original = items.save(item(version.id))
        items.save(
            PokedexItem(
                original.itemKey, version.id, PokedexItemCategory.BERRY,
                listOf(PokedexItemTranslation("en", "New berry", "Effect"), PokedexItemTranslation("ja", "きのみ")),
                original.id,
            ),
        )

        val saved = assertNotNull(items.findById(original.id))
        assertEquals("New berry", saved.nameIn("en"))
        assertEquals("Effect", saved.descriptionIn("en"))
        assertEquals("きのみ", saved.nameIn("ja"))
        assertNull(saved.nameIn("ko"))
        assertEquals(
            original.translations.first { it.locale == "en" }.createdAt,
            transaction.execute { entityManager.find(PokedexItem::class.java, original.id).translations.first { it.locale == "en" }.createdAt },
        )
    }

    @Test
    fun `replaces a translation of the same language in one transaction`() {
        val version = saveRootVersion()
        val item = items.save(item(version.id))
        transaction.executeWithoutResult {
            val managed = assertNotNull(items.findById(item.id))
            managed.removeTranslation("ko")
            managed.addTranslation(PokedexItemTranslation("ko", "새 열매", "새 효과"))
        }

        val replaced = assertNotNull(items.findById(item.id))
        assertEquals("새 열매", replaced.nameIn("ko"))
        assertEquals("새 효과", replaced.descriptionIn("ko"))
        assertEquals(2, replaced.translations.size)
    }

    @Test
    fun `replaces a translation after its removal was flushed`() {
        val version = saveRootVersion()
        val item = items.save(item(version.id))
        transaction.executeWithoutResult {
            val managed = assertNotNull(items.findById(item.id))
            managed.removeTranslation("ko")
            entityManager.flush()
            managed.addTranslation(PokedexItemTranslation("ko", "새 열매"))
        }

        assertEquals("새 열매", items.findById(item.id)?.nameIn("ko"))
    }

    @Test
    fun `replaces type and pokemon names in one transaction`() {
        val version = saveRootVersion()
        val pokemon = pokemons.save(pokemon(version.id).definedWith(typeKey))
        val type = types.save(
            PokedexType(UUID.randomUUID(), version.id, listOf(PokedexTypeTranslation("en", "Fire"), PokedexTypeTranslation("ko", "불꽃"))),
        )
        transaction.executeWithoutResult {
            val managedType = entityManager.find(PokedexType::class.java, type.id)
            managedType.removeTranslation("ko")
            managedType.addTranslation(PokedexTypeTranslation("ko", "불"))
            val managedPokemon = assertNotNull(pokemons.findById(pokemon.id))
            managedPokemon.removeTranslation("ko")
            managedPokemon.addTranslation(PokemonTranslation("ko", "새 이름"))
        }

        assertEquals("불", types.findById(type.id)?.nameIn("ko"))
        assertEquals("새 이름", pokemons.findById(pokemon.id)?.nameIn("ko"))
    }

    @Test
    fun `loads lazy associations only when accessed`() {
        val version = saveRootVersion()
        val pokemon = pokemons.save(pokemon(version.id).definedWith(typeKey))
        val relation = PokemonType(pokemon.id, UUID.randomUUID(), 2)
        transaction.executeWithoutResult { entityManager.persist(relation) }

        transaction.executeWithoutResult {
            val loaded = entityManager.find(PokemonType::class.java, relation.id)
            assertFalse(Hibernate.isInitialized(loaded.pokemon))
            assertEquals("Charizard", loaded.pokemon.nameIn("en"))
            assertEquals(100, loaded.pokemon.baseStats.speed)
            assertNotNull(loaded.pokemon.createdAt)
        }
    }

    @Test
    fun `persists empty descriptions and keeps missing translations distinct`() {
        val version = saveRootVersion()
        val savedItem = items.save(item(version.id))
        val savedMove = moves.save(move(version.id))
        transaction.executeWithoutResult {
            assertNotNull(items.findById(savedItem.id)).changeDescription("ko", "")
        }

        assertEquals("", items.findById(savedItem.id)?.descriptionIn("en"))
        assertEquals("", items.findById(savedItem.id)?.descriptionIn("ko"))
        assertEquals("", moves.findById(savedMove.id)?.descriptionIn("en"))
        assertNull(items.findById(savedItem.id)?.descriptionIn("ja"))
    }

    private fun saveRootVersion() = versions.save(pokedexVersion("최신 기준")).also {
        types.save(PokedexType(typeKey, it.id, listOf(PokedexTypeTranslation("en", "Normal"))))
    }

    private fun item(versionId: UUID) = PokedexItem(
        UUID.randomUUID(), versionId, PokedexItemCategory.BERRY,
        listOf(PokedexItemTranslation("en", "Berry"), PokedexItemTranslation("ko", "열매", "효과")),
    )

    private fun move(versionId: UUID) = PokedexMove(
        moveKey = UUID.randomUUID(),
        versionId = versionId,
        translations = listOf(PokedexMoveTranslation("en", "Tackle")),
        typeKey = typeKey,
        category = PokedexMove.Category.PHYSICAL,
    )

    private fun pokemon(versionId: UUID) = Pokemon(
        pokemonKey = UUID.randomUUID(),
        versionId = versionId,
        nationalDexNumber = NationalDexNumber(6),
        baseStats = PokemonBaseStats(78, 84, 78, 109, 85, 100),
        translations = listOf(PokemonTranslation("en", "Charizard"), PokemonTranslation("ko", "리자몽")),
        formeCategory = PokemonFormCategory.BASE,
    )
}
