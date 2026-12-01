package com.pokebase.api.pokedex.version.domain

import java.util.UUID

interface PokedexVersionRepository {
    fun save(version: PokedexVersion): PokedexVersion
    fun findById(id: UUID): PokedexVersion?
    fun findByCode(code: String): PokedexVersion?
}
