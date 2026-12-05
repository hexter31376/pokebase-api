package com.pokebase.api.pokedex.ability.domain

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTag.CANNOT_BE_COPIED_BY_TRACE
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTag.IGNORED_BY_MOLD_BREAKER_FAMILY
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTag.NULLIFIES_OR_HALVES_INCOMING_DAMAGE
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTag.SETS_OR_USES_WEATHER
import com.pokebase.api.pokedex.domain.translation.PokedexSpecialNoteKind.ACTIVATION_CONDITION
import com.pokebase.api.pokedex.domain.translation.PokedexSpecialNoteKind.INTERACTION_WITH_OTHER_EFFECTS
import com.pokebase.api.pokedex.domain.translation.PokedexTranslatedSpecialNote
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@JpaIntegrationTest
@Transactional
class PokedexAbilityEffectExplanationTests @Autowired constructor(
    private val entityManager: EntityManager,
    private val versions: PokedexVersionRepository,
    private val abilities: PokedexAbilityRepository,
    pokedexEntryStores: VersionedPokedexEntryStoreFactory,
) {
    private val abilityStore = pokedexEntryStores.create(PokedexEntryKind.ABILITY, PokedexAbility::class.java, "abilityKey")
    private val abilityKey = UUID.randomUUID()

    @Test
    fun `stores ability code tags and ordered effect sentences with special notes per locale`() {
        val drought = PokedexAbility(
            abilityKey, VERSION_ID, "drought",
            listOf(
                PokedexAbilityTranslation("en", "Drought"),
                PokedexAbilityTranslation(
                    "ko", "가뭄",
                    translatedEffectSentences = listOf("등장 시 5턴 동안 쾌청 상태로 만든다.", "배틀 중 한 번만 발동한다."),
                    translatedSpecialNotes = listOf(
                        PokedexTranslatedSpecialNote(ACTIVATION_CONDITION, "뜨거운바위를 지니면 8턴 동안 이어진다."),
                        PokedexTranslatedSpecialNote(INTERACTION_WITH_OTHER_EFFECTS, "날씨부정 포켓몬이 필드에 있으면 날씨의 효과가 없다."),
                    ),
                ),
            ),
            setOf(SETS_OR_USES_WEATHER),
        )
        entityManager.persist(drought)
        flushAndClear()

        val loaded = entityManager.find(PokedexAbility::class.java, drought.id)
        assertEquals("drought", loaded.abilityCode)
        assertEquals(setOf(SETS_OR_USES_WEATHER), loaded.abilityTags)
        assertEquals(
            listOf("등장 시 5턴 동안 쾌청 상태로 만든다.", "배틀 중 한 번만 발동한다."),
            loaded.translatedEffectSentencesIn("ko"),
        )
        assertEquals(
            listOf(ACTIVATION_CONDITION, INTERACTION_WITH_OTHER_EFFECTS),
            loaded.translatedSpecialNotesIn("ko")?.map { it.specialNoteKind },
        )
        assertEquals(emptyList(), loaded.translatedEffectSentencesIn("en"))
        assertEquals("", loaded.translatedDescriptionIn("ko"))
    }

    @Test
    fun `replaces effect sentences special notes and tags of a stored ability`() {
        val levitate = PokedexAbility(
            abilityKey, VERSION_ID, "levitate",
            listOf(PokedexAbilityTranslation("en", "Levitate", translatedEffectSentences = listOf("Old sentence."))),
            setOf(NULLIFIES_OR_HALVES_INCOMING_DAMAGE),
        )
        entityManager.persist(levitate)
        flushAndClear()

        val loaded = entityManager.find(PokedexAbility::class.java, levitate.id)
        loaded.replaceTranslatedEffectSentences("en", listOf("Gives full immunity to Ground-type moves."))
        loaded.replaceTranslatedSpecialNotes(
            "en",
            listOf(PokedexTranslatedSpecialNote(INTERACTION_WITH_OTHER_EFFECTS, "Gravity grounds this Pokemon.")),
        )
        loaded.addAbilityTag(IGNORED_BY_MOLD_BREAKER_FAMILY)
        loaded.removeAbilityTag(NULLIFIES_OR_HALVES_INCOMING_DAMAGE)
        flushAndClear()

        val reloaded = entityManager.find(PokedexAbility::class.java, levitate.id)
        assertEquals(listOf("Gives full immunity to Ground-type moves."), reloaded.translatedEffectSentencesIn("en"))
        assertEquals(
            listOf(PokedexTranslatedSpecialNote(INTERACTION_WITH_OTHER_EFFECTS, "Gravity grounds this Pokemon.")),
            reloaded.translatedSpecialNotesIn("en"),
        )
        assertTrue(reloaded.hasAbilityTag(IGNORED_BY_MOLD_BREAKER_FAMILY))
        assertFalse(reloaded.hasAbilityTag(NULLIFIES_OR_HALVES_INCOMING_DAMAGE))
    }

    @Test
    fun `rejects invalid ability codes and blank effect sentences or special notes`() {
        assertFailsWith<IllegalArgumentException> { PokedexAbility(abilityKey, VERSION_ID, "Levitate", english("Levitate")) }
        assertFailsWith<IllegalArgumentException> { PokedexAbility(abilityKey, VERSION_ID, "", english("Levitate")) }
        assertFailsWith<IllegalArgumentException> {
            PokedexAbility(
                abilityKey, VERSION_ID, "levitate",
                listOf(PokedexAbilityTranslation("en", "Levitate", translatedEffectSentences = listOf(" "))),
            )
        }
        val levitate = PokedexAbility(abilityKey, VERSION_ID, "levitate", english("Levitate"))
        assertFailsWith<IllegalArgumentException> { levitate.replaceTranslatedEffectSentences("en", listOf("")) }
        assertFailsWith<IllegalArgumentException> {
            levitate.replaceTranslatedSpecialNotes("en", listOf(PokedexTranslatedSpecialNote(ACTIVATION_CONDITION, " ")))
        }
        assertFailsWith<IllegalArgumentException> { levitate.replaceTranslatedEffectSentences("ko", listOf("없는 언어")) }
    }

    @Test
    fun `saving a rebuilt ability replaces effect sentences on the stored translation row`() {
        val versionId = requireNotNull(versions.save(pokedexVersion("기준 버전")).id)
        val stored = abilities.save(
            PokedexAbility(
                abilityKey, versionId, "trace",
                listOf(PokedexAbilityTranslation("en", "Trace", translatedEffectSentences = listOf("Copies an ability."))),
                setOf(CANNOT_BE_COPIED_BY_TRACE),
            ),
        )
        flushAndClear()
        val storedTranslationId = stored.translations.single().id

        abilities.save(
            PokedexAbility(
                abilityKey, versionId, "trace",
                listOf(
                    PokedexAbilityTranslation(
                        "en", "Trace",
                        translatedEffectSentences = listOf("Copies the ability of an opposing Pokemon on entry."),
                        translatedSpecialNotes = listOf(PokedexTranslatedSpecialNote(ACTIVATION_CONDITION, "Fails on some abilities.")),
                    ),
                ),
                setOf(CANNOT_BE_COPIED_BY_TRACE, IGNORED_BY_MOLD_BREAKER_FAMILY),
                pokedexAbilityId = stored.id,
            ),
        )
        flushAndClear()

        val reloaded = assertNotNull(abilities.findById(requireNotNull(stored.id)))
        assertEquals(storedTranslationId, reloaded.translations.single().id)
        assertEquals(listOf("Copies the ability of an opposing Pokemon on entry."), reloaded.translatedEffectSentencesIn("en"))
        assertEquals(1, reloaded.translatedSpecialNotesIn("en")?.size)
        assertEquals(setOf(CANNOT_BE_COPIED_BY_TRACE, IGNORED_BY_MOLD_BREAKER_FAMILY), reloaded.abilityTags)
    }

    @Test
    fun `re adding a removed translation in the same transaction keeps the new effect sentences`() {
        val ability = PokedexAbility(
            abilityKey, VERSION_ID, "drizzle",
            listOf(
                PokedexAbilityTranslation("en", "Drizzle"),
                PokedexAbilityTranslation("ko", "잔비", translatedEffectSentences = listOf("이전 문장.")),
            ),
        )
        entityManager.persist(ability)
        flushAndClear()

        val loaded = entityManager.find(PokedexAbility::class.java, ability.id)
        loaded.removeTranslation("ko")
        loaded.addTranslation(PokedexAbilityTranslation("ko", "잔비", translatedEffectSentences = listOf("등장 시 5턴 동안 비 상태로 만든다.")))
        flushAndClear()

        assertEquals(
            listOf("등장 시 5턴 동안 비 상태로 만든다."),
            entityManager.find(PokedexAbility::class.java, ability.id).translatedEffectSentencesIn("ko"),
        )
    }

    @Test
    fun `child version changes tags while inheriting effect sentences and special notes`() {
        val parentVersionId = requireNotNull(versions.save(pokedexVersion("부모 버전")).id)
        val childVersionId = requireNotNull(versions.save(pokedexVersion("자식 버전", parentVersionId)).id)
        val inheritedSpecialNote = PokedexTranslatedSpecialNote(ACTIVATION_CONDITION, "뜨거운바위를 지니면 8턴 동안 이어진다.")
        abilities.save(
            PokedexAbility(
                abilityKey, parentVersionId, "drought",
                listOf(
                    PokedexAbilityTranslation("en", "Drought"),
                    PokedexAbilityTranslation(
                        "ko", "가뭄",
                        translatedEffectSentences = listOf("등장 시 5턴 동안 쾌청 상태로 만든다."),
                        translatedSpecialNotes = listOf(inheritedSpecialNote),
                    ),
                ),
                setOf(SETS_OR_USES_WEATHER),
            ),
        )
        flushAndClear()

        abilityStore.updateFieldsInVersion(abilityKey, childVersionId, ::copyAbilityDefinitionForVersion) {
            addAbilityTag(CANNOT_BE_COPIED_BY_TRACE)
        }
        flushAndClear()

        val child = assertNotNull(abilities.findInVersion(abilityKey, childVersionId))
        val parent = assertNotNull(abilities.findInVersion(abilityKey, parentVersionId))
        assertEquals(setOf(SETS_OR_USES_WEATHER, CANNOT_BE_COPIED_BY_TRACE), child.abilityTags)
        assertEquals(setOf(SETS_OR_USES_WEATHER), parent.abilityTags)
        assertEquals(listOf("등장 시 5턴 동안 쾌청 상태로 만든다."), child.translatedEffectSentencesIn("ko"))
        assertEquals(listOf(inheritedSpecialNote), child.translatedSpecialNotesIn("ko"))
    }

    private fun copyAbilityDefinitionForVersion(ability: PokedexAbility, versionId: Long) =
        PokedexAbility(ability.abilityKey, versionId, ability.abilityCode, ability.translations, ability.abilityTags)

    private fun english(translatedName: String) = listOf(PokedexAbilityTranslation("en", translatedName))

    private fun flushAndClear() {
        entityManager.flush()
        entityManager.clear()
    }

    private companion object {
        // 버전 상속을 쓰지 않는 테스트는 실제 버전 행을 만들지 않는다.
        const val VERSION_ID = 1L
    }
}
