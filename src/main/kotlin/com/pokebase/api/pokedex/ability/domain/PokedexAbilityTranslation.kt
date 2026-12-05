package com.pokebase.api.pokedex.ability.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.PokedexTranslation
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import com.pokebase.api.pokedex.domain.translation.TranslationDescription
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "ability_translation",
    uniqueConstraints = [UniqueConstraint(columnNames = ["ability_id", "locale"])],
)
class PokedexAbilityTranslation(
    localeCode: String,
    translatedName: String,
    translatedDescription: String = "",
) : BaseEntity(), PokedexTranslation<PokedexAbilityTranslation>, TranslationDescription {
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

    // 설명이 없는 번역은 빈 문자열로 저장한다.
    @field:Column(name = "description", nullable = false, columnDefinition = "text")
    override var translatedDescription: String = translatedDescription
        protected set

    override fun copyAsNewTranslation(): PokedexAbilityTranslation =
        PokedexAbilityTranslation(localeCode, translatedName, translatedDescription)

    override fun renameTranslation(translatedName: String) {
        PokedexTranslationRules.validateTranslatedName(translatedName)
        this.translatedName = translatedName
    }

    override fun changeTranslationDescription(translatedDescription: String) {
        PokedexTranslationRules.validateTranslatedDescription(translatedDescription)
        this.translatedDescription = translatedDescription
    }
}
