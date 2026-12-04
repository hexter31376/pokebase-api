package com.pokebase.api.pokedex.domain.translation

import java.util.UUID

internal class PokedexTranslationRules private constructor() {
    companion object {
        private const val REQUIRED_LOCALE = "en"
        private val SUPPORTED_LOCALES = setOf(REQUIRED_LOCALE, "ko", "ja")

        fun validateLocale(locale: String) {
            require(locale in SUPPORTED_LOCALES) { "지원하는 언어는 en, ko, ja입니다." }
        }

        fun validateName(name: String) {
            require(name.isNotBlank()) { "번역 이름은 비어 있을 수 없습니다." }
        }

        fun validateDescription(description: String) {
            require(description.isEmpty() || description.isNotBlank()) { "설명이 없으면 빈 문자열을 사용해야 합니다." }
        }

        // 같은 소유자·언어의 번역을 다시 저장해도 같은 행을 갱신하게 한다.
        fun idOf(ownerId: UUID, locale: String): UUID =
            UUID.nameUUIDFromBytes("$ownerId:$locale".toByteArray())

        fun <T : PokedexTranslation<T>> validateTranslations(translations: List<T>) {
            require(translations.any { it.locale == REQUIRED_LOCALE }) { "영어 이름은 필수입니다." }
            require(translations.map { it.locale }.distinct().size == translations.size) {
                "같은 언어의 번역은 중복될 수 없습니다."
            }
        }

        // JPA는 삭제보다 추가를 먼저 실행하므로, 방금 삭제한 언어는 새 행 대신 기존 번역을 되살린다.
        fun <T : PokedexTranslation<T>> add(ownerId: UUID, translations: MutableList<T>, removedTranslations: List<T>, translation: T) {
            translations.findIn(translation.locale)?.let {
                throw IllegalArgumentException("같은 언어의 번역은 중복될 수 없습니다.")
            }
            val restoredTranslation = removedTranslations.findIn(translation.locale)
            if (restoredTranslation == null) {
                translations.add(translation.copyFor(ownerId))
            } else {
                restoredTranslation.rename(translation.name)
                if (restoredTranslation is TranslationDescription && translation is TranslationDescription) {
                    restoredTranslation.changeDescription(translation.description)
                }
                translations.add(restoredTranslation)
            }
        }

        fun <T : PokedexTranslation<T>> remove(translations: MutableList<T>, locale: String): List<T> {
            require(locale != REQUIRED_LOCALE) { "영어 이름은 필수입니다." }
            val removedTranslations = translations.filter { it.locale == locale }
            translations.removeAll(removedTranslations)
            return removedTranslations
        }
    }
}

internal fun <T : PokedexTranslation<*>> List<T>.findIn(locale: String): T? = firstOrNull { it.locale == locale }

internal fun <T : PokedexTranslation<*>> List<T>.requireIn(locale: String): T =
    findIn(locale) ?: throw IllegalArgumentException("등록되지 않은 번역 언어입니다: $locale")
