package com.pokebase.api.pokedex.version

import com.pokebase.api.pokedex.version.domain.PokedexVersion
import java.util.UUID

// 여러 테스트가 데이터베이스를 공유해도 코드가 겹치지 않게 한다.
fun pokedexVersion(
    pokedexVersionDisplayName: String,
    parentPokedexVersionId: Long? = null,
    pokedexVersionId: Long? = null,
): PokedexVersion {
    val generatedPokedexVersionCode = "v-${UUID.randomUUID()}"
    return PokedexVersion(
        pokedexVersionCode = generatedPokedexVersionCode,
        pokedexVersionDisplayName = pokedexVersionDisplayName,
        parentPokedexVersionId = parentPokedexVersionId,
        pokedexVersionId = pokedexVersionId,
    )
}
