package com.pokebase.api.pokedex.ability.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.PokedexTranslatedSpecialNote
import com.pokebase.api.pokedex.domain.translation.PokedexTranslation
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import com.pokebase.api.pokedex.domain.translation.TranslationDescription
import com.pokebase.api.pokedex.domain.translation.TranslationEffectExplanation
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OrderColumn
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "pokemon_ability_translation",
    uniqueConstraints = [UniqueConstraint(columnNames = ["ability_id", "locale"])],
)
class PokemonAbilityTranslation(
    localeCode: String,
    translatedName: String,
    translatedDescription: String = "",
    translatedEffectSentences: List<String> = emptyList(),
    translatedSpecialNotes: List<PokedexTranslatedSpecialNote> = emptyList(),
) : BaseEntity(), PokedexTranslation<PokemonAbilityTranslation>, TranslationDescription, TranslationEffectExplanation {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @field:Column(name = "locale", nullable = false, length = 2, updatable = false)
    override var localeCode: String = localeCode
        protected set

    @field:Column(name = "name", nullable = false)
    override var translatedName: String = translatedName
        protected set

    // 특성 전체를 소개하는 문장. 설명이 없는 번역은 빈 문자열로 저장한다.
    @field:Column(name = "description", nullable = false, columnDefinition = "text")
    override var translatedDescription: String = translatedDescription
        protected set

    // 출력할 때 1, 2, 3 번호를 붙이는 효과 문장. 순서를 sentence_order로 보존한다.
    @field:ElementCollection(fetch = FetchType.EAGER)
    @field:CollectionTable(
        name = "pokemon_ability_translation_effect_sentence",
        joinColumns = [JoinColumn(name = "ability_translation_id")],
    )
    @field:OrderColumn(name = "sentence_order")
    @field:Column(name = "translated_effect_sentence", nullable = false, columnDefinition = "text")
    private var translatedEffectSentenceEntries: MutableList<String> = translatedEffectSentences.toMutableList()

    // 이 특성에만 해당하는 무효·조건·상호작용 문장. 태그에서 공통으로 붙는 특이사항은 저장하지 않는다.
    @field:ElementCollection(fetch = FetchType.EAGER)
    @field:CollectionTable(
        name = "pokemon_ability_translation_special_note",
        joinColumns = [JoinColumn(name = "ability_translation_id")],
    )
    @field:OrderColumn(name = "note_order")
    private var translatedSpecialNoteEntries: MutableList<PokedexTranslatedSpecialNote> =
        translatedSpecialNotes.mapTo(mutableListOf()) { it.copyAsNewSpecialNote() }

    override val translatedEffectSentences: List<String> get() = translatedEffectSentenceEntries.toList()

    override val translatedSpecialNotes: List<PokedexTranslatedSpecialNote> get() = translatedSpecialNoteEntries.toList()

    override fun copyAsNewTranslation(): PokemonAbilityTranslation =
        PokemonAbilityTranslation(
            localeCode,
            translatedName,
            translatedDescription,
            translatedEffectSentences,
            translatedSpecialNotes,
        )

    override fun renameTranslation(translatedName: String) {
        PokedexTranslationRules.validateTranslatedName(translatedName)
        this.translatedName = translatedName
    }

    override fun changeTranslationDescription(translatedDescription: String) {
        PokedexTranslationRules.validateTranslatedDescription(translatedDescription)
        this.translatedDescription = translatedDescription
    }

    // 영속 컬렉션 객체는 유지하고 내용만 바꿔야 JPA가 변경을 추적한다.
    override fun replaceTranslatedEffectSentences(translatedEffectSentences: List<String>) {
        PokedexTranslationRules.validateTranslatedEffectSentences(translatedEffectSentences)
        translatedEffectSentenceEntries.clear()
        translatedEffectSentenceEntries.addAll(translatedEffectSentences)
    }

    override fun replaceTranslatedSpecialNotes(translatedSpecialNotes: List<PokedexTranslatedSpecialNote>) {
        PokedexTranslationRules.validateTranslatedSpecialNotes(translatedSpecialNotes)
        translatedSpecialNoteEntries.clear()
        translatedSpecialNotes.mapTo(translatedSpecialNoteEntries) { it.copyAsNewSpecialNote() }
    }
}
