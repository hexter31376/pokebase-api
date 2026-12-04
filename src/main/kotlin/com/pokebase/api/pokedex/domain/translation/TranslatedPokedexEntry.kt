package com.pokebase.api.pokedex.domain.translation

import com.pokebase.api.common.domain.Audited

// 번역 이름을 가지는 엔티티
interface TranslatedPokedexEntry<T : PokedexTranslation<T>> : Audited {
    val translations: List<T>

    fun addTranslation(translation: T)

    fun removeTranslation(localeCode: String)

    fun translatedNameIn(localeCode: String): String? =
        translations.findTranslationByLocale(localeCode)?.translatedName

    fun renameTranslation(localeCode: String, translatedName: String) =
        translations.requireTranslationByLocale(localeCode).renameTranslation(translatedName)
}
