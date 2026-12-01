package com.pokebase.api.pokedex.domain

// 소문자와 숫자를 하이픈으로 잇는 식별 문자열. 예: 4, champions, champions-2
internal object SlugFormat {
    const val MAX_LENGTH = 50
    private val PATTERN = Regex("[a-z0-9]+(-[a-z0-9]+)*")

    fun matches(value: String): Boolean = value.length <= MAX_LENGTH && PATTERN.matches(value)
}
