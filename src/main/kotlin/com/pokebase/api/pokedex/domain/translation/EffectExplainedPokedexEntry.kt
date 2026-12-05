package com.pokebase.api.pokedex.domain.translation

// 번역마다 효과 문장과 특이사항을 가지는 엔티티
interface EffectExplainedPokedexEntry<T> where T : PokedexTranslation<T>, T : TranslationEffectExplanation {
    val translations: List<T>

    fun translatedEffectSentencesIn(localeCode: String): List<String>? =
        translations.findTranslationByLocale(localeCode)?.translatedEffectSentences

    fun translatedSpecialNotesIn(localeCode: String): List<PokedexTranslatedSpecialNote>? =
        translations.findTranslationByLocale(localeCode)?.translatedSpecialNotes

    fun replaceTranslatedEffectSentences(localeCode: String, translatedEffectSentences: List<String>) =
        translations.requireTranslationByLocale(localeCode).replaceTranslatedEffectSentences(translatedEffectSentences)

    fun replaceTranslatedSpecialNotes(localeCode: String, translatedSpecialNotes: List<PokedexTranslatedSpecialNote>) =
        translations.requireTranslationByLocale(localeCode).replaceTranslatedSpecialNotes(translatedSpecialNotes)
}
