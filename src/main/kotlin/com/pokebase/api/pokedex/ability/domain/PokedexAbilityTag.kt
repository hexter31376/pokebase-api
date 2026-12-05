package com.pokebase.api.pokedex.ability.domain

/**
 * 특성의 검색·분류용 태그. 표시 이름은 특성 설명 문서의 "구분"과 "판정" 칸 표기를 그대로 쓴다.
 * 판정의 부정형(예: 틀깨기 계열에 무시되지 않음)은 태그가 없는 상태로 표현한다.
 * 태그에 공통으로 붙는 특이사항은 [commonSpecialNotes]에 한 번만 적고, 특성마다 반복해 저장하지 않는다.
 */
enum class PokedexAbilityTag(
    val abilityTagGroup: PokedexAbilityTagGroup,
    val displayLabel: String,
    val commonSpecialNotes: List<String> = emptyList(),
) {
    NULLIFIES_OR_HALVES_INCOMING_DAMAGE(PokedexAbilityTagGroup.EFFECT_CATEGORY, "무효·반감"),
    CHANGES_MOVE_POWER(PokedexAbilityTagGroup.EFFECT_CATEGORY, "위력"),
    INFLICTS_OR_PREVENTS_STATUS_CONDITION(PokedexAbilityTagGroup.EFFECT_CATEGORY, "상태 이상"),
    CHANGES_STAT_STAGES(PokedexAbilityTagGroup.EFFECT_CATEGORY, "능력 변화"),
    SETS_OR_USES_WEATHER(PokedexAbilityTagGroup.EFFECT_CATEGORY, "날씨"),
    TRIGGERED_BY_CONTACT(PokedexAbilityTagGroup.EFFECT_CATEGORY, "접촉"),
    RESTORES_HP(PokedexAbilityTagGroup.EFFECT_CATEGORY, "회복"),
    SETS_OR_USES_TERRAIN(PokedexAbilityTagGroup.EFFECT_CATEGORY, "필드"),
    AFFECTS_SWITCHING(PokedexAbilityTagGroup.EFFECT_CATEGORY, "교체"),
    AFFECTS_CRITICAL_HITS(PokedexAbilityTagGroup.EFFECT_CATEGORY, "급소"),

    IGNORED_BY_MOLD_BREAKER_FAMILY(PokedexAbilityTagGroup.BATTLE_RULE_JUDGEMENT, "틀깨기 계열에 무시됨"),
    CANNOT_BE_SUPPRESSED_BY_GASTRO_ACID_OR_NEUTRALIZING_GAS(
        PokedexAbilityTagGroup.BATTLE_RULE_JUDGEMENT,
        "위액·화학변화가스로 지울 수 없음",
    ),
    CANNOT_BE_SWAPPED_BY_SKILL_SWAP(PokedexAbilityTagGroup.BATTLE_RULE_JUDGEMENT, "스킬스왑 불가"),
    CANNOT_BE_COPIED_BY_ROLE_PLAY(PokedexAbilityTagGroup.BATTLE_RULE_JUDGEMENT, "역할로 복사 불가"),
    CANNOT_BE_COPIED_BY_TRACE(PokedexAbilityTagGroup.BATTLE_RULE_JUDGEMENT, "트레이스로 복사 불가"),
    CANNOT_BE_GIVEN_BY_ENTRAINMENT(PokedexAbilityTagGroup.BATTLE_RULE_JUDGEMENT, "동료만들기 불가"),
    CANNOT_BE_INHERITED_BY_RECEIVER(PokedexAbilityTagGroup.BATTLE_RULE_JUDGEMENT, "리시버로 이어받기 불가"),
    CANNOT_BE_COPIED_BY_IMPOSTER_TRANSFORM(PokedexAbilityTagGroup.BATTLE_RULE_JUDGEMENT, "괴짜로 복사 불가"),
    ;

    enum class PokedexAbilityTagGroup(val displayLabel: String) {
        // 특성이 하는 일의 분류. 검색 키워드로 쓴다.
        EFFECT_CATEGORY("구분"),

        // 다른 기술·특성이 이 특성을 무시·복사·교환할 수 있는지에 대한 배틀 판정
        BATTLE_RULE_JUDGEMENT("판정"),
    }
}
