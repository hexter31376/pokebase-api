package com.pokebase.api.pokedex.reference.domain

/**
 * 공격 타입 하나가 방어 타입 하나에 주는 피해 배율.
 * 복합 타입의 배율은 각 방어 타입의 배율을 곱해 계산하므로 따로 저장하지 않는다.
 */
enum class PokedexTypeEffectiveness(val damageMultiplier: Double) {
    SUPER_EFFECTIVE(2.0),
    NEUTRAL(1.0),
    NOT_VERY_EFFECTIVE(0.5),
    NO_EFFECT(0.0),
}
