package com.pokebase.api.pokedex.domain.translation

import java.util.UUID

internal class TranslationRules private constructor() {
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

        fun <T : Translation<T>> validateTranslations(translations: List<T>) {
            require(translations.any { it.locale == REQUIRED_LOCALE }) { "영어 이름은 필수입니다." }
            require(translations.map { it.locale }.distinct().size == translations.size) {
                "같은 언어의 번역은 중복될 수 없습니다."
            }
        }

        // JPA는 삭제보다 추가를 먼저 실행하므로, 방금 삭제한 언어는 새 행 대신 기존 번역을 되살린다.
        fun <T : Translation<T>> add(ownerId: UUID, entries: MutableList<T>, removed: List<T>, translation: T) {
            entries.findIn(translation.locale)?.let {
                throw IllegalArgumentException("같은 언어의 번역은 중복될 수 없습니다.")
            }
            val restored = removed.findIn(translation.locale)
            if (restored == null) {
                entries.add(translation.copyFor(ownerId))
            } else {
                restored.rename(translation.name)
                if (restored is Describable && translation is Describable) {
                    restored.changeDescription(translation.description)
                }
                entries.add(restored)
            }
        }

        fun <T : Translation<T>> remove(entries: MutableList<T>, locale: String): List<T> {
            require(locale != REQUIRED_LOCALE) { "영어 이름은 필수입니다." }
            val removed = entries.filter { it.locale == locale }
            entries.removeAll(removed)
            return removed
        }
    }
}

internal fun <T : Translation<*>> List<T>.findIn(locale: String): T? = firstOrNull { it.locale == locale }

internal fun <T : Translation<*>> List<T>.requireIn(locale: String): T =
    findIn(locale) ?: throw IllegalArgumentException("등록되지 않은 번역 언어입니다: $locale")
