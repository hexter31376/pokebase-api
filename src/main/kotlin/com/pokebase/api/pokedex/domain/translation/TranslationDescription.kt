package com.pokebase.api.pokedex.domain.translation

// 설명을 함께 가지는 번역
interface TranslationDescription {
    val translatedDescription: String

    fun changeTranslationDescription(translatedDescription: String)
}
