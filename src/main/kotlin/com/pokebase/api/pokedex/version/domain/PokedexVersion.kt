package com.pokebase.api.pokedex.version.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.SlugFormat
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "pokedex_version",
    uniqueConstraints = [UniqueConstraint(columnNames = ["code"])],
)
class PokedexVersion(
    code: String,
    name: String,
    parentId: UUID? = null,
    id: UUID = UUID.randomUUID(),
) : BaseEntity() {
    @field:Id
    var id: UUID = id
        protected set

    // 버전을 식별하는 고정 코드. 숫자만 있으면 세대 번호이다. 예: 4, champions
    @field:Column(nullable = false, updatable = false, length = SlugFormat.MAX_LENGTH)
    var code: String = code
        protected set

    // 관리용 버전 이름. 예: 최신 기준, 4세대, 챔피언스 업데이트 2
    @field:Column(nullable = false)
    var name: String = name
        protected set

    // 정보가 없을 때 참조할 부모. 최신 기준 버전은 부모가 없다.
    @field:Column(name = "parent_id", updatable = false)
    var parentId: UUID? = parentId
        protected set

    init {
        require(SlugFormat.matches(code)) { "버전 코드는 소문자와 숫자를 하이픈으로 이은 형식이어야 합니다: $code" }
        require(!code.startsWith("0") || code.any { !it.isDigit() }) { "세대 번호는 0으로 시작할 수 없습니다: $code" }
        requireValidName(name)
        require(parentId != id) { "자기 자신을 부모 버전으로 지정할 수 없습니다." }
    }

    fun rename(name: String) {
        requireValidName(name)
        this.name = name
    }

    private fun requireValidName(name: String) {
        require(name.isNotBlank()) { "버전 이름은 비어 있을 수 없습니다." }
    }
}
