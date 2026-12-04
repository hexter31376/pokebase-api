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
    fun `database generates version identifiers and parent references use those identifiers`() {
        val parent = PokedexVersion("generated-parent", "부모 버전")
        assertNull(parent.id)

        versions.save(parent)
        val parentId = assertNotNull(parent.id)
        val child = versions.save(PokedexVersion("generated-child", "자식 버전", parentId))
        val childId = assertNotNull(child.id)

        assertEquals(parentId, versions.findByPokedexVersionId(childId)?.parentPokedexVersionId)
        assertEquals(parentId, versions.save(parent).id)
    }

    @Test
    fun `rejects an unknown manually assigned identifier`() {
        assertFailsWith<InvalidDataAccessApiUsageException> {
            versions.save(PokedexVersion("unknown-id", "없는 버전", pokedexVersionId = Long.MAX_VALUE))
        }
    }

    @Test
    fun `finds versions by code and allows renaming`() {
        val saved = versions.save(PokedexVersion("champions", "챔피언스"))
        versions.save(PokedexVersion("champions", "포켓몬 챔피언스", pokedexVersionId = saved.id))

        assertEquals(saved.id, versions.findByPokedexVersionCode("champions")?.id)
        assertEquals("포켓몬 챔피언스", versions.findByPokedexVersionCode("champions")?.pokedexVersionDisplayName)
        assertNull(versions.findByPokedexVersionCode("champions-2"))
    }

    @Test
    fun `keeps the creation time when renaming`() {
        val saved = versions.save(PokedexVersion("champions", "챔피언스"))
        val createdAt = assertNotNull(saved.createdAt)

        val renamed = versions.save(PokedexVersion("champions", "포켓몬 챔피언스", pokedexVersionId = saved.id))

        assertEquals("포켓몬 챔피언스", renamed.pokedexVersionDisplayName)
        assertEquals(createdAt, renamed.createdAt)
        assertEquals(createdAt, versions.findByPokedexVersionCode("champions")?.createdAt)
    }

    @Test
    fun `rejects duplicate codes and code changes`() {
        val saved = versions.save(PokedexVersion("4", "4세대"))

        assertFailsWith<InvalidDataAccessApiUsageException> { versions.save(PokedexVersion("4", "중복")) }
        assertFailsWith<InvalidDataAccessApiUsageException> {
            versions.save(PokedexVersion("5", "코드 변경", pokedexVersionId = saved.id))
        }
    }
}
