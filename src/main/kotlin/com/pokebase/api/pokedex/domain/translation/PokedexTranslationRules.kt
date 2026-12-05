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

    fun validateTranslatedEffectSentences(translatedEffectSentences: List<String>) {
        require(translatedEffectSentences.all { it.isNotBlank() }) { "효과 문장은 비어 있을 수 없습니다." }
    }

    fun validateTranslatedSpecialNotes(translatedSpecialNotes: List<PokedexTranslatedSpecialNote>) {
        require(translatedSpecialNotes.all { it.translatedNoteText.isNotBlank() }) { "특이사항 문장은 비어 있을 수 없습니다." }
    }

    private fun validateTranslation(translation: PokedexTranslation<*>) {
        validateTranslationLocaleCode(translation.localeCode)
        validateTranslatedName(translation.translatedName)
        (translation as? TranslationDescription)?.let { validateTranslatedDescription(it.translatedDescription) }
        (translation as? TranslationEffectExplanation)?.let {
            validateTranslatedEffectSentences(it.translatedEffectSentences)
            validateTranslatedSpecialNotes(it.translatedSpecialNotes)
        }
    }

    /**
     * 같은 언어의 저장된 번역 행을 재사용할 때, 새 번역의 이름·설명·효과 문장·특이사항을 그 행에 옮겨 적는다.
     * 번역이 가진 내용 종류가 늘어나면 이 함수에만 추가한다.
     */
    fun overwriteTranslatedContent(targetTranslation: PokedexTranslation<*>, sourceTranslation: PokedexTranslation<*>) {
        targetTranslation.renameTranslation(sourceTranslation.translatedName)
        if (targetTranslation is TranslationDescription && sourceTranslation is TranslationDescription) {
            targetTranslation.changeTranslationDescription(sourceTranslation.translatedDescription)
        }
        if (targetTranslation is TranslationEffectExplanation && sourceTranslation is TranslationEffectExplanation) {
            targetTranslation.replaceTranslatedEffectSentences(sourceTranslation.translatedEffectSentences)
            targetTranslation.replaceTranslatedSpecialNotes(sourceTranslation.translatedSpecialNotes)
        }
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
            ?.also { removedTranslation -> overwriteTranslatedContent(removedTranslation, translation) }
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
