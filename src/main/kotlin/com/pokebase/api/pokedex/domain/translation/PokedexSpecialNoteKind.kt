package com.pokebase.api.pokedex.domain.translation

/**
 * 도감 항목 하나에만 해당하는 특이사항 문장의 종류.
 * 태그에서 공통으로 붙는 특이사항은 각 도메인의 태그 열거형이 가지며, 여기에는 항목 고유의 문장만 분류한다.
 */
enum class PokedexSpecialNoteKind(val displayLabel: String) {
    // 효과가 없는 대상 (예: 불꽃타입은 화상 상태가 되지 않는다.)
    NO_EFFECT_TARGET("무효"),

    // 발동 조건, 지속 시간, 성공·실패 조건 (예: 뜨거운바위를 지니면 8턴 동안 이어진다.)
    ACTIVATION_CONDITION("조건"),

    // 다른 특성·도구·기술과의 상호작용 (예: 날씨부정 포켓몬이 필드에 있으면 날씨의 효과가 없다.)
    INTERACTION_WITH_OTHER_EFFECTS("상호작용"),
}
