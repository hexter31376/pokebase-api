package com.pokebase.api.pokedex.domain.translation

// 설명을 함께 가지는 번역
interface Describable {
    val description: String?

    fun changeDescription(description: String?)
}
