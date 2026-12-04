package com.pokebase.api.pokedex.ability.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.TranslationDescription
import com.pokebase.api.pokedex.domain.translation.PokedexTranslation
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "ability_translation",
    uniqueConstraints = [UniqueConstraint(columnNames = ["ability_id", "locale"])],
)
class PokedexAbilityTranslation(
    locale: String,
    name: String,
    description: String = "",
) : BaseEntity(), PokedexTranslation<PokedexAbilityTranslation>, TranslationDescription {
    @field:Id
    var id: UUID = UUID.randomUUID()
        protected set

    @field:Column(nullable = false, length = 2, updatable = false)
    override var locale: String = locale
        protected set

    @field:Column(nullable = false)
    override var name: String = name
        protected set

    @field:Column(nullable = false, columnDefinition = "text")
    override var description: String = description
        protected set

    init {
        PokedexTranslationRules.validateLocale(locale)
        PokedexTranslationRules.validateName(name)
        PokedexTranslationRules.validateDescription(description)
    }

    override fun copyFor(ownerId: UUID): PokedexAbilityTranslation =
        PokedexAbilityTranslation(locale, name, description).also { it.id = PokedexTranslationRules.idOf(ownerId, locale) }

    override fun rename(name: String) {
        PokedexTranslationRules.validateName(name)
        this.name = name
    }

    override fun changeDescription(description: String) {
        PokedexTranslationRules.validateDescription(description)
        this.description = description
    }
}
