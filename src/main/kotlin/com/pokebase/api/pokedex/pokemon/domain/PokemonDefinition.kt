package com.pokebase.api.pokedex.pokemon.domain

// 한 버전에서 포켓몬을 완전하게 정의한다. 관계를 빠뜨리지 않도록 기본값을 두지 않는다.
class PokemonDefinition(
    val pokemon: Pokemon,
    types: List<PokemonType>,
    abilitySlots: List<PokemonAbilitySlot>,
    moves: List<PokemonMove>,
) {
    val types: List<PokemonType> = types.toList()

    // 특성이 도입되기 전 버전에서는 비어 있을 수 있다.
    val abilitySlots: List<PokemonAbilitySlot> = abilitySlots.toList()

    val moves: List<PokemonMove> = moves.toList()

    init {
        val ownerIds = types.map { it.pokemonId } + abilitySlots.map { it.pokemonId } + moves.map { it.pokemonId }
        require(ownerIds.all { it == pokemon.id }) { "다른 포켓몬의 관계를 함께 저장할 수 없습니다." }
        for (ids in listOf(types.map { it.id }, abilitySlots.map { it.id }, moves.map { it.id })) {
            require(ids.distinct().size == ids.size) { "서로 다른 관계가 같은 식별자를 사용할 수 없습니다." }
        }
        require(types.any { it.slot == 1 }) { "첫 번째 타입은 필수입니다." }
        require(types.distinctBy { it.slot }.size == types.size) { "같은 슬롯의 타입은 중복될 수 없습니다." }
        require(types.distinctBy { it.typeKey }.size == types.size) { "같은 타입은 중복될 수 없습니다." }
        require(abilitySlots.distinctBy { it.slotKind }.size == abilitySlots.size) { "같은 슬롯의 특성은 중복될 수 없습니다." }
        require(moves.indices.none { i -> moves.drop(i + 1).any(moves[i]::hasSameContentAs) }) {
            "같은 습득 정보는 중복될 수 없습니다."
        }
    }
}
