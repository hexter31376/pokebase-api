package com.pokebase.api.pokedex.version.domain

import com.pokebase.api.pokedex.version.pokedexVersion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PokedexVersionInheritanceTests {
    @Test
    fun `chooses nearest definition and only visits its ancestors`() {
        val root = pokedexVersion("최신 기준", pokedexVersionId = 1L)
        val parent = pokedexVersion("과거 버전", root.id, 2L)
        val child = pokedexVersion("더 과거 버전", parent.id, 3L)
        val versionInheritance = versionInheritance(root, parent, child)
        val values = mapOf(root.id to "기준 효과", parent.id to "과거 효과")
        assertEquals(listOf(child.id, parent.id, root.id), versionInheritance.versionLineageFrom(requireNotNull(child.id)))
        assertEquals("과거 효과", versionInheritance.resolveDefinition(requireNotNull(child.id), values::get))
        assertEquals("기준 효과", versionInheritance.resolveDefinition(requireNotNull(root.id), values::get))
        assertNull(versionInheritance.resolveDefinition(requireNotNull(child.id)) { null })
    }

    @Test
    fun `rejects missing parents and cycles`() {
        val orphan = pokedexVersion("잘못된 연결", 99L, 1L)
        assertFailsWith<IllegalArgumentException> { versionInheritance(orphan).versionLineageFrom(requireNotNull(orphan.id)) }
        val firstId = 99L
        val secondId = 100L
        val first = pokedexVersion("첫 번째", secondId, firstId)
        val second = pokedexVersion("두 번째", firstId, secondId)
        assertFailsWith<IllegalStateException> { versionInheritance(first, second).versionLineageFrom(requireNotNull(first.id)) }
    }

    @Test
    fun `rejects blank version names and self inheritance`() {
        assertFailsWith<IllegalArgumentException> { pokedexVersion(" ") }
        val id = 99L
        assertFailsWith<IllegalArgumentException> { pokedexVersion("순환", id, id) }
    }

    private fun versionInheritance(vararg pokedexVersions: PokedexVersion): PokedexVersionInheritance {
        val versionsById = pokedexVersions.associateBy { it.id }
        return PokedexVersionInheritance(object : PokedexVersionRepository {
            override fun findByPokedexVersionId(pokedexVersionId: Long): PokedexVersion? =
                versionsById[pokedexVersionId]
            override fun findByPokedexVersionCode(pokedexVersionCode: String): PokedexVersion? =
                versionsById.values.find { it.pokedexVersionCode == pokedexVersionCode }
            override fun lock(pokedexVersionId: Long): PokedexVersion? = error("읽기 전용 테스트 저장소")
            override fun save(pokedexVersion: PokedexVersion): PokedexVersion = error("읽기 전용 테스트 저장소")
        })
    }
}
