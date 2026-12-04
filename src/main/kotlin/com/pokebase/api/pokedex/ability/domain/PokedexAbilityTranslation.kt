package com.pokebase.api.pokedex.ability.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.PokedexTranslation
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import com.pokebase.api.pokedex.domain.translation.TranslationDescription
import com.pokebase.api.pokedex.domain.translation.values.PokedexDescription
import com.pokebase.api.pokedex.domain.translation.values.PokedexDescriptionConverter
import com.pokebase.api.pokedex.domain.translation.values.PokedexLocale
import com.pokebase.api.pokedex.domain.translation.values.PokedexLocaleConverter
import com.pokebase.api.pokedex.domain.translation.values.PokedexName
import com.pokebase.api.pokedex.domain.translation.values.PokedexNameConverter
import jakarta.persistence.Column
import jakarta.persistence.Convert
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

    @field:Column(name = "locale", nullable = false, length = 2, updatable = false)
    @field:Convert(converter = PokedexLocaleConverter::class)
    private var localeValue: PokedexLocale = PokedexLocale(locale)

    override val locale: String get() = localeValue.value

    @field:Column(name = "name", nullable = false)
    @field:Convert(converter = PokedexNameConverter::class)
    private var nameValue: PokedexName = PokedexName(name)

    override val name: String get() = nameValue.value

    @field:Column(name = "description", nullable = false, columnDefinition = "text")
    @field:Convert(converter = PokedexDescriptionConverter::class)
    private var descriptionValue: PokedexDescription = PokedexDescription(description)

    override val description: String get() = descriptionValue.value

    override fun copyFor(ownerId: UUID): PokedexAbilityTranslation =
        PokedexAbilityTranslation(locale, name, description).also { it.id = PokedexTranslationRules.idOf(ownerId, locale) }

    override fun rename(name: String) {
        nameValue = PokedexName(name)
    }

    override fun changeDescription(description: String) {
        descriptionValue = PokedexDescription(description)
    }
}
