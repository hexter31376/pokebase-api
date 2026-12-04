package com.pokebase.api.pokedex.domain.translation

import java.util.UUID

internal class PokedexTranslationRules private constructor() {

    companion object {

        private const val REQUIRED_LOCALE = "en"
        private val SUPPORTED_LOCALES = setOf(REQUIRED_LOCALE, "ko", "ja")

        // 도감에서 지원하는 언어 코드(en, ko, ja)인지 검사한다.
        fun validateLocale(locale: String) {
            require(locale in SUPPORTED_LOCALES) { "지원하는 언어는 en, ko, ja입니다." }
        }

        // 번역 이름은 필수이며 빈 문자열이나 공백만 있는 값은 허용하지 않는다.
        fun validateName(name: String) {
            require(name.isNotBlank()) { "번역 이름은 비어 있을 수 없습니다." }
        }

        // 설명 없음은 빈 문자열로 표현하며, 공백만 있는 설명은 허용하지 않는다.
        fun validateDescription(description: String) {
            require(description.isEmpty() || description.isNotBlank()) { "설명이 없으면 빈 문자열을 사용해야 합니다." }
        }

        // 같은 소유자·언어의 번역을 다시 저장해도 같은 행을 갱신하게 한다.
        fun idOf(ownerId: UUID, locale: String): UUID =
            UUID.nameUUIDFromBytes("$ownerId:$locale".toByteArray())

        // 영어 번역이 반드시 포함되고, 같은 언어의 번역이 중복되지 않는지 검사한다.
        fun <T : PokedexTranslation<T>> validateTranslations(translations: List<T>) {
            require(translations.any { it.locale == REQUIRED_LOCALE }) { "영어 이름은 필수입니다." }
            require(translations.map { it.locale }.distinct().size == translations.size) {
                "같은 언어의 번역은 중복될 수 없습니다."
            }
        }

        // 같은 언어가 이미 있으면 거부하고, 전달받은 번역을 소유자용 사본으로 추가하거나 삭제했던 객체를 복원한다.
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

        // 영어 외의 번역을 목록에서 삭제하고, 재추가 시 복원할 수 있도록 삭제한 객체들을 반환한다.
        fun <T : PokedexTranslation<T>> remove(translations: MutableList<T>, locale: String): List<T> {
            require(locale != REQUIRED_LOCALE) { "영어 이름은 필수입니다." }
            val removedTranslations = translations.filter { it.locale == locale }
            translations.removeAll(removedTranslations)
            return removedTranslations
        }
    }
}

// 해당 언어의 번역을 조회하며, 등록되어 있지 않으면 null을 반환한다.
internal fun <T : PokedexTranslation<*>> List<T>.findIn(locale: String): T? = firstOrNull { it.locale == locale }

// 수정 대상처럼 반드시 존재해야 하는 번역을 조회하며, 없으면 예외를 던진다.
internal fun <T : PokedexTranslation<*>> List<T>.requireIn(locale: String): T =
    findIn(locale) ?: throw IllegalArgumentException("등록되지 않은 번역 언어입니다: $locale")
