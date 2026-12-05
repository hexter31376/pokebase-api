package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonAbilitySlotKind
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.FetchType
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "pokemon_ability_slot",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["pokemon_id", "ability_slot_kind"]),
    ],
)
class PokemonAbilitySlot(
    pokemonId: UUID,
    abilityKey: UUID,
    slotKind: PokemonAbilitySlotKind,
    id: UUID = UUID.randomUUID(),
) : BaseEntity(), PokemonRelation {
    @field:Column(name = "pokemon_id", nullable = false, updatable = false)
    override var pokemonId: UUID = pokemonId
        protected set

    // 특성의 버전별 레코드가 아닌, 동일 특성을 가리키는 내부 식별자
    @field:Column(name = "ability_key", nullable = false, updatable = false)
    var abilityKey: UUID = abilityKey
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "ability_slot_kind", nullable = false)
    var slotKind: PokemonAbilitySlotKind = slotKind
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

    fun hasSameContentAs(other: PokemonAbilitySlot): Boolean =
        pokemonId == other.pokemonId && abilityKey == other.abilityKey && slotKind == other.slotKind
}
