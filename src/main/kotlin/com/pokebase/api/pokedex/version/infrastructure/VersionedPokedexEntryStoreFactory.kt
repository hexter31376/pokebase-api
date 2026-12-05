package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsence
import com.pokebase.api.pokedex.version.domain.PokedexVersionEntryAbsenceRepository
import com.pokebase.api.pokedex.version.domain.PokedexVersionInheritance
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/** 항목 종류별 저장소가 공통 의존성을 반복해 받지 않고 버전별 항목 저장소를 만들 수 있게 한다. */
@Component
class VersionedPokedexEntryStoreFactory(
    private val entityManager: EntityManager,
    private val versionInheritance: PokedexVersionInheritance,
    private val pokedexVersionEntryAbsences: PokedexVersionEntryAbsenceRepository,
    private val objectMapper: ObjectMapper,
) {
    fun <T : TranslatedPokedexEntry<*>> create(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        entryEntityType: Class<T>,
        pokedexEntryKeyAttribute: String,
    ): VersionedPokedexEntryStore<T> =
        VersionedPokedexEntryStore(
            entityManager,
            versionInheritance,
            pokedexVersionEntryAbsences,
            pokedexEntryKind,
            entryEntityType,
            pokedexEntryKeyAttribute,
            objectMapper,
        )
}
