package com.pokebase.api.pokedex.domain.translation

import java.util.UUID

// 한 언어의 번역 이름
interface Translation {
    val locale: String
    val name: String

    // 소유자와 언어로 식별자를 정한다. 소유자가 번역을 받아들일 때 호출한다.
    fun assignTo(ownerId: UUID)

    fun rename(name: String)
}
