package com.pokebase.api.pokedex.domain.translation

// 번역 이름을 가지는 엔티티
interface TranslatedPokedexEntry<T : PokedexTranslation<T>> {

    val translations: List<T>

    fun addTranslation(translation: T)

    fun removeTranslation(locale: String)

    fun nameIn(locale: String): String? = translations.findIn(locale)?.name

    fun rename(locale: String, name: String) = translations.requireIn(locale).rename(name)
}
