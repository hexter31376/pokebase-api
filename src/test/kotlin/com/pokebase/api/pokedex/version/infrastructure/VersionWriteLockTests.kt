package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.ConcurrentTransactions
import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.domain.VersionAbsence
import com.pokebase.api.pokedex.version.domain.VersionAbsenceRepository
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
    private val versions: PokedexVersionRepository,
    private val absences: VersionAbsenceRepository,
    transactionManager: PlatformTransactionManager,
) {
    private val concurrent = ConcurrentTransactions(transactionManager)
    private val kind = VersionAbsence.Kind.ITEM

    @Test
    fun `every absence change waits for other changes in the same version`() {
        val changes = listOf<(UUID) -> Unit>(
            { absences.mark(kind, UUID.randomUUID(), it) },
            { absences.markAll(kind, setOf(UUID.randomUUID()), it) },
            { absences.clear(kind, UUID.randomUUID(), it) },
            { absences.clearAll(kind, setOf(UUID.randomUUID()), it) },
        )
        for ((index, change) in changes.withIndex()) {
            val versionId = versions.save(pokedexVersion("버전 $index")).id

            val outcome = concurrent.run(
                first = { change(versionId) },
                second = { changes.first()(versionId) },
            )

            assertTrue(outcome.secondWaited, "변경 $index 이후의 변경이 기다리지 않았습니다.")
            assertNull(outcome.secondFailure)

            val reversed = concurrent.run(
                first = { changes.first()(versionId) },
                second = { change(versionId) },
            )

            assertTrue(reversed.secondWaited, "변경 $index 이(가) 기다리지 않았습니다.")
            assertNull(reversed.secondFailure)
        }
    }

    @Test
    fun `changes in different versions do not wait for each other`() {
        val first = versions.save(pokedexVersion("첫 번째")).id
        val second = versions.save(pokedexVersion("두 번째")).id

        val outcome = concurrent.run(
            first = { absences.mark(kind, UUID.randomUUID(), first) },
            second = { absences.mark(kind, UUID.randomUUID(), second) },
        )

        assertFalse(outcome.secondWaited)
        assertNull(outcome.secondFailure)
    }

    @Test
    fun `marks the same absence once even when requested concurrently`() {
        val versionId = versions.save(pokedexVersion("버전")).id
        val key = UUID.randomUUID()

        val outcome = concurrent.run(
            first = { absences.mark(kind, key, versionId) },
            second = { absences.mark(kind, key, versionId) },
        )

        assertNull(outcome.secondFailure)
        assertEquals(setOf(key), absences.findAllKeys(kind, versionId))
    }

    @Test
    fun `rejects locking without a transaction and changes of unknown versions`() {
        val versionId = versions.save(pokedexVersion("버전")).id

        assertFailsWith<IllegalTransactionStateException> { versions.lock(versionId) }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            absences.mark(kind, UUID.randomUUID(), UUID.randomUUID())
        }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            absences.clear(kind, UUID.randomUUID(), UUID.randomUUID())
        }
    }
}
