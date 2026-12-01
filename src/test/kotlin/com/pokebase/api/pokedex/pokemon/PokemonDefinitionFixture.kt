package com.pokebase.api.pokedex.pokemon

import com.pokebase.api.pokedex.pokemon.domain.Pokemon
import com.pokebase.api.pokedex.pokemon.domain.PokemonAbility
import com.pokebase.api.pokedex.pokemon.domain.PokemonDefinition
import com.pokebase.api.pokedex.pokemon.domain.PokemonMove
import com.pokebase.api.pokedex.pokemon.domain.PokemonType
import java.util.UUID

fun Pokemon.definedWith(
    typeKey: UUID,
    types: List<PokemonType> = listOf(PokemonType(id, typeKey, 1)),
    abilities: List<PokemonAbility> = emptyList(),
    moves: List<PokemonMove> = emptyList(),
) = PokemonDefinition(this, types, abilities, moves)
