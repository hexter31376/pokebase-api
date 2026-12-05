package com.pokebase.api.pokedex.domain.translation

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated

/** 한 언어로 적은 특이사항 문장 하나. 종류는 언어와 무관하고 문장만 번역된다. */
@Embeddable
class PokedexTranslatedSpecialNote(
    specialNoteKind: PokedexSpecialNoteKind,
    translatedNoteText: String,
) {
    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "special_note_kind", nullable = false, length = 40)
    var specialNoteKind: PokedexSpecialNoteKind = specialNoteKind
        protected set

    @field:Column(name = "translated_note_text", nullable = false, columnDefinition = "text")
    var translatedNoteText: String = translatedNoteText
        protected set

    // 값 객체를 두 번역의 컬렉션이 함께 참조하지 않도록 사본을 만든다.
    fun copyAsNewSpecialNote(): PokedexTranslatedSpecialNote = PokedexTranslatedSpecialNote(specialNoteKind, translatedNoteText)

    override fun equals(other: Any?): Boolean =
        other is PokedexTranslatedSpecialNote &&
            specialNoteKind == other.specialNoteKind &&
            translatedNoteText == other.translatedNoteText

    override fun hashCode(): Int = 31 * specialNoteKind.hashCode() + translatedNoteText.hashCode()

    override fun toString(): String = "[${specialNoteKind.displayLabel}] $translatedNoteText"
}
