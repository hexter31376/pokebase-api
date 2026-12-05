package com.pokebase.api.pokedex.pokemon.domain.values

// 포켓몬이 특성을 가지는 칸의 종류. 선언 순서가 특성 칸을 보여 주는 순서다.
enum class PokemonAbilitySlotKind {
    // 일반 특성 1
    FIRST_REGULAR_ABILITY,

    // 일반 특성 2
    SECOND_REGULAR_ABILITY,

    // 숨겨진 특성
    HIDDEN_ABILITY,

    // 특정 개체에서만 나오는 특수 특성
    SPECIAL_ABILITY,
}
