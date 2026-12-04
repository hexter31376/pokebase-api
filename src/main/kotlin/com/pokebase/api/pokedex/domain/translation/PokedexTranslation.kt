package com.pokebase.api.pokedex.domain.translation

import com.pokebase.api.common.domain.Audited
import java.util.UUID

// 한 언어의 번역 이름
interface PokedexTranslation<T : PokedexTranslation<T>> : Audited {
    val locale: String
    val name: String

    // 소유자와 언어로 식별자를 정한 사본을 만든다. 소유자끼리 번역 객체를 공유하지 않게 한다.
    fun copyFor(ownerId: UUID): T

    fun rename(name: String)
}
