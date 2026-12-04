package com.pokebase.api.pokedex.domain.translation

import com.pokebase.api.common.domain.Audited

// 한 언어의 번역 이름
interface PokedexTranslation<T : PokedexTranslation<T>> : Audited {
    val localeCode: String
    val translatedName: String

    // 번역 객체를 다른 도감 항목과 공유하지 않도록, 저장 식별자가 없는 새 사본을 만든다.
    fun copyAsNewTranslation(): T

    fun renameTranslation(translatedName: String)
}
