package com.pokebase.api.pokedex.ability.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.Describable
import com.pokebase.api.pokedex.domain.translation.Translation
import com.pokebase.api.pokedex.domain.translation.TranslationRules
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
class AbilityTranslation(
    locale: String,
    name: String,
    description: String? = null,
) : BaseEntity(), Translation<AbilityTranslation>, Describable {
    @field:Id
    var id: UUID = UUID.randomUUID()
        protected set

    @field:Column(nullable = false, length = 2, updatable = false)
    override var locale: String = TranslationRules.validLocale(locale)
        protected set

    @field:Column(nullable = false)
    override var name: String = TranslationRules.validName(name)
        protected set

    @field:Column(columnDefinition = "text")
    override var description: String? = TranslationRules.validDescription(description)
        protected set

    override fun copyFor(ownerId: UUID): AbilityTranslation =
        AbilityTranslation(locale, name, description).also { it.id = TranslationRules.idOf(ownerId, locale) }

    override fun rename(name: String) {
        this.name = TranslationRules.validName(name)
    }

    override fun changeDescription(description: String?) {
        this.description = TranslationRules.validDescription(description)
    }
}
