package com.pokebase.api.pokedex.version.domain

import com.pokebase.api.pokedex.version.pokedexVersion
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class VersionInheritanceTests {
    @Test
    fun `chooses nearest definition and only visits its ancestors`() {
        val root = pokedexVersion("최신 기준")
        val parent = pokedexVersion("과거 버전", root.id)
        val child = pokedexVersion("더 과거 버전", parent.id)
        val inheritance = inheritance(root, parent, child)
        val values = mapOf(root.id to "기준 효과", parent.id to "과거 효과")
        assertEquals(listOf(child.id, parent.id, root.id), inheritance.lineageFrom(child.id))
        assertEquals("과거 효과", inheritance.resolve(child.id, values::get))
        assertEquals("기준 효과", inheritance.resolve(root.id, values::get))
        assertNull(inheritance.resolve(child.id) { null })
    }

    @Test
    fun `rejects missing parents and cycles`() {
        val orphan = pokedexVersion("잘못된 연결", UUID.randomUUID())
        assertFailsWith<IllegalArgumentException> { inheritance(orphan).lineageFrom(orphan.id) }
        val firstId = UUID.randomUUID()
        val secondId = UUID.randomUUID()
        val first = pokedexVersion("첫 번째", secondId, firstId)
        val second = pokedexVersion("두 번째", firstId, secondId)
        assertFailsWith<IllegalStateException> { inheritance(first, second).lineageFrom(first.id) }
    }

    @Test
    fun `rejects blank version names and self inheritance`() {
        assertFailsWith<IllegalArgumentException> { pokedexVersion(" ") }
        val id = UUID.randomUUID()
        assertFailsWith<IllegalArgumentException> { pokedexVersion("순환", id, id) }
    }

    private fun inheritance(vararg entries: PokedexVersion): VersionInheritance {
        val versions = entries.associateBy { it.id }
        return VersionInheritance(object : PokedexVersionRepository {
            override fun findById(id: UUID): PokedexVersion? = versions[id]
            override fun findByCode(code: String): PokedexVersion? = versions.values.find { it.code == code }
            override fun lock(id: UUID): PokedexVersion? = error("읽기 전용 테스트 저장소")
            override fun save(version: PokedexVersion): PokedexVersion = error("읽기 전용 테스트 저장소")
        })
    }
}
