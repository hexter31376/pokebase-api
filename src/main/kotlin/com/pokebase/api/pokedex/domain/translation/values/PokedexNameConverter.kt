package com.pokebase.api.pokedex.domain.translation.values

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter
class PokedexNameConverter : AttributeConverter<PokedexName, String> {
    override fun convertToDatabaseColumn(attribute: PokedexName?): String? = attribute?.value

    override fun convertToEntityAttribute(dbData: String?): PokedexName? = dbData?.let(::PokedexName)
}
