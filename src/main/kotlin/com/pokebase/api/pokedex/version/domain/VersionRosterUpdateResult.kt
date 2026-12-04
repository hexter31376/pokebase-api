package com.pokebase.api.pokedex.version.domain

import java.util.UUID

data class VersionRosterUpdateResult(
    // 부모에서 상속되지만 목록에 없어 이번에 없음으로 표시한 항목
    val newlyAbsentEntryKeys: Set<UUID>,
    // 목록에 있어 이번에 없음 표시를 해제한 항목
    val restoredEntryKeys: Set<UUID>,
    // 목록에 있지만 어디에도 정의가 없어 해당 버전에 저장해야 하는 항목
    val entryKeysRequiringDefinition: Set<UUID>,
)
