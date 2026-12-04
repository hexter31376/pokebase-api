package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.common.domain.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

// 해당 버전에서 포켓몬의 진화 전체를 정의했음을 나타내며, 진화가 없어도 부모의 진화를 상속하지 않게 한다.
@Entity
@Table(
    name = "evolution_set",
    uniqueConstraints = [UniqueConstraint(columnNames = ["from_pokemon_key", "version_id"])],
)
class PokemonEvolutionSet(
    fromPokemonKey: UUID,
    versionId: UUID,
    id: UUID = UUID.randomUUID(),
) : BaseEntity() {
    // 버전별 레코드가 아닌, 동일 포켓몬을 가리키는 내부 식별자
    @field:Column(name = "from_pokemon_key", nullable = false, updatable = false)
    var fromPokemonKey: UUID = fromPokemonKey
        protected set

    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: UUID = versionId
        protected set

    @field:Id
    var id: UUID = id
        protected set
}
