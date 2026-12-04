package com.pokebase.api.pokedex.domain.translation

internal object PokedexTranslationRules {
    private const val REQUIRED_TRANSLATION_LOCALE_CODE = "en"
    private val SUPPORTED_TRANSLATION_LOCALE_CODES = setOf(REQUIRED_TRANSLATION_LOCALE_CODE, "ko", "ja")

    fun validateTranslationLocaleCode(localeCode: String) {
        require(localeCode in SUPPORTED_TRANSLATION_LOCALE_CODES) { "지원하는 언어는 en, ko, ja입니다." }
    }

    fun validateTranslatedName(translatedName: String) {
        require(translatedName.isNotBlank()) { "번역 이름은 비어 있을 수 없습니다." }
    }

    fun validateTranslatedDescription(translatedDescription: String) {
        require(translatedDescription.isEmpty() || translatedDescription.isNotBlank()) {
            "설명이 없으면 빈 문자열을 사용해야 합니다."
        }
    }

    private fun validateTranslation(translation: PokedexTranslation<*>) {
        validateTranslationLocaleCode(translation.localeCode)
        validateTranslatedName(translation.translatedName)
        (translation as? TranslationDescription)?.let { validateTranslatedDescription(it.translatedDescription) }
    }

    fun <T : PokedexTranslation<T>> validateTranslations(translations: List<T>) {
        translations.forEach(::validateTranslation)
        require(translations.any { it.localeCode == REQUIRED_TRANSLATION_LOCALE_CODE }) { "영어 이름은 필수입니다." }
        require(translations.map { it.localeCode }.distinct().size == translations.size) {
            "같은 언어의 번역은 중복될 수 없습니다."
        }
    }

    // JPA는 삭제보다 추가를 먼저 실행하므로, 방금 삭제한 언어는 새 행 대신 기존 번역을 되살린다.
    fun <T : PokedexTranslation<T>> addTranslation(
        translations: MutableList<T>,
        removedTranslations: List<T>,
        translation: T,
    ) {
        validateTranslation(translation)
        require(translations.findTranslationByLocale(translation.localeCode) == null) {
            "같은 언어의 번역은 중복될 수 없습니다."
        }
        val translationToAdd = removedTranslations.findTranslationByLocale(translation.localeCode)
            ?.apply {
                renameTranslation(translation.translatedName)
                if (this is TranslationDescription && translation is TranslationDescription) {
                    changeTranslationDescription(translation.translatedDescription)
                }
            }
            ?: translation.copyAsNewTranslation()
        translations.add(translationToAdd)
    }

    fun <T : PokedexTranslation<T>> removeTranslation(
        translations: MutableList<T>,
        localeCode: String,
    ): List<T> {
        require(localeCode != REQUIRED_TRANSLATION_LOCALE_CODE) { "영어 이름은 필수입니다." }
        val removedTranslations = translations.filter { it.localeCode == localeCode }
        translations.removeAll(removedTranslations)
        return removedTranslations
    }
}

internal fun <T : PokedexTranslation<*>> List<T>.findTranslationByLocale(localeCode: String): T? =
    firstOrNull { it.localeCode == localeCode }

internal fun <T : PokedexTranslation<*>> List<T>.requireTranslationByLocale(localeCode: String): T =
    findTranslationByLocale(localeCode) ?: throw IllegalArgumentException("등록되지 않은 번역 언어입니다: $localeCode")
