package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.common.domain.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.FetchType
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "pokemon_type",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["pokemon_id", "type_slot"]),
        UniqueConstraint(columnNames = ["pokemon_id", "type_key"]),
    ],
)
class PokemonType(
    pokemonId: UUID,
    typeKey: UUID,
    slot: Int,
    id: UUID = UUID.randomUUID(),
) : BaseEntity(), PokemonRelation {
    @field:Column(name = "pokemon_id", nullable = false, updatable = false)
    override var pokemonId: UUID = pokemonId
        protected set

    // 타입의 버전별 레코드가 아닌, 동일 타입을 가리키는 내부 식별자
    @field:Column(name = "type_key", nullable = false, updatable = false)
    var typeKey: UUID = typeKey
        protected set

    @field:Column(name = "type_slot", nullable = false)
    var slot: Int = slot
        protected set

    @field:Id
    var id: UUID = id
        protected set

    @field:ManyToOne(fetch = FetchType.LAZY)
    @field:JoinColumn(name = "pokemon_id", insertable = false, updatable = false)
    lateinit var pokemon: Pokemon
        protected set

    override fun attachTo(pokemon: Pokemon) {
        require(pokemon.id == pokemonId) { "다른 포켓몬의 관계는 연결할 수 없습니다." }
        this.pokemon = pokemon
    }

    fun hasSameContentAs(other: PokemonType): Boolean =
        pokemonId == other.pokemonId && typeKey == other.typeKey && slot == other.slot

    init { require(slot in 1..2) { "타입 슬롯은 1 또는 2여야 합니다." } }
}
