package com.pokebase.api.pokedex.version.domain

import java.util.UUID

interface VersionAbsenceRepository {
    fun exists(kind: VersionAbsence.Kind, entryKey: UUID, versionId: UUID): Boolean

    // 주어진 식별자 중 해당 버전에 없음으로 표시된 것만 반환한다.
    fun findKeys(kind: VersionAbsence.Kind, entryKeys: Set<UUID>, versionId: UUID): Set<UUID>

    fun findAllKeys(kind: VersionAbsence.Kind, versionId: UUID): Set<UUID>

    fun mark(kind: VersionAbsence.Kind, entryKey: UUID, versionId: UUID)

    fun markAll(kind: VersionAbsence.Kind, entryKeys: Set<UUID>, versionId: UUID)

    fun clear(kind: VersionAbsence.Kind, entryKey: UUID, versionId: UUID)

    fun clearAll(kind: VersionAbsence.Kind, entryKeys: Set<UUID>, versionId: UUID)
}
