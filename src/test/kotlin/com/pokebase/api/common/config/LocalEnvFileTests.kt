package com.pokebase.api.common.config

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class LocalEnvFileTests {
    @Test
    fun `accepts comments blank lines and plain values`() {
        LocalEnvFile.requireSupported(
            listOf("# 로컬 설정", "", "POSTGRES_DB=pokebase", "POSTGRES_PASSWORD=aB3._-", "POSTGRES_PORT=5432"),
        )
    }

    @Test
    fun `rejects values read differently by compose and spring`() {
        val unsupported = listOf(
            "POSTGRES_PASSWORD='secret'", "POSTGRES_PASSWORD=\"secret\"", "POSTGRES_PASSWORD=secret # 주석",
            "POSTGRES_PASSWORD=secret ", "POSTGRES_PASSWORD= secret", "POSTGRES_PASSWORD = secret",
            "POSTGRES_PASSWORD=se\\cret", "POSTGRES_PASSWORD=\\u0041", "POSTGRES_PASSWORD=\$HOME",
            "POSTGRES_PASSWORD=", "POSTGRES_PASSWORD", "POSTGRES_PASSWORD: secret", "export POSTGRES_PASSWORD=secret",
            "! 주석", " # 주석",
        )
        for (line in unsupported) {
            assertFailsWith<IllegalArgumentException>(line) { LocalEnvFile.requireSupported(listOf(line)) }
        }
    }

    @Test
    fun `rejects repeated names without exposing values`() {
        val failure = assertFailsWith<IllegalArgumentException> {
            LocalEnvFile.requireSupported(listOf("POSTGRES_PASSWORD=first", "POSTGRES_PASSWORD=second"))
        }
        assertFalse(failure.message.orEmpty().contains("second"))

        val malformed = assertFailsWith<IllegalArgumentException> {
            LocalEnvFile.requireSupported(listOf("POSTGRES_PASSWORD='secret'"))
        }
        assertFalse(malformed.message.orEmpty().contains("secret"))
    }
}
