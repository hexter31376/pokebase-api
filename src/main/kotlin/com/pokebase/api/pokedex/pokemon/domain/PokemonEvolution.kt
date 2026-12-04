package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.SlugFormat
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "evolution")
class PokemonEvolution(
    fromPokemonKey: UUID,
    toPokemonKey: UUID,
    versionId: UUID,
    method: Method,
    level: Int? = null,
    itemKey: UUID? = null,
    moveKey: UUID? = null,
    condition: String? = null,
    region: String? = null,
    id: UUID = UUID.randomUUID(),
) : BaseEntity() {
    // 버전별 레코드가 아닌, 동일 포켓몬을 가리키는 내부 식별자
    @field:Column(name = "from_pokemon_key", nullable = false, updatable = false)
    var fromPokemonKey: UUID = fromPokemonKey
        protected set

    @field:Column(name = "to_pokemon_key", nullable = false, updatable = false)
    var toPokemonKey: UUID = toPokemonKey
        protected set

    // 이 진화를 직접 정의한 버전. 다른 버전은 부모 연결을 통해 상속한다.
    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: UUID = versionId
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false)
    var method: Method = method
        protected set

    var level: Int? = level
        protected set

    // 요청 버전의 아이템 정보를 조회할 수 있도록 고정 식별자를 참조한다.
    @field:Column(name = "item_key")
    var itemKey: UUID? = itemKey
        protected set

    var moveKey: UUID? = moveKey
        protected set

    @field:Column(name = "evolution_condition", columnDefinition = "text")
    var condition: String? = condition
        protected set

    // 진화가 일어나는 지역. 예: alola, galar
    @field:Column(length = SlugFormat.MAX_LENGTH)
    var region: String? = region
        protected set

    @field:Id
    var id: UUID = id
        protected set

    init {
        require(fromPokemonKey != toPokemonKey) { "자기 자신으로 진화할 수 없습니다." }
        require(level == null || level in 1..100) { "진화 레벨은 1~100이어야 합니다." }
        require(region == null || SlugFormat.matches(region)) {
            "지역은 소문자와 숫자를 하이픈으로 이은 형식이어야 합니다: $region"
        }
        when (method) {
            Method.LEVEL -> require(level != null) { "레벨 진화에는 레벨이 필요합니다." }
            Method.USE_ITEM, Method.LEVEL_HOLD -> require(itemKey != null) {
                "도구를 사용하는 진화에는 도구 ID가 필요합니다."
            }
            Method.LEVEL_MOVE -> require(moveKey != null) { "기술 진화에는 기술 ID가 필요합니다." }
            Method.OTHER, Method.LEVEL_EXTRA -> require(!condition.isNullOrBlank()) {
                "상세 조건이 필요한 진화 방식에는 조건 설명이 필요합니다."
            }
            else -> Unit
        }
    }

    // 같은 대상으로 진화하는 조건은 여럿일 수 있으므로, 조건까지 모두 같을 때만 중복이다.
    fun hasSameContentAs(other: PokemonEvolution): Boolean =
        fromPokemonKey == other.fromPokemonKey &&
            toPokemonKey == other.toPokemonKey &&
            versionId == other.versionId &&
            method == other.method &&
            level == other.level &&
            itemKey == other.itemKey &&
            moveKey == other.moveKey &&
            condition == other.condition &&
            region == other.region

    enum class Method {
        LEVEL, TRADE, USE_ITEM, LEVEL_MOVE, LEVEL_EXTRA, LEVEL_FRIENDSHIP, LEVEL_HOLD, OTHER,
    }
}
