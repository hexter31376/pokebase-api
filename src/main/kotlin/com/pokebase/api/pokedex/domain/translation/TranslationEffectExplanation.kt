package com.pokebase.api.pokedex.domain.translation

/**
 * 효과를 문장으로 설명하는 번역.
 * 효과 문장은 출력할 때 번호를 붙이는 순서 있는 목록이고, 특이사항은 항목 고유의 무효·조건·상호작용 문장이다.
 * 나중에 템플릿과 코드 값으로 옮기기 전까지 완성된 문장을 그대로 저장한다.
 */
interface TranslationEffectExplanation {
    val translatedEffectSentences: List<String>
    val translatedSpecialNotes: List<PokedexTranslatedSpecialNote>

    fun replaceTranslatedEffectSentences(translatedEffectSentences: List<String>)

    fun replaceTranslatedSpecialNotes(translatedSpecialNotes: List<PokedexTranslatedSpecialNote>)
}
