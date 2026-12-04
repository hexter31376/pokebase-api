package com.pokebase.api.pokedex.domain.translation.values

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter
class PokedexDescriptionConverter : AttributeConverter<PokedexDescription, String> {
    override fun convertToDatabaseColumn(attribute: PokedexDescription?): String? = attribute?.value

    override fun convertToEntityAttribute(dbData: String?): PokedexDescription? = dbData?.let(::PokedexDescription)
}
