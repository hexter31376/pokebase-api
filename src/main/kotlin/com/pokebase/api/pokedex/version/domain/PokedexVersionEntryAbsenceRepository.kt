package com.pokebase.api.pokedex.version.domain

import java.util.UUID

/** 특정 버전에서 항목을 없음으로 표시하거나 표시를 해제하고 그 상태를 조회한다. */
interface PokedexVersionEntryAbsenceRepository {
    /** 지정한 버전에서 항목이 없음으로 표시되어 있는지 확인한다. */
    fun exists(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
    ): Boolean

    /** 주어진 키 중 해당 버전에서 없음으로 표시된 키만 반환한다. */
    fun findAbsentEntryKeys(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
    ): Set<UUID>

    /** 지정한 버전과 항목 종류에 설정된 모든 없음 표시의 키를 반환한다. */
    fun findAllAbsentEntryKeys(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexVersionId: Long,
    ): Set<UUID>

    /** 항목 하나를 없음으로 표시한다. 이미 표시된 경우에도 성공한다. */
    fun mark(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
    )

    /** 여러 항목을 없음으로 표시한다. 이미 표시된 키는 그대로 둔다. */
    fun markAll(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
    )

    /** 항목 하나의 없음 표시를 해제한다. 표시가 없어도 성공한다. */
    fun clear(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKey: UUID,
        pokedexVersionId: Long,
    )

    /** 주어진 키에 해당하는 없음 표시를 모두 해제한다. */
    fun clearAll(
        pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
        pokedexEntryKeys: Set<UUID>,
        pokedexVersionId: Long,
    )
}
