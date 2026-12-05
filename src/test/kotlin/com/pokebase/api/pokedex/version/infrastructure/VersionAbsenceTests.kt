package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.ability.domain.PokedexAbility
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityRepository
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTranslation
import com.pokebase.api.pokedex.item.domain.PokedexItem
import com.pokebase.api.pokedex.item.domain.PokedexItemRepository
import com.pokebase.api.pokedex.item.domain.PokedexItemTranslation
import com.pokebase.api.pokedex.item.domain.values.PokedexItemCategory
import com.pokebase.api.pokedex.move.domain.PokedexMove
import com.pokebase.api.pokedex.move.domain.PokedexMoveRepository
import com.pokebase.api.pokedex.move.domain.PokedexMoveTranslation
import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeTranslation
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.pokedexVersion
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@JpaIntegrationTest
@Transactional
class VersionAbsenceTests @Autowired constructor(
    private val moves: PokedexMoveRepository,
    private val items: PokedexItemRepository,
    private val abilities: PokedexAbilityRepository,
    private val types: PokedexTypeRepository,
    private val versions: PokedexVersionRepository,
) {
    private val key = UUID.randomUUID()
    private val moveTypeKey = UUID.randomUUID()
    private val latest by lazy {
        versions.save(pokedexVersion("최신 기준")).also {
            types.save(PokedexType(moveTypeKey, it.id, listOf(PokedexTypeTranslation("en", "Normal"))))
        }
    }
    private val fourth by lazy { versions.save(pokedexVersion("4세대", latest.id)) }
    private val third by lazy { versions.save(pokedexVersion("3세대", fourth.id)) }

    @Test
    fun `hides inherited moves until a descendant defines them again`() {
        val baseline = moves.save(move(latest.id))
        moves.markAbsent(key, fourth.id)
        moves.markAbsent(key, fourth.id)

        assertEquals(baseline.id, moves.findInVersion(key, latest.id)?.id)
        assertNull(moves.findInVersion(key, fourth.id))
        assertNull(moves.findInVersion(key, third.id))
        val redefined = moves.save(move(third.id))
        assertEquals(redefined.id, moves.findInVersion(key, third.id)?.id)
        moves.clearAbsence(key, fourth.id)
        assertEquals(baseline.id, moves.findInVersion(key, fourth.id)?.id)
    }

    @Test
    fun `hides inherited items until a descendant defines them again`() {
        val baseline = items.save(item(latest.id))
        items.markAbsent(key, fourth.id)
        items.markAbsent(key, fourth.id)

        assertEquals(baseline.id, items.findInVersion(key, latest.id)?.id)
        assertNull(items.findInVersion(key, fourth.id))
        assertNull(items.findInVersion(key, third.id))
        val redefined = items.save(item(third.id))
        assertEquals(redefined.id, items.findInVersion(key, third.id)?.id)
        items.clearAbsence(key, fourth.id)
        assertEquals(baseline.id, items.findInVersion(key, fourth.id)?.id)
    }

    @Test
    fun `keeps absences of different kinds separate even for the same key`() {
        val move = moves.save(move(latest.id))
        items.save(item(latest.id))
        items.markAbsent(key, fourth.id)

        assertNull(items.findInVersion(key, fourth.id))
        assertEquals(move.id, moves.findInVersion(key, fourth.id)?.id)
    }

    @Test
    fun `rejects contradictory definitions and absences and unknown versions`() {
        moves.save(move(latest.id))
        items.save(item(latest.id))
        moves.markAbsent(key, fourth.id)
        items.markAbsent(key, fourth.id)

        assertFailsWith<InvalidDataAccessApiUsageException> { moves.markAbsent(key, latest.id) }
        assertFailsWith<InvalidDataAccessApiUsageException> { moves.save(move(fourth.id)) }
        assertFailsWith<InvalidDataAccessApiUsageException> { moves.markAbsent(key, UUID.randomUUID()) }
        assertFailsWith<InvalidDataAccessApiUsageException> { items.markAbsent(key, latest.id) }
        assertFailsWith<InvalidDataAccessApiUsageException> { items.save(item(fourth.id)) }
        assertFailsWith<InvalidDataAccessApiUsageException> { items.markAbsent(key, UUID.randomUUID()) }
    }

    @Test
    fun `inherits abilities until a version redefines or hides them`() {
        val baseline = abilities.save(ability(latest.id, "최신 효과"))
        assertEquals(baseline.id, abilities.findInVersion(key, third.id)?.id)
        val redefined = abilities.save(ability(fourth.id, "과거 효과"))
        assertEquals("과거 효과", abilities.findInVersion(key, third.id)?.descriptionIn("ko"))
        assertEquals("최신 효과", abilities.findInVersion(key, latest.id)?.descriptionIn("ko"))
        assertEquals(redefined.id, abilities.findById(redefined.id)?.id)

        abilities.markAbsent(key, third.id)
        assertNull(abilities.findInVersion(key, third.id))
        assertEquals(setOf(key), abilities.findExistingKeys(setOf(key, UUID.randomUUID()), fourth.id))
        assertEquals(emptySet(), abilities.findExistingKeys(setOf(key), third.id))
        assertFailsWith<InvalidDataAccessApiUsageException> { abilities.save(ability(third.id, "모순")) }
        assertFailsWith<InvalidDataAccessApiUsageException> { abilities.markAbsent(key, fourth.id) }
        abilities.clearAbsence(key, third.id)
        assertEquals(redefined.id, abilities.findInVersion(key, third.id)?.id)
    }

    @Test
    fun `inherits types until a version redefines or hides them`() {
        val baseline = types.save(type(latest.id, "Fairy"))
        assertEquals(baseline.id, types.findInVersion(key, third.id)?.id)
        val redefined = types.save(type(fourth.id, "Old Fairy"))
        assertEquals("Old Fairy", types.findInVersion(key, third.id)?.nameIn("en"))
        assertEquals("Fairy", types.findInVersion(key, latest.id)?.nameIn("en"))
        assertEquals(redefined.id, types.findById(redefined.id)?.id)

        types.markAbsent(key, third.id)
        assertNull(types.findInVersion(key, third.id))
        assertEquals(setOf(key), types.findExistingKeys(setOf(key, UUID.randomUUID()), fourth.id))
        assertEquals(emptySet(), types.findExistingKeys(setOf(key), third.id))
        assertFailsWith<InvalidDataAccessApiUsageException> { types.save(type(third.id, "모순")) }
        assertFailsWith<InvalidDataAccessApiUsageException> { types.markAbsent(key, fourth.id) }
        types.clearAbsence(key, third.id)
        assertEquals(redefined.id, types.findInVersion(key, third.id)?.id)
    }

    @Test
    fun `rejects moves whose type is missing from the version`() {
        moves.save(move(latest.id))
        types.markAbsent(moveTypeKey, fourth.id)

        assertFailsWith<InvalidDataAccessApiUsageException> { moves.save(move(fourth.id)) }
    }

    private fun type(versionId: UUID, name: String) =
        PokedexType(key, versionId, listOf(PokedexTypeTranslation("en", name)))

    private fun ability(versionId: UUID, description: String) = PokedexAbility(
        key, versionId,
        listOf(PokedexAbilityTranslation("en", "Blaze"), PokedexAbilityTranslation("ko", "맹화", description)),
    )

    private fun move(versionId: UUID) = PokedexMove(
        moveKey = key,
        versionId = versionId,
        translations = listOf(PokedexMoveTranslation("en", "Tackle")),
        typeKey = moveTypeKey,
        category = PokedexMove.Category.PHYSICAL,
    )

    private fun item(versionId: UUID) =
        PokedexItem(key, versionId, PokedexItemCategory.BERRY, listOf(PokedexItemTranslation("en", "Berry")))
}
