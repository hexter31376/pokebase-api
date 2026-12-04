package com.pokebase.api.pokedex.item.domain.values

// 아이템의 대표 분류. 구체적인 진화 조건은 PokemonEvolution.itemKey 관계로 표현한다.
enum class PokedexItemCategory {
    GENERAL,
    BERRY,
    MEGA_STONE,
    EVOLUTION_ITEM,
    POKE_BALL,
}
