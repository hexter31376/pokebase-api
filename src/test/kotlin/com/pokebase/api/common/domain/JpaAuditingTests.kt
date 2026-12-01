package com.pokebase.api.common.domain

import com.pokebase.api.JpaIntegrationTest
import com.pokebase.api.pokedex.reference.domain.Type
import com.pokebase.api.pokedex.reference.domain.TypeTranslation
import com.pokebase.api.pokedex.version.domain.PokedexVersion
import com.pokebase.api.pokedex.version.pokedexVersion
import jakarta.persistence.EntityManager
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@JpaIntegrationTest
@Import(JpaAuditingTests.TimeConfig::class)
@Transactional
class JpaAuditingTests @Autowired constructor(
    private val entityManager: EntityManager,
    private val clock: TestClock,
) {
    private val first = Instant.parse("2026-01-01T00:00:00Z")
    private val second = Instant.parse("2026-01-02T00:00:00Z")

    @Test
    fun `records creation and modification times on entities and translations`() {
        clock.now = first
        val version = pokedexVersion("기준 버전")
        val type = Type(UUID.randomUUID(), UUID.randomUUID(), listOf(TypeTranslation("en", "Fire"), TypeTranslation("ko", "불꽃")))
        assertNull(type.createdAt)
        entityManager.persist(version)
        entityManager.persist(type)
        entityManager.flush()
        assertEquals(first, version.createdAt)
        assertEquals(first, version.updatedAt)
        assertEquals(first, type.createdAt)
        val translationId = type.translations.first { it.locale == "ko" }.id
        entityManager.clear()

        clock.now = second
        entityManager.merge(pokedexVersion("수정된 버전", id = version.id))
        val loaded = entityManager.find(Type::class.java, type.id)
        loaded.rename("ko", "수정된 이름")
        entityManager.flush()
        entityManager.clear()

        val updatedVersion = entityManager.find(PokedexVersion::class.java, version.id)
        assertEquals(first, updatedVersion.createdAt)
        assertEquals(second, updatedVersion.updatedAt)
        val updatedTranslation = entityManager.find(TypeTranslation::class.java, translationId)
        assertEquals("수정된 이름", updatedTranslation.name)
        assertEquals(first, updatedTranslation.createdAt)
        assertEquals(second, updatedTranslation.updatedAt)
    }

    @Test
    fun `cascades translation insertion orphan removal and owner deletion`() {
        clock.now = first
        val type = Type(UUID.randomUUID(), UUID.randomUUID(), listOf(TypeTranslation("en", "Fire"), TypeTranslation("ko", "불꽃")))
        entityManager.persist(type)
        entityManager.flush()
        val englishId = type.translations.first { it.locale == "en" }.id
        val koreanId = type.translations.first { it.locale == "ko" }.id
        entityManager.clear()

        val loaded = entityManager.find(Type::class.java, type.id)
        assertFailsWith<IllegalArgumentException> { loaded.removeTranslation("en") }
        assertFailsWith<IllegalArgumentException> { loaded.addTranslation(TypeTranslation("en", "Duplicate")) }
        loaded.removeTranslation("ko")
        loaded.addTranslation(TypeTranslation("ja", "ほのお"))
        val japaneseId = loaded.translations.first { it.locale == "ja" }.id
        entityManager.flush()
        entityManager.clear()
        assertNull(entityManager.find(TypeTranslation::class.java, koreanId))
        assertNotNull(entityManager.find(TypeTranslation::class.java, japaneseId))
        entityManager.remove(entityManager.find(Type::class.java, type.id))
        entityManager.flush()
        entityManager.clear()
        assertNull(entityManager.find(TypeTranslation::class.java, englishId))
        assertNull(entityManager.find(TypeTranslation::class.java, japaneseId))
    }

    class TestClock : Clock() {
        var now: Instant = Instant.parse("2026-01-01T00:00:00Z")
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)
    }

    @TestConfiguration(proxyBeanMethods = false)
    class TimeConfig {
        @Bean
        @Primary
        fun testClock(): TestClock = TestClock()
    }
}
