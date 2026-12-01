package com.pokebase.api.pokedex.domain.translation

import java.util.UUID

internal object TranslationRules {
    private const val REQUIRED_LOCALE = "en"
    private val SUPPORTED_LOCALES = setOf(REQUIRED_LOCALE, "ko", "ja")

    fun validLocale(locale: String): String {
        require(locale in SUPPORTED_LOCALES) { "지원하는 언어는 en, ko, ja입니다." }
        return locale
    }

    fun validName(name: String): String {
        require(name.isNotBlank()) { "번역 이름은 비어 있을 수 없습니다." }
        return name
    }

    fun validDescription(description: String?): String? {
        require(description?.isBlank() != true) { "설명이 없으면 null을 사용해야 합니다." }
        return description
    }

    // 같은 소유자·언어의 번역을 다시 저장해도 같은 행을 갱신하게 한다.
    fun idOf(ownerId: UUID, locale: String): UUID =
        UUID.nameUUIDFromBytes("$ownerId:$locale".toByteArray())

    // 호출자의 컬렉션·번역 객체와 분리된 사본을 반환한다.
    fun <T : Translation<T>> validEntries(ownerId: UUID, translations: List<T>): MutableList<T> {
        require(translations.any { it.locale == REQUIRED_LOCALE }) { "영어 이름은 필수입니다." }
        require(translations.map { it.locale }.distinct().size == translations.size) {
            "같은 언어의 번역은 중복될 수 없습니다."
        }
        return translations.mapTo(mutableListOf()) { it.copyFor(ownerId) }
    }

    // JPA는 삭제보다 추가를 먼저 실행하므로, 방금 삭제한 언어는 새 행 대신 기존 번역을 되살린다.
    fun <T : Translation<T>> add(ownerId: UUID, entries: MutableList<T>, removed: List<T>, translation: T) {
        require(entries.findIn(translation.locale) == null) { "같은 언어의 번역은 중복될 수 없습니다." }
        val restored = removed.findIn(translation.locale)
        if (restored == null) {
            entries.add(translation.copyFor(ownerId))
        } else {
            overwrite(restored, translation)
            entries.add(restored)
        }
    }

    fun <T : Translation<T>> remove(entries: MutableList<T>, locale: String): List<T> {
        require(locale != REQUIRED_LOCALE) { "영어 이름은 필수입니다." }
        val removed = entries.filter { it.locale == locale }
        entries.removeAll(removed)
        return removed
    }

    private fun overwrite(target: Translation<*>, source: Translation<*>) {
        target.rename(source.name)
        if (target is Describable && source is Describable) {
            target.changeDescription(source.description)
        }
    }
}

internal fun <T : Translation<*>> List<T>.findIn(locale: String): T? = firstOrNull { it.locale == locale }

internal fun <T : Translation<*>> List<T>.requireIn(locale: String): T =
    requireNotNull(findIn(locale)) { "등록되지 않은 번역 언어입니다: $locale" }
