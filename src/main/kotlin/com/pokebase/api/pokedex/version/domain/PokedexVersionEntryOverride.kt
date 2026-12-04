package com.pokebase.api.pokedex.version.domain

import com.pokebase.api.common.domain.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

// 부모 정의와 다른 필드만 저장한다. JSON의 null은 해당 필드를 명시적으로 비운 값이다.
@Entity
@Table(
    name = "pokedex_version_entry_override",
    uniqueConstraints = [UniqueConstraint(
        name = "uk_pokedex_version_entry_override_entry_version",
        columnNames = ["pokedex_entry_kind", "pokedex_entry_key", "pokedex_version_id"],
    )],
)
class PokedexVersionEntryOverride(
    pokedexEntryKind: PokedexVersionEntryAbsence.PokedexEntryKind,
    pokedexEntryKey: UUID,
    pokedexVersionId: Long,
    fieldOverridesJson: String,
) : BaseEntity() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    @field:Column(name = "pokedex_version_entry_override_id")
    var id: Long? = null
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "pokedex_entry_kind", nullable = false, updatable = false)
    var pokedexEntryKind = pokedexEntryKind
        protected set

    @field:Column(name = "pokedex_entry_key", nullable = false, updatable = false)
    var pokedexEntryKey = pokedexEntryKey
        protected set

    @field:Column(name = "pokedex_version_id", nullable = false, updatable = false)
    var pokedexVersionId = pokedexVersionId
        protected set

    @field:Column(name = "field_overrides_json", nullable = false, columnDefinition = "text")
    var fieldOverridesJson = fieldOverridesJson
        protected set

    fun replaceFieldOverrides(fieldOverridesJson: String) {
        this.fieldOverridesJson = fieldOverridesJson
    }
}
