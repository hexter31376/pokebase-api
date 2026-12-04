package com.pokebase.api.pokedex.domain.translation

// 번역 설명을 가지는 엔티티
interface DescribedPokedexEntry<T> where T : PokedexTranslation<T>, T : TranslationDescription {
    val translations: List<T>

    fun translatedDescriptionIn(localeCode: String): String? =
        translations.findTranslationByLocale(localeCode)?.translatedDescription

    fun changeTranslationDescription(localeCode: String, translatedDescription: String) =
        translations.requireTranslationByLocale(localeCode).changeTranslationDescription(translatedDescription)
}
