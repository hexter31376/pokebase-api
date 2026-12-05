package com.pokebase.api.pokedex.pokemon.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.ability.domain.PokedexAbility
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityRepository
import com.pokebase.api.pokedex.ability.domain.PokedexAbilityTranslation
import com.pokebase.api.pokedex.move.domain.PokedexMove
import com.pokebase.api.pokedex.move.domain.PokedexMoveRepository
import com.pokebase.api.pokedex.move.domain.PokedexMoveTranslation
import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonAbilitySlot
import com.pokebase.api.pokedex.pokemon.domain.PokemonAbilitySlotRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonDefinition
import com.pokebase.api.pokedex.pokemon.domain.PokemonMove
import com.pokebase.api.pokedex.pokemon.domain.PokemonMoveRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonRepository
import com.pokebase.api.pokedex.pokemon.domain.PokemonTranslation
import com.pokebase.api.pokedex.pokemon.domain.PokemonType
import com.pokebase.api.pokedex.pokemon.domain.PokemonTypeRepository
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonAbilitySlotKind
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonBaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonFormCategory
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeTranslation
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.pokedexVersion
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceException
import org.hibernate.SessionFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// 트랜잭션 밖에서도 조회 결과를 사용할 수 있는지 함께 확인한다.
@JpaIntegrationTest
class PokemonRelationRepositoryTests @Autowired constructor(
    private val types: PokemonTypeRepository,
    private val abilitySlots: PokemonAbilitySlotRepository,
    private val learnsets: PokemonMoveRepository,
    private val pokemons: PokemonRepository,
    private val moves: PokedexMoveRepository,
    private val abilityCatalog: PokedexAbilityRepository,
    private val typeCatalog: PokedexTypeRepository,
    private val versions: PokedexVersionRepository,
    private val entityManager: EntityManager,
    private val transaction: TransactionTemplate,
) {
    private val key = UUID.randomUUID()
    private val latest = pokedexVersion("최신 기준")
    private val child = pokedexVersion("과거 버전", latest.id)

    private val fire by lazy { type("Fire") }
    private val flying by lazy { type("Flying") }

    @BeforeTest
    fun saveVersions() {
        versions.save(latest)
        versions.save(child)
    }

    @Test
    fun `types follow the pokemon resolved in the requested version`() {
        save(latest.id, types = { listOf(PokemonType(it, flying.typeKey, 2), PokemonType(it, fire.typeKey, 1)) })
        assertEquals(listOf("Fire", "Flying"), typeNames(child.id))

        save(child.id, types = { listOf(PokemonType(it, flying.typeKey, 1)) })
        assertEquals(listOf("Flying"), typeNames(child.id))
        assertEquals(2, types.findInVersion(key, latest.id).size)
    }

    @Test
    fun `follows type changes and excludes types absent from the requested version`() {
        save(latest.id, types = { listOf(PokemonType(it, fire.typeKey, 1), PokemonType(it, flying.typeKey, 2)) })
        typeCatalog.save(PokedexType(fire.typeKey, child.id, listOf(PokedexTypeTranslation("en", "Old Fire"))))
        typeCatalog.markAbsent(flying.typeKey, child.id)

        assertEquals(listOf("Old Fire"), typeNames(child.id))
        assertEquals(listOf("Fire", "Flying"), typeNames(latest.id))
    }

    @Test
    fun `relations are empty when the pokemon is absent`() {
        save(
            latest.id,
            abilitySlots = { listOf(PokemonAbilitySlot(it, ability().abilityKey, PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY)) },
            moves = { listOf(PokemonMove(it, move(latest.id).moveKey, PokemonMove.Method.TUTOR)) },
        )
        pokemons.markAbsent(key, child.id)

        assertTrue(types.findInVersion(key, child.id).isEmpty())
        assertTrue(abilitySlots.findInVersion(key, child.id).isEmpty())
        assertTrue(learnsets.findInVersion(key, child.id).isEmpty())
        assertEquals(1, types.findInVersion(key, latest.id).size)
        assertEquals(1, abilitySlots.findInVersion(key, latest.id).size)
        assertEquals(1, learnsets.findInVersion(key, latest.id).size)
    }

    @Test
    fun `abilities include the special slot in slot order and follow the requested version`() {
        val hidden = ability()
        save(latest.id, abilitySlots = { id ->
            listOf(
                PokemonAbilitySlot(id, ability().abilityKey, PokemonAbilitySlotKind.SPECIAL_ABILITY),
                PokemonAbilitySlot(id, hidden.abilityKey, PokemonAbilitySlotKind.HIDDEN_ABILITY),
                PokemonAbilitySlot(id, ability().abilityKey, PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY),
            )
        })
        abilityCatalog.markAbsent(hidden.abilityKey, child.id)

        assertEquals(
            listOf(PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY, PokemonAbilitySlotKind.HIDDEN_ABILITY, PokemonAbilitySlotKind.SPECIAL_ABILITY),
            abilitySlots.findInVersion(key, latest.id).map { it.slotKind },
        )
        assertEquals(
            listOf(PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY, PokemonAbilitySlotKind.SPECIAL_ABILITY),
            abilitySlots.findInVersion(key, child.id).map { it.slotKind },
        )
    }

    @Test
    fun `excludes moves absent from the requested version`() {
        val kept = move(latest.id)
        val hidden = move(latest.id)
        save(latest.id, moves = { id ->
            listOf(
                PokemonMove(id, kept.moveKey, PokemonMove.Method.MACHINE),
                PokemonMove(id, kept.moveKey, PokemonMove.Method.LEVEL_UP, level = 5),
                PokemonMove(id, hidden.moveKey, PokemonMove.Method.TUTOR),
            )
        })
        moves.markAbsent(hidden.moveKey, child.id)

        assertEquals(3, learnsets.findInVersion(key, latest.id).size)
        assertEquals(
            listOf(PokemonMove.Method.LEVEL_UP, PokemonMove.Method.MACHINE),
            learnsets.findInVersion(key, child.id).map { it.method },
        )
    }

    @Test
    fun `resolves existing move keys across redefinitions and absences`() {
        val grandchild = versions.save(pokedexVersion("더 과거 버전", child.id))
        val inherited = move(latest.id).moveKey
        val absent = move(latest.id).moveKey
        val restored = move(latest.id).moveKey
        moves.markAbsent(absent, child.id)
        moves.markAbsent(restored, child.id)
        moves.save(newMove(restored, grandchild.id))
        val keys = setOf(inherited, absent, restored, UUID.randomUUID())

        assertEquals(setOf(inherited, absent, restored), moves.findExistingKeys(keys, latest.id))
        assertEquals(setOf(inherited), moves.findExistingKeys(keys, child.id))
        assertEquals(setOf(inherited, restored), moves.findExistingKeys(keys, grandchild.id))
        assertTrue(moves.findExistingKeys(emptySet(), latest.id).isEmpty())
    }

    @Test
    fun `saving again replaces changed relations and keeps unchanged rows`() {
        val moveKey = move(latest.id).moveKey
        val pokemon = pokemon(key, latest.id)
        fun entry(condition: String) =
            PokemonMove(pokemon.id, moveKey, PokemonMove.Method.EVENT, condition = condition)
        val abilityKey = ability().abilityKey
        pokemons.save(
            PokemonDefinition(
                pokemon,
                listOf(PokemonType(pokemon.id, fire.typeKey, 1), PokemonType(pokemon.id, flying.typeKey, 2)),
                listOf(PokemonAbilitySlot(pokemon.id, abilityKey, PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY)),
                listOf(entry("배포 A"), entry("배포 B")),
            ),
        )
        val keptId = learnsets.findInVersion(key, latest.id).single { it.condition == "배포 A" }.id

        pokemons.save(
            PokemonDefinition(
                pokemon,
                listOf(PokemonType(pokemon.id, flying.typeKey, 1), PokemonType(pokemon.id, fire.typeKey, 2)),
                emptyList(),
                listOf(entry("배포 A"), entry("배포 C")),
            ),
        )
        assertEquals(listOf("Flying", "Fire"), typeNames(latest.id))
        assertTrue(abilitySlots.findInVersion(key, latest.id).isEmpty())
        val found = learnsets.findInVersion(key, latest.id)
        assertEquals(setOf("배포 A", "배포 C"), found.map { it.condition }.toSet())
        assertEquals(keptId, found.single { it.condition == "배포 A" }.id)
    }

    @Test
    fun `changes a relation saved again with the same id`() {
        val pokemon = pokemon(key, latest.id)
        val relation = PokemonType(pokemon.id, fire.typeKey, 1)
        pokemons.save(PokemonDefinition(pokemon, listOf(relation), emptyList(), emptyList()))
        val changed = PokemonType(pokemon.id, flying.typeKey, 1, relation.id)
        pokemons.save(PokemonDefinition(pokemon, listOf(changed), emptyList(), emptyList()))

        assertEquals("Flying", typeNames(latest.id).single())
    }

    @Test
    fun `rejects relation ids used by another pokemon`() {
        val owner = save(latest.id)
        val ownerRelation = types.findInVersion(key, latest.id).single()
        val ownerAbility = PokemonAbilitySlot(owner.id, ability().abilityKey, PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY)
        val ownerMove = PokemonMove(owner.id, move(latest.id).moveKey, PokemonMove.Method.TUTOR)
        pokemons.save(PokemonDefinition(owner, listOf(ownerRelation), listOf(ownerAbility), listOf(ownerMove)))
        val other = pokemon(UUID.randomUUID(), latest.id)
        val otherType = PokemonType(other.id, flying.typeKey, 1)

        val attempts = listOf(
            PokemonDefinition(
                other,
                listOf(PokemonType(other.id, flying.typeKey, 1, ownerRelation.id)),
                emptyList(),
                emptyList(),
            ),
            PokemonDefinition(
                other,
                listOf(otherType),
                listOf(PokemonAbilitySlot(other.id, ownerAbility.abilityKey, PokemonAbilitySlotKind.HIDDEN_ABILITY, ownerAbility.id)),
                emptyList(),
            ),
            PokemonDefinition(
                other,
                listOf(otherType),
                emptyList(),
                listOf(PokemonMove(other.id, ownerMove.moveKey, PokemonMove.Method.MACHINE, id = ownerMove.id)),
            ),
        )
        for (attempt in attempts) {
            assertFailsWith<InvalidDataAccessApiUsageException> { pokemons.save(attempt) }
        }

        assertNull(pokemons.findInVersion(other.pokemonKey, latest.id))
        assertEquals(listOf("Fire"), typeNames(latest.id))
        assertEquals(PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY, abilitySlots.findInVersion(key, latest.id).single().slotKind)
        assertEquals(PokemonMove.Method.TUTOR, learnsets.findInVersion(key, latest.id).single().method)
    }

    @Test
    fun `rejects a new relation reusing the id of a kept relation`() {
        val pokemon = pokemon(key, latest.id)
        val kept = PokemonType(pokemon.id, fire.typeKey, 1)
        pokemons.save(PokemonDefinition(pokemon, listOf(kept), emptyList(), emptyList()))

        assertFailsWith<InvalidDataAccessApiUsageException> {
            pokemons.save(
                PokemonDefinition(
                    pokemon,
                    listOf(PokemonType(pokemon.id, fire.typeKey, 1), PokemonType(pokemon.id, flying.typeKey, 2, kept.id)),
                    emptyList(),
                    emptyList(),
                ),
            )
        }
        assertEquals(listOf("Fire"), typeNames(latest.id))
    }

    @Test
    fun `adds relations without selecting each row`() {
        val moveKeys = List(20) { move(latest.id).moveKey }
        val pokemon = pokemon(key, latest.id)
        fun saveWith(count: Int): Long {
            val statistics = entityManager.entityManagerFactory.unwrap(SessionFactory::class.java).statistics
            statistics.isStatisticsEnabled = true
            val before = statistics.prepareStatementCount
            pokemons.save(
                PokemonDefinition(
                    pokemon,
                    listOf(PokemonType(pokemon.id, fire.typeKey, 1)),
                    emptyList(),
                    moveKeys.take(count).map { PokemonMove(pokemon.id, it, PokemonMove.Method.TUTOR) },
                ),
            )
            return (statistics.prepareStatementCount - before).also { statistics.isStatisticsEnabled = false }
        }
        saveWith(0)
        val addingOne = saveWith(1)
        val addingNineteen = saveWith(20)

        // 늘어난 18개마다 추가 문장 하나씩만 더 실행한다.
        assertEquals(18, addingNineteen - addingOne)
    }

    @Test
    fun `rejects missing references without saving the pokemon`() {
        val missing = UUID.randomUUID()
        assertFailsWith<InvalidDataAccessApiUsageException> {
            save(latest.id, types = { listOf(PokemonType(it, missing, 1)) })
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            save(latest.id, abilitySlots = { listOf(PokemonAbilitySlot(it, missing, PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY)) })
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            save(latest.id, moves = { listOf(PokemonMove(it, missing, PokemonMove.Method.TUTOR)) })
        }
        assertNull(pokemons.findInVersion(key, latest.id))
        assertFailsWith<InvalidDataAccessApiUsageException> { types.findInVersion(key, missing) }
    }

    @Test
    fun `database rejects learning entries of a missing pokemon`() {
        val orphan = PokemonMove(UUID.randomUUID(), UUID.randomUUID(), PokemonMove.Method.TUTOR)

        assertFailsWith<PersistenceException> {
            transaction.executeWithoutResult {
                entityManager.persist(orphan)
                entityManager.flush()
            }
        }
    }

    @Test
    fun `rejects incomplete duplicated or foreign relations`() {
        val pokemon = pokemon(key, latest.id)
        val id = pokemon.id
        val typeKey = UUID.randomUUID()
        val abilityKey = UUID.randomUUID()
        fun type(slot: Int, typeKey: UUID = UUID.randomUUID()) = PokemonType(id, typeKey, slot)
        fun move() = PokemonMove(id, typeKey, PokemonMove.Method.TUTOR)
        fun ability() = PokemonAbilitySlot(id, abilityKey, PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY)
        fun define(
            types: List<PokemonType> = listOf(type(1)),
            abilitySlots: List<PokemonAbilitySlot> = emptyList(),
            moves: List<PokemonMove> = emptyList(),
        ) = PokemonDefinition(pokemon, types, abilitySlots, moves)

        define()
        assertFailsWith<IllegalArgumentException> { define(types = emptyList()) }
        assertFailsWith<IllegalArgumentException> { define(types = listOf(type(2))) }
        assertFailsWith<IllegalArgumentException> { define(types = listOf(type(1), type(1))) }
        assertFailsWith<IllegalArgumentException> { define(types = listOf(type(1, typeKey), type(2, typeKey))) }
        assertFailsWith<IllegalArgumentException> { define(abilitySlots = listOf(ability(), ability())) }
        assertFailsWith<IllegalArgumentException> { define(moves = listOf(move(), move())) }
        val sharedId = UUID.randomUUID()
        assertFailsWith<IllegalArgumentException> {
            define(types = listOf(type(1), type(2)).map { PokemonType(id, it.typeKey, it.slot, sharedId) })
        }
        assertFailsWith<IllegalArgumentException> {
            define(
                abilitySlots = listOf(PokemonAbilitySlotKind.FIRST_REGULAR_ABILITY, PokemonAbilitySlotKind.HIDDEN_ABILITY)
                    .map { PokemonAbilitySlot(id, abilityKey, it, sharedId) },
            )
        }
        assertFailsWith<IllegalArgumentException> {
            define(
                moves = listOf(PokemonMove.Method.TUTOR, PokemonMove.Method.MACHINE)
                    .map { PokemonMove(id, typeKey, it, id = sharedId) },
            )
        }
        assertFailsWith<IllegalArgumentException> {
            define(types = listOf(PokemonType(UUID.randomUUID(), typeKey, 1)))
        }
    }

    @Test
    fun `associations are usable right after saving in the same transaction`() {
        transaction.executeWithoutResult {
            save(latest.id)
            val relation = types.findInVersion(key, latest.id).single()
            assertEquals(fire.typeKey, relation.typeKey)
            assertEquals("Charizard", relation.pokemon.nameIn("en"))
            assertNotNull(relation.createdAt)
        }
    }

    private fun save(
        versionId: UUID,
        types: (UUID) -> List<PokemonType> = { listOf(PokemonType(it, fire.typeKey, 1)) },
        abilitySlots: (UUID) -> List<PokemonAbilitySlot> = { emptyList() },
        moves: (UUID) -> List<PokemonMove> = { emptyList() },
    ): Pokemon {
        val pokemon = pokemon(key, versionId)
        return pokemons.save(
            PokemonDefinition(pokemon, types(pokemon.id), abilitySlots(pokemon.id), moves(pokemon.id)),
        )
    }

    private fun typeNames(versionId: UUID) =
        types.findInVersion(key, versionId).map { typeCatalog.findInVersion(it.typeKey, versionId)?.nameIn("en") }

    private fun type(name: String) =
        typeCatalog.save(PokedexType(UUID.randomUUID(), latest.id, listOf(PokedexTypeTranslation("en", name))))

    private fun ability() = abilityCatalog.save(
        PokedexAbility(UUID.randomUUID(), latest.id, listOf(PokedexAbilityTranslation("en", "Blaze"))),
    )

    private fun move(versionId: UUID) = moves.save(newMove(UUID.randomUUID(), versionId))

    private fun newMove(moveKey: UUID, versionId: UUID) = PokedexMove(
        moveKey = moveKey,
        versionId = versionId,
        translations = listOf(PokedexMoveTranslation("en", "Tackle")),
        typeKey = fire.typeKey,
        category = PokedexMove.Category.PHYSICAL,
    )

    private fun pokemon(key: UUID, versionId: UUID) = Pokemon(
        pokemonKey = key,
        versionId = versionId,
        nationalDexNumber = NationalDexNumber(6),
        baseStats = PokemonBaseStats(78, 84, 78, 109, 85, 100),
        translations = listOf(PokemonTranslation("en", "Charizard")),
        formeCategory = PokemonFormCategory.BASE,
    )
}
