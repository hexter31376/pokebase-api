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

// 해당 버전에 항목이 존재하지 않음을 나타내며, 부모 버전의 정보를 상속하지 않게 한다.
@Entity
@Table(
    name = "pokedex_version_entry_absence",
    uniqueConstraints = [UniqueConstraint(
        name = "uk_pokedex_version_entry_absence_entry_version",
        columnNames = ["pokedex_entry_kind", "pokedex_entry_key", "pokedex_version_id"],
    )],
)
class PokedexVersionEntryAbsence(
    pokedexEntryKind: PokedexEntryKind,
    pokedexEntryKey: UUID,
    pokedexVersionId: Long,
    pokedexVersionEntryAbsenceId: Long? = null,
) : BaseEntity() {
    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "pokedex_entry_kind", nullable = false, updatable = false)
    var pokedexEntryKind: PokedexEntryKind = pokedexEntryKind
        protected set

    // 버전이 달라도 동일한 항목을 연결하는 내부 식별자
    @field:Column(name = "pokedex_entry_key", nullable = false, updatable = false)
    var pokedexEntryKey: UUID = pokedexEntryKey
        protected set

    @field:Column(name = "pokedex_version_id", nullable = false, updatable = false)
    var pokedexVersionId: Long = pokedexVersionId
        protected set

    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    @field:Column(name = "pokedex_version_entry_absence_id")
    var id: Long? = pokedexVersionEntryAbsenceId
        protected set

    // DB에는 enum 상수명이 저장되고, 한국어 이름은 오류 메시지에만 사용한다.
    enum class PokedexEntryKind(val displayLabel: String) {
        POKEMON("포켓몬"),
        MOVE("기술"),
        ITEM("아이템"),
        ABILITY("특성"),
        TYPE("타입"),
    }
}
