package com.pokebase.api.pokedex.reference.domain

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.reference.domain.PokedexTypeEffectiveness.NEUTRAL
import com.pokebase.api.pokedex.reference.domain.PokedexTypeEffectiveness.NOT_VERY_EFFECTIVE
import com.pokebase.api.pokedex.reference.domain.PokedexTypeEffectiveness.NO_EFFECT
import com.pokebase.api.pokedex.reference.domain.PokedexTypeEffectiveness.SUPER_EFFECTIVE
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence.PokedexEntryKind
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.infrastructure.VersionedPokedexEntryStoreFactory
import com.pokebase.api.pokedex.version.pokedexVersion
import jakarta.persistence.EntityManager
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

@JpaIntegrationTest
@Transactional
class PokedexTypeEffectivenessTests @Autowired constructor(
    private val entityManager: EntityManager,
    private val versions: PokedexVersionRepository,
    private val types: PokedexTypeRepository,
    stores: VersionedPokedexEntryStoreFactory,
) {
    private val typeStore = stores.create(PokedexEntryKind.TYPE, PokedexType::class.java, "typeKey")
    private val typeKey = UUID.randomUUID()

    @Test
    fun `stores only non neutral damage taken and treats missing attacking types as neutral`() {
        val ground = PokedexType(
            typeKey, VERSION_ID, "ground", names("Ground"),
            mapOf("water" to SUPER_EFFECTIVE, "rock" to NOT_VERY_EFFECTIVE, "electric" to NO_EFFECT, "fire" to NEUTRAL),
        )
        entityManager.persist(ground)
        flushAndClear()

        val loaded = entityManager.find(PokedexType::class.java, ground.id)
        assertEquals("ground", loaded.typeCode)
        assertEquals(
            mapOf("water" to SUPER_EFFECTIVE, "rock" to NOT_VERY_EFFECTIVE, "electric" to NO_EFFECT),
            loaded.damageTakenEffectiveness,
        )
        assertEquals(0.0, loaded.damageTakenFrom("electric").damageMultiplier)
        assertEquals(NEUTRAL, loaded.damageTakenFrom("fire"))
        assertEquals(NEUTRAL, loaded.damageTakenFrom("normal"))
    }

    @Test
    fun `changes and clears damage taken from an attacking type`() {
        val steel = PokedexType(typeKey, VERSION_ID, "steel", names("Steel"), mapOf("ghost" to NOT_VERY_EFFECTIVE))
        entityManager.persist(steel)
        flushAndClear()

        val loaded = entityManager.find(PokedexType::class.java, steel.id)
        loaded.changeDamageTaken("ghost", NEUTRAL)
        loaded.changeDamageTaken("fire", SUPER_EFFECTIVE)
        flushAndClear()

        assertEquals(mapOf("fire" to SUPER_EFFECTIVE), entityManager.find(PokedexType::class.java, steel.id).damageTakenEffectiveness)
    }

    @Test
    fun `rejects type codes that are not lowercase letters`() {
        assertFailsWith<IllegalArgumentException> { PokedexType(typeKey, VERSION_ID, "Fire", names("Fire")) }
        assertFailsWith<IllegalArgumentException> { PokedexType(typeKey, VERSION_ID, "", names("Fire")) }
        assertFailsWith<IllegalArgumentException> {
            PokedexType(typeKey, VERSION_ID, "fire", names("Fire"), mapOf("water type" to SUPER_EFFECTIVE))
        }
        val fire = PokedexType(typeKey, VERSION_ID, "fire", names("Fire"))
        assertFailsWith<IllegalArgumentException> { fire.changeDamageTaken("WATER", SUPER_EFFECTIVE) }
    }

    @Test
    fun `child version overrides damage taken without changing the parent version`() {
        // 2~5세대의 강철은 고스트·악을 반감하고, 6세대부터는 1배로 받는다.
        val parentVersionId = requireNotNull(versions.save(pokedexVersion("5세대")).id)
        val childVersionId = requireNotNull(versions.save(pokedexVersion("6세대", parentVersionId)).id)
        types.save(
            PokedexType(
                typeKey, parentVersionId, "steel", names("Steel"),
                mapOf("ghost" to NOT_VERY_EFFECTIVE, "dark" to NOT_VERY_EFFECTIVE, "fire" to SUPER_EFFECTIVE),
            ),
        )
        flushAndClear()

        typeStore.updateFieldsInVersion(typeKey, childVersionId, ::copyForVersion) {
            changeDamageTaken("ghost", NEUTRAL)
            changeDamageTaken("dark", NEUTRAL)
        }
        flushAndClear()

        val parent = assertNotNull(types.findInVersion(typeKey, parentVersionId))
        val child = assertNotNull(types.findInVersion(typeKey, childVersionId))
        assertEquals(NOT_VERY_EFFECTIVE, parent.damageTakenFrom("ghost"))
        assertEquals(mapOf("fire" to SUPER_EFFECTIVE), child.damageTakenEffectiveness)
        assertEquals("steel", child.typeCode)
        assertEquals("Steel", child.translatedNameIn("en"))
    }

    @Test
    fun `saving a rebuilt type replaces its damage taken`() {
        val versionId = requireNotNull(versions.save(pokedexVersion("기준 버전")).id)
        val stored = types.save(PokedexType(typeKey, versionId, "fire", names("Fire"), mapOf("water" to SUPER_EFFECTIVE)))
        flushAndClear()

        types.save(
            PokedexType(
                typeKey, versionId, "fire", names("Fire"),
                mapOf("rock" to SUPER_EFFECTIVE, "fire" to NOT_VERY_EFFECTIVE),
                pokedexTypeId = stored.id,
            ),
        )
        flushAndClear()

        assertEquals(
            mapOf("rock" to SUPER_EFFECTIVE, "fire" to NOT_VERY_EFFECTIVE),
            assertNotNull(types.findById(requireNotNull(stored.id))).damageTakenEffectiveness,
        )
    }

    private fun copyForVersion(type: PokedexType, versionId: Long) =
        PokedexType(type.typeKey, versionId, type.typeCode, type.translations, type.damageTakenEffectiveness)

    private fun names(english: String) = listOf(PokedexTypeTranslation("en", english))

    private fun flushAndClear() {
        entityManager.flush()
        entityManager.clear()
    }

    private companion object {
        // 버전 상속을 쓰지 않는 테스트는 실제 버전 행을 만들지 않는다.
        const val VERSION_ID = 1L
    }
}
