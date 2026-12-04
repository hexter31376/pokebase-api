package com.pokebase.api.pokedex.domain.translation.values

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter
class PokedexLocaleConverter : AttributeConverter<PokedexLocale, String> {
    override fun convertToDatabaseColumn(attribute: PokedexLocale?): String? = attribute?.value

    override fun convertToEntityAttribute(dbData: String?): PokedexLocale? = dbData?.let(::PokedexLocale)
}
