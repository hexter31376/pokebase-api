package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.ConcurrentTransactions
import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.reference.domain.PokedexType
import com.pokebase.api.pokedex.reference.domain.PokedexTypeRepository
import com.pokebase.api.pokedex.reference.domain.PokedexTypeTranslation
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import com.pokebase.api.pokedex.version.pokedexVersion
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.transaction.PlatformTransactionManager
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@JpaIntegrationTest
class VersionedEntryConcurrencyTests @Autowired constructor(
    private val versions: PokedexVersionRepository,
    private val types: PokedexTypeRepository,
    transactionManager: PlatformTransactionManager,
) {
    private val concurrent = ConcurrentTransactions(transactionManager)
    private val key = UUID.randomUUID()
    private val parentId = requireNotNull(versions.save(pokedexVersion("부모")).id)
    private val childId = requireNotNull(versions.save(pokedexVersion("자식", parentId)).id)

    @Test
    fun `an absence mark waits for a concurrent definition and is rejected`() {
        val outcome = concurrent.run(
            first = { types.save(type(childId)) },
            second = { types.markAbsent(key, childId) },
        )

        assertRejectedAfterWaiting(outcome)
        assertNotNull(types.findInVersion(key, childId))
    }

    @Test
    fun `a definition waits for a concurrent absence mark and is rejected`() {
        val outcome = concurrent.run(
            first = { types.markAbsent(key, childId) },
            second = { types.save(type(childId)) },
        )

        assertRejectedAfterWaiting(outcome)
        assertNull(types.findInVersion(key, childId))
    }

    @Test
    fun `a roster waits for a concurrent definition and is rejected`() {
        types.save(type(parentId))

        val outcome = concurrent.run(
            first = { types.save(type(childId)) },
            second = { types.applyRoster(emptySet(), childId) },
        )

        assertRejectedAfterWaiting(outcome)
        assertNotNull(types.findInVersion(key, childId))
    }

    @Test
    fun `a definition waits for a concurrent roster and is rejected`() {
        types.save(type(parentId))

        val outcome = concurrent.run(
            first = { types.applyRoster(emptySet(), childId) },
            second = { types.save(type(childId)) },
        )

        assertRejectedAfterWaiting(outcome)
        assertNull(types.findInVersion(key, childId))
    }

    @Test
    fun `a definition waits for a concurrent absence removal and succeeds`() {
        types.markAbsent(key, childId)

        val outcome = concurrent.run(
            first = { types.clearAbsence(key, childId) },
            second = { types.save(type(childId)) },
        )

        assertTrue(outcome.secondWaited)
        assertNull(outcome.secondFailure)
        assertNotNull(types.findInVersion(key, childId))
    }

    private fun assertRejectedAfterWaiting(outcome: ConcurrentTransactions.Outcome) {
        assertTrue(outcome.secondWaited)
        assertIs<InvalidDataAccessApiUsageException>(outcome.secondFailure)
    }

    private fun type(versionId: Long) = PokedexType(key, versionId, "fire", listOf(PokedexTypeTranslation("en", "Fire")))
}
