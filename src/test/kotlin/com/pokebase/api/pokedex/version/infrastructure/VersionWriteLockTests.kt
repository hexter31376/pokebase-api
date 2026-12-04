package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.ConcurrentTransactions
import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsenceRepository
import com.pokebase.api.pokedex.version.pokedexVersion
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.transaction.IllegalTransactionStateException
import org.springframework.transaction.PlatformTransactionManager
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@JpaIntegrationTest
class VersionWriteLockTests @Autowired constructor(
    private val pokedexVersions: PokedexVersionRepository,
    private val pokedexVersionEntryAbsences: PokedexVersionEntryAbsenceRepository,
    transactionManager: PlatformTransactionManager,
) {
    private val concurrent = ConcurrentTransactions(transactionManager)
    private val pokedexEntryKind = PokedexVersionEntryAbsence.PokedexEntryKind.ITEM

    @Test
    fun `every absence change waits for other changes in the same version`() {
        val changes = listOf<(Long) -> Unit>(
            { pokedexVersionEntryAbsences.mark(pokedexEntryKind, UUID.randomUUID(), it) },
            { pokedexVersionEntryAbsences.markAll(pokedexEntryKind, setOf(UUID.randomUUID()), it) },
            { pokedexVersionEntryAbsences.clear(pokedexEntryKind, UUID.randomUUID(), it) },
            { pokedexVersionEntryAbsences.clearAll(pokedexEntryKind, setOf(UUID.randomUUID()), it) },
        )
        for ((index, change) in changes.withIndex()) {
            val pokedexVersionId = requireNotNull(pokedexVersions.save(pokedexVersion("버전 $index")).id)

            val outcome = concurrent.run(
                first = { change(pokedexVersionId) },
                second = { changes.first()(pokedexVersionId) },
            )

            assertTrue(outcome.secondWaited, "변경 $index 이후의 변경이 기다리지 않았습니다.")
            assertNull(outcome.secondFailure)

            val reversed = concurrent.run(
                first = { changes.first()(pokedexVersionId) },
                second = { change(pokedexVersionId) },
            )

            assertTrue(reversed.secondWaited, "변경 $index 이(가) 기다리지 않았습니다.")
            assertNull(reversed.secondFailure)
        }
    }

    @Test
    fun `changes in different versions do not wait for each other`() {
        val firstPokedexVersionId = requireNotNull(pokedexVersions.save(pokedexVersion("첫 번째")).id)
        val secondPokedexVersionId = requireNotNull(pokedexVersions.save(pokedexVersion("두 번째")).id)

        val outcome = concurrent.run(
            first = { pokedexVersionEntryAbsences.mark(pokedexEntryKind, UUID.randomUUID(), firstPokedexVersionId) },
            second = { pokedexVersionEntryAbsences.mark(pokedexEntryKind, UUID.randomUUID(), secondPokedexVersionId) },
        )

        assertFalse(outcome.secondWaited)
        assertNull(outcome.secondFailure)
    }

    @Test
    fun `marks the same absence once even when requested concurrently`() {
        val pokedexVersionId = requireNotNull(pokedexVersions.save(pokedexVersion("버전")).id)
        val pokedexEntryKey = UUID.randomUUID()

        val outcome = concurrent.run(
            first = { pokedexVersionEntryAbsences.mark(pokedexEntryKind, pokedexEntryKey, pokedexVersionId) },
            second = { pokedexVersionEntryAbsences.mark(pokedexEntryKind, pokedexEntryKey, pokedexVersionId) },
        )

        assertNull(outcome.secondFailure)
        assertEquals(setOf(pokedexEntryKey), pokedexVersionEntryAbsences.findAllAbsentEntryKeys(pokedexEntryKind, pokedexVersionId))
    }

    @Test
    fun `rejects locking without a transaction and changes of unknown versions`() {
        val pokedexVersionId = requireNotNull(pokedexVersions.save(pokedexVersion("버전")).id)

        assertFailsWith<IllegalTransactionStateException> { pokedexVersions.lock(pokedexVersionId) }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            pokedexVersionEntryAbsences.mark(pokedexEntryKind, UUID.randomUUID(), Long.MAX_VALUE)
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            pokedexVersionEntryAbsences.clear(pokedexEntryKind, UUID.randomUUID(), Long.MAX_VALUE)
        }
    }
}
