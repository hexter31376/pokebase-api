package com.pokebase.api.pokedex.version.domain

import com.pokebase.api.common.domain.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

// 해당 버전에 항목이 존재하지 않음을 나타내며, 부모 버전의 정보를 상속하지 않게 한다.
@Entity
@Table(
    name = "version_absence",
    uniqueConstraints = [UniqueConstraint(columnNames = ["kind", "entry_key", "version_id"])],
)
class VersionAbsence(
    kind: Kind,
    entryKey: UUID,
    versionId: UUID,
    id: UUID = UUID.randomUUID(),
) : BaseEntity() {
    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, updatable = false)
    var kind: Kind = kind
        protected set

    // 버전이 달라도 동일한 항목을 연결하는 내부 식별자
    @field:Column(name = "entry_key", nullable = false, updatable = false)
    var entryKey: UUID = entryKey
        protected set

    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: UUID = versionId
        protected set

    @field:Id
    var id: UUID = id
        protected set

    enum class Kind(val label: String) {
        POKEMON("포켓몬"),
        MOVE("기술"),
        ITEM("아이템"),
        ABILITY("특성"),
        TYPE("타입"),
    }
}
