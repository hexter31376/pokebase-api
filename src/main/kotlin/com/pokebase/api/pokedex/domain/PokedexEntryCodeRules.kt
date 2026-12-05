package com.pokebase.api.pokedex.domain

/**
 * 특성·기술·도구 등 도감 항목 코드의 형식 규칙. 타입 코드는 18종 영문 이름뿐이라 PokedexType이 더 좁게 검사한다.
 * 코드는 영문 소문자와 숫자만 쓴다 (예: `levitate`, `thunderwave`, `asoneglastrier`).
 */
internal object PokedexEntryCodeRules {
    const val MAX_POKEDEX_ENTRY_CODE_LENGTH = 40
    private val POKEDEX_ENTRY_CODE_PATTERN = Regex("[a-z0-9]{1,$MAX_POKEDEX_ENTRY_CODE_LENGTH}")

    fun requireLowercaseAlphanumericPokedexEntryCode(pokedexEntryCode: String, pokedexEntryCodeLabel: String) =
        require(POKEDEX_ENTRY_CODE_PATTERN.matches(pokedexEntryCode)) {
            "$pokedexEntryCodeLabel 코드는 영문 소문자와 숫자로 ${MAX_POKEDEX_ENTRY_CODE_LENGTH}자 이내여야 합니다: $pokedexEntryCode"
        }
}
