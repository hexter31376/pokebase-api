package com.pokebase.api.pokedex.domain.translation

// 번역 설명을 가지는 엔티티
interface Described<T> where T : Translation<T>, T : Describable {
    val translations: List<T>

    fun descriptionIn(locale: String): String? = translations.findIn(locale)?.description

    fun changeDescription(locale: String, description: String?) =
        translations.requireIn(locale).changeDescription(description)
}
