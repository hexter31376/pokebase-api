package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.PokedexTranslation
import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.TranslationDescription
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsenceRepository
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryOverride
import com.pokebase.api.pokedex.version.domain.PokedexVersionInheritance
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.pokedexVersion
import jakarta.persistence.CascadeType
import jakarta.persistence.Entity
import jakarta.persistence.EntityManager
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.ObjectMapper
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@JpaIntegrationTest
class VersionedPokedexEntryStoreTests @Autowired constructor(
    private val entityManager: EntityManager,
    private val versions: PokedexVersionRepository,
    inheritance: PokedexVersionInheritance,
    absences: PokedexVersionEntryAbsenceRepository,
    transactionManager: PlatformTransactionManager,
    private val objectMapper: ObjectMapper,
) {
    private val transactions = TransactionTemplate(transactionManager)
    private val entries = VersionedPokedexEntryStore(
        entityManager, inheritance, absences, PokedexVersionEntryAbsence.PokedexEntryKind.POKEMON,
        SnapshotTestPokemon::class.java, "pokedexEntryKey", objectMapper,
    )
    private val parentVersionId = requireNotNull(versions.save(pokedexVersion("기본 버전")).id)
    private val childVersionId = requireNotNull(versions.save(pokedexVersion("변경 버전", parentVersionId)).id)
    private val pokedexEntryKey = UUID.randomUUID()

    @Test
    fun `editing inherited fields saves only differences and merges them when reading`() {
        saveParentDefinition()
        transaction {
            val edited = entries.updateFieldsInVersion(
                pokedexEntryKey, childVersionId, SnapshotTestPokemon::copyForVersion,
            ) {
                attack = 110
                renameTranslation("en", "Child name")
            }
            assertNull(edited.id)
            assertEquals(childVersionId, edited.versionId)
        }
        transaction {
            val parent = assertNotNull(entries.findEntryInVersion(pokedexEntryKey, parentVersionId))
            val child = assertNotNull(entries.findEntryInVersion(pokedexEntryKey, childVersionId))
            assertEquals(childVersionId, child.versionId)
            assertEquals(pokedexEntryKey, child.pokedexEntryKey)
            assertEquals(110, child.attack)
            assertEquals(80, child.hp)
            assertEquals(90, child.defense)
            assertEquals(100, parent.attack)
            assertEquals("Parent name", parent.translatedNameIn("en"))
            assertEquals("Child name", child.translatedNameIn("en"))
            assertEquals("한국어 이름", child.translatedNameIn("ko"))
            assertNull(child.id)
            assertNull(child.translations.first().id)
            val storedOverride = entityManager.createQuery(
                "select fieldOverride from PokedexVersionEntryOverride fieldOverride " +
                    "where fieldOverride.pokedexEntryKey = :pokedexEntryKey " +
                    "and fieldOverride.pokedexVersionId = :pokedexVersionId",
                PokedexVersionEntryOverride::class.java,
            ).setParameter("pokedexEntryKey", pokedexEntryKey)
                .setParameter("pokedexVersionId", childVersionId)
                .singleResult
            assertEquals(setOf("attack", "translationEntries"), objectMapper.readTree(storedOverride.fieldOverridesJson).propertyNames().asSequence().toSet())
            val storedDefinitionCount = entityManager.createQuery(
                "select count(pokedexEntry) from SnapshotPokemon pokedexEntry " +
                    "where pokedexEntry.pokedexEntryKey = :pokedexEntryKey",
                Long::class.javaObjectType,
            ).setParameter("pokedexEntryKey", pokedexEntryKey).singleResult
            assertEquals(1L, storedDefinitionCount)
        }
    }

    @Test
    fun `later edits keep overrides while unmodified fields inherit parent changes`() {
        saveParentDefinition()
        transaction {
            assertNull(entries.updateFieldsInVersion(
                pokedexEntryKey, childVersionId, SnapshotTestPokemon::copyForVersion,
            ) { attack = 110 }.id)
        }
        transaction {
            val edited = entries.updateFieldsInVersion(
                pokedexEntryKey, childVersionId, SnapshotTestPokemon::copyForVersion,
            ) { defense = 95 }
            assertNull(edited.id)
            entries.updateFieldsInVersion(
                pokedexEntryKey, parentVersionId, { _, _ -> error("부모 정의가 이미 있다.") },
            ) { hp = 120 }
        }
        transaction {
            val child = assertNotNull(entries.findEntryInVersion(pokedexEntryKey, childVersionId))
            assertEquals(120, child.hp)
            assertEquals(110, child.attack)
            assertEquals(95, child.defense)
            assertEquals(120, entries.findEntryInVersion(pokedexEntryKey, parentVersionId)?.hp)
        }
    }

    @Test
    fun `explicit null and empty descriptions stay cleared instead of falling back to parent fields`() {
        saveParentDefinition()
        transaction {
            entries.updateFieldsInVersion(pokedexEntryKey, childVersionId, SnapshotTestPokemon::copyForVersion) {
                effect = null
                translationEntries.first().changeTranslationDescription("")
            }
        }
        transaction {
            val child = assertNotNull(entries.findEntryInVersion(pokedexEntryKey, childVersionId))
            assertNull(child.effect)
            assertEquals("", child.translations.first().translatedDescription)
            assertEquals("Original effect", entries.findEntryInVersion(pokedexEntryKey, parentVersionId)?.effect)
        }
    }

    @Test
    fun `an absent or unknown entry must not be silently created by a field update`() {
        saveParentDefinition()
        transaction { entries.markAbsent(pokedexEntryKey, childVersionId) }
        assertFailsWith<IllegalArgumentException> {
            transaction { entries.updateFieldsInVersion(pokedexEntryKey, childVersionId, SnapshotTestPokemon::copyForVersion) { attack = 110 } }
        }
        assertFailsWith<IllegalArgumentException> {
            transaction { entries.updateFieldsInVersion(UUID.randomUUID(), childVersionId, SnapshotTestPokemon::copyForVersion) { attack = 110 } }
        }
        transaction { assertNull(entries.findEntryInVersion(pokedexEntryKey, childVersionId)) }
    }

    @Test
    fun `failed edits roll back without creating a child definition or changing its parent`() {
        saveParentDefinition()
        assertFailsWith<IllegalStateException> {
            transaction {
                entries.updateFieldsInVersion(pokedexEntryKey, childVersionId, SnapshotTestPokemon::copyForVersion) {
                    attack = 999
                    error("잘못된 수정")
                }
            }
        }
        transaction {
            val inherited = assertNotNull(entries.findEntryInVersion(pokedexEntryKey, childVersionId))
            assertEquals(parentVersionId, inherited.versionId)
            assertEquals(100, inherited.attack)
        }
    }

    @Test
    fun `copying cannot reuse a parent entity or its translation rows`() {
        saveParentDefinition()
        assertFailsWith<IllegalArgumentException> {
            transaction { entries.updateFieldsInVersion(pokedexEntryKey, childVersionId, { parent, _ -> parent }) { attack = 999 } }
        }
        assertFailsWith<IllegalArgumentException> {
            transaction {
                entries.updateFieldsInVersion(pokedexEntryKey, childVersionId, { parent, versionId ->
                    SnapshotTestPokemon(parent.pokedexEntryKey, versionId, parent.hp, parent.attack, parent.defense,
                        parent.effect, parent.translationEntries.toMutableList())
                }) { renameTranslation("en", "잘못된 공유") }
            }
        }
        transaction { assertEquals("Parent name", entries.findEntryInVersion(pokedexEntryKey, parentVersionId)?.translatedNameIn("en")) }
    }

    @Test
    fun `a copy targeting the wrong version is rejected and rolled back`() {
        saveParentDefinition()
        val unrelatedVersionId = requireNotNull(versions.save(pokedexVersion("다른 버전")).id)
        assertFailsWith<IllegalArgumentException> {
            transaction {
                entries.updateFieldsInVersion(pokedexEntryKey, childVersionId, { parent, _ ->
                    parent.copyForVersion(unrelatedVersionId)
                }) { attack = 110 }
            }
        }
        transaction { assertNull(entries.findEntryInVersion(pokedexEntryKey, unrelatedVersionId)) }
    }

    @Test
    fun `saving a rebuilt definition reuses stored translation rows by locale`() {
        val storedPokedexEntryId = assertNotNull(saveParentDefinition().id)
        val (englishTranslationId, englishCreatedAt) = transaction {
            val storedEnglish = assertNotNull(entries.findEntryById(storedPokedexEntryId)).translations.single { it.localeCode == "en" }
            assertNotNull(storedEnglish.id) to assertNotNull(storedEnglish.createdAt)
        }

        transaction {
            entries.save(SnapshotTestPokemon(
                pokedexEntryKey, parentVersionId, 80, 100, 90, "Original effect",
                mutableListOf(SnapshotTestTranslation("en", "Rebuilt name", "Rebuilt description"),
                    SnapshotTestTranslation("ja", "日本語の名前", "説明")),
                storedPokedexEntryId,
            ), pokedexEntryKey, parentVersionId)
        }

        transaction {
            val reloaded = assertNotNull(entries.findEntryById(storedPokedexEntryId))
            val english = reloaded.translations.single { it.localeCode == "en" }
            assertEquals(englishTranslationId, english.id)
            assertEquals("Rebuilt name", english.translatedName)
            assertEquals("Rebuilt description", english.translatedDescription)
            assertEquals(englishCreatedAt, english.createdAt)
            assertEquals(setOf("en", "ja"), reloaded.translations.map { it.localeCode }.toSet())
        }
    }

    private fun saveParentDefinition() = transaction {
        entries.save(SnapshotTestPokemon(
            pokedexEntryKey, parentVersionId, 80, 100, 90, "Original effect",
            mutableListOf(SnapshotTestTranslation("en", "Parent name", "Original description"),
                SnapshotTestTranslation("ko", "한국어 이름", "설명")),
        ), pokedexEntryKey, parentVersionId)
    }

    private fun <T> transaction(action: () -> T): T =
        requireNotNull(transactions.execute { Result.success(action()) }).getOrThrow()
}

// 실제 포켓몬 모델 없이 버전 오버라이드 합성과 JPA 저장을 검증하는 테스트 엔티티다.
@Entity(name = "SnapshotPokemon")
@Table(uniqueConstraints = [UniqueConstraint(columnNames = ["pokedexEntryKey", "versionId"])])
class SnapshotTestPokemon(
    val pokedexEntryKey: UUID,
    val versionId: Long,
    var hp: Int,
    var attack: Int,
    var defense: Int,
    var effect: String?,
    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "pokemon_id", nullable = false)
    val translationEntries: MutableList<SnapshotTestTranslation>,
    snapshotPokemonId: Long? = null,
) : BaseEntity(), TranslatedPokedexEntry<SnapshotTestTranslation> {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = snapshotPokemonId
        protected set

    override val translations: List<SnapshotTestTranslation> get() = translationEntries
    override fun addTranslation(translation: SnapshotTestTranslation) { translationEntries.add(translation.copyAsNewTranslation()) }
    override fun removeTranslation(localeCode: String) { translationEntries.removeIf { it.localeCode == localeCode } }

    fun copyForVersion(pokedexVersionId: Long) = SnapshotTestPokemon(
        pokedexEntryKey, pokedexVersionId, hp, attack, defense, effect,
        translationEntries.mapTo(mutableListOf()) { it.copyAsNewTranslation() },
    )
}

// 실제 번역 테이블처럼 한 항목에 같은 언어의 번역 행이 둘 이상 생기지 않게 한다.
@Entity
@Table(uniqueConstraints = [UniqueConstraint(columnNames = ["pokemon_id", "localeCode"])])
class SnapshotTestTranslation(
    override val localeCode: String,
    override var translatedName: String,
    override var translatedDescription: String,
) : BaseEntity(), PokedexTranslation<SnapshotTestTranslation>, TranslationDescription {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    override fun copyAsNewTranslation() = SnapshotTestTranslation(localeCode, translatedName, translatedDescription)
    override fun renameTranslation(translatedName: String) { this.translatedName = translatedName }
    override fun changeTranslationDescription(translatedDescription: String) { this.translatedDescription = translatedDescription }
}
