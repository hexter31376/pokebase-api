package com.pokebase.api.pokedex.version.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.SlugFormat
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "pokedex_version",
    uniqueConstraints = [UniqueConstraint(name = "uk_pokedex_version_code", columnNames = ["pokedex_version_code"])],
)
class PokedexVersion(
    pokedexVersionCode: String,
    pokedexVersionDisplayName: String,
    parentPokedexVersionId: Long? = null,
    pokedexVersionId: Long? = null,
) : BaseEntity() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    @field:Column(name = "pokedex_version_id")
    var id: Long? = pokedexVersionId
        protected set

    // 변경할 수 없는 버전 식별자이며 표시 이름과 별개다. 예: 4, champions
    @field:Column(name = "pokedex_version_code", nullable = false, updatable = false, length = SlugFormat.MAX_LENGTH)
    var pokedexVersionCode: String = pokedexVersionCode
        protected set

    // 관리용 버전 이름. 예: 최신 기준, 4세대, 챔피언스 업데이트 2
    @field:Column(name = "pokedex_version_display_name", nullable = false)
    var pokedexVersionDisplayName: String = pokedexVersionDisplayName
        protected set

    // 조회할 때 상속할 부모 버전. 부모가 없는 최상위 버전은 null이다.
    @field:Column(name = "parent_pokedex_version_id", updatable = false)
    var parentPokedexVersionId: Long? = parentPokedexVersionId
        protected set

    init {
        require(SlugFormat.matches(pokedexVersionCode)) {
            "도감 버전 코드는 소문자와 숫자를 하이픈으로 이은 형식이어야 합니다: $pokedexVersionCode 대신 champions-1 과 같은 형식으로 저장해주세요."
        }
        require(!pokedexVersionCode.startsWith("0") || pokedexVersionCode.any { !it.isDigit() }) {
            "세대 번호는 0으로 시작할 수 없습니다: $pokedexVersionCode"
        }
        requireValidDisplayName(pokedexVersionDisplayName)
        require(parentPokedexVersionId == null || parentPokedexVersionId != pokedexVersionId) { "자기 자신을 부모 버전으로 지정할 수 없습니다." }
    }

    fun renameDisplayName(pokedexVersionDisplayName: String) {
        requireValidDisplayName(pokedexVersionDisplayName)
        this.pokedexVersionDisplayName = pokedexVersionDisplayName
    }

    private fun requireValidDisplayName(pokedexVersionDisplayName: String) {
        require(pokedexVersionDisplayName.isNotBlank()) { "도감 버전 이름은 비어 있을 수 없습니다." }
    }
}
