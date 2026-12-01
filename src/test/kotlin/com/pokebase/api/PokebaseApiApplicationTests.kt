package com.pokebase.api

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.assertEquals

@SpringBootTest
@Import(PostgresTestConfig::class)
class PokebaseApiApplicationTests @Autowired constructor(
    private val jdbcTemplate: JdbcTemplate,
) {

    @Test
    fun contextLoads() {
    }

    @Test
    fun `liquibase manages the schema on PostgreSQL`() {
        val historyTables = jdbcTemplate.queryForObject(
            "select count(*) from information_schema.tables where table_name = 'databasechangelog'",
            Int::class.java,
        )

        assertEquals(1, historyTables)
    }
}
