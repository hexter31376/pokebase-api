package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.PokedexTranslation
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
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
    name = "pokemon_translation",
    uniqueConstraints = [UniqueConstraint(columnNames = ["pokemon_id", "locale"])],
)
class PokemonTranslation(
    locale: String,
    name: String,
) : BaseEntity(), PokedexTranslation<PokemonTranslation> {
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

    override fun copyFor(ownerId: UUID): PokemonTranslation =
        PokemonTranslation(locale, name).also { it.id = PokedexTranslationRules.idOf(ownerId, locale) }

    override fun rename(name: String) {
        nameValue = PokedexName(name)
    }
}
