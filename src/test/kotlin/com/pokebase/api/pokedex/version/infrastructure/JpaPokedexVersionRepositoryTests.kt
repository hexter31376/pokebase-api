package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.version.domain.PokedexVersion
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.transaction.annotation.Transactional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@JpaIntegrationTest
@Transactional
class JpaPokedexVersionRepositoryTests @Autowired constructor(private val versions: PokedexVersionRepository) {
    @Test
    fun `finds versions by code and allows renaming`() {
        val saved = versions.save(PokedexVersion("champions", "챔피언스"))
        versions.save(PokedexVersion("champions", "포켓몬 챔피언스", id = saved.id))

        assertEquals(saved.id, versions.findByCode("champions")?.id)
        assertEquals("포켓몬 챔피언스", versions.findByCode("champions")?.name)
        assertNull(versions.findByCode("champions-2"))
    }

    @Test
    fun `keeps the creation time when renaming`() {
        val saved = versions.save(PokedexVersion("champions", "챔피언스"))
        val createdAt = assertNotNull(saved.createdAt)

        val renamed = versions.save(PokedexVersion("champions", "포켓몬 챔피언스", id = saved.id))

        assertEquals("포켓몬 챔피언스", renamed.name)
        assertEquals(createdAt, renamed.createdAt)
        assertEquals(createdAt, versions.findByCode("champions")?.createdAt)
    }

    @Test
    fun `rejects duplicate codes and code changes`() {
        val saved = versions.save(PokedexVersion("4", "4세대"))

        assertFailsWith<InvalidDataAccessApiUsageException> { versions.save(PokedexVersion("4", "중복")) }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            versions.save(PokedexVersion("5", "코드 변경", id = saved.id))
        }
    }
}
