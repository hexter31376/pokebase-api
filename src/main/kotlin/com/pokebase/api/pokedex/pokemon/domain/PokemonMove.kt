package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.common.domain.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "pokemon_move")
class PokemonMove(
    pokemonId: UUID,
    moveKey: UUID,
    method: Method,
    level: Int? = null,
    condition: String? = null,
    id: UUID = UUID.randomUUID(),
) : BaseEntity(), PokemonRelation {
    // 습득 정보가 속한 버전별 포켓몬 레코드
    @field:Column(name = "pokemon_id", nullable = false, updatable = false)
    override var pokemonId: UUID = pokemonId
        protected set

    // 기술의 버전별 레코드가 아닌, 동일 기술을 가리키는 내부 식별자
    @field:Column(name = "move_key", nullable = false, updatable = false)
    var moveKey: UUID = moveKey
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false)
    var method: Method = method
        protected set

    var level: Int? = level
        protected set

    // 이벤트 배포 등 습득에 필요한 추가 조건
    @field:Column(name = "learn_condition", columnDefinition = "text")
    var condition: String? = condition
        protected set

    @field:Id
    var id: UUID = id
        protected set

    @field:ManyToOne(fetch = FetchType.LAZY)
    @field:JoinColumn(name = "pokemon_id", insertable = false, updatable = false)
    lateinit var pokemon: Pokemon
        protected set

    init {
        if (method == Method.LEVEL_UP) {
            require(level != null && level in 1..100) { "레벨업 습득에는 1~100 레벨이 필요합니다." }
        } else {
            require(level == null) { "레벨업 외의 습득 방식에는 레벨을 지정할 수 없습니다." }
        }
        if (method == Method.EVENT || method == Method.OTHER) {
            require(!condition.isNullOrBlank()) { "이벤트·기타 습득에는 조건 설명이 필요합니다." }
        }
    }

    override fun attachTo(pokemon: Pokemon) {
        require(pokemon.id == pokemonId) { "다른 포켓몬의 관계는 연결할 수 없습니다." }
        this.pokemon = pokemon
    }

    fun hasSameContentAs(other: PokemonMove): Boolean =
        pokemonId == other.pokemonId &&
            moveKey == other.moveKey &&
            method == other.method &&
            level == other.level &&
            condition == other.condition

    enum class Method {
        LEVEL_UP, MACHINE, BREEDING, TUTOR, EVENT, EVOLUTION, OTHER,
    }
}
