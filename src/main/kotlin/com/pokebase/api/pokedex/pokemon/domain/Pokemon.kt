package com.pokebase.api.pokedex.pokemon.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonBaseStats
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonFormCategory
import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import com.pokebase.api.pokedex.pokemon.domain.values.NationalDexNumber
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonColor
import com.pokebase.api.pokedex.pokemon.domain.values.PokemonDimensions
import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.CascadeType
import jakarta.persistence.OneToMany
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.CheckConstraint
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import jakarta.persistence.Transient
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "pokemon",
    uniqueConstraints = [UniqueConstraint(columnNames = ["pokemon_key", "version_id"])],
    check = [CheckConstraint(
        name = "ck_pokemon_forme_category",
        constraint = "forme_category in ('BASE', 'REGIONAL', 'MEGA', 'GIGANTAMAX', 'TOTEM', 'BATTLE', 'OTHER')",
    )],
)
class Pokemon(
    pokemonKey: UUID,
    versionId: UUID,
    nationalDexNumber: NationalDexNumber,
    baseStats: PokemonBaseStats,
    translations: List<PokemonTranslation>,
    basePokemonKey: UUID? = null,
    formeCategory: PokemonFormCategory,
    dimensions: PokemonDimensions = PokemonDimensions(),
    color: PokemonColor? = null,
    cosmeticForme: Boolean = false,
    id: UUID = UUID.randomUUID(),
) : BaseEntity(), TranslatedPokedexEntry<PokemonTranslation> {
    // 버전이 달라도 같은 포켓몬·폼에 부여하는 내부 식별자. 폼이 다르면 별도 값이다.
    @field:Column(name = "pokemon_key", nullable = false, updatable = false)
    var pokemonKey: UUID = pokemonKey
        protected set

    // 이 항목을 직접 정의한 버전. 다른 버전은 부모 연결을 통해 상속한다.
    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: UUID = versionId
        protected set

    // 포켓몬 도감 번호
    @field:Embedded
    var nationalDexNumber: NationalDexNumber = nationalDexNumber
        protected set

    // 포켓몬 종족값
    @field:Embedded
    var baseStats: PokemonBaseStats = baseStats
        protected set

    // 파생 폼의 기본 포켓몬 식별자. 기본 폼 자체는 null이다.
    @field:Column(name = "base_pokemon_key")
    var basePokemonKey: UUID? = basePokemonKey
        protected set

    // 폼의 용도와 규칙을 검색하기 위한 제한된 분류
    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "forme_category", nullable = false)
    var formeCategory: PokemonFormCategory = formeCategory
        protected set

    // 포켓몬의 키와 몸무게
    val dimensions: PokemonDimensions get() = storedDimensions ?: PokemonDimensions()

    // 키와 몸무게가 모두 없으면 JPA는 값 객체 자체를 null로 복원한다.
    @field:Embedded
    private var storedDimensions: PokemonDimensions? = dimensions

    // 포켓몬 도감에서 사용하는 색상 분류
    @field:Enumerated(EnumType.STRING)
    var color: PokemonColor? = color
        protected set

    // 전투가 아닌 외형만을 위한 코스메틱 폼인지 여부
    @field:Column(nullable = false)
    var cosmeticForme: Boolean = cosmeticForme
        protected set

    // 애플리케이션 내부에서 사용하는 포켓몬 레코드 식별자
    @field:Id
    var id: UUID = id
        protected set

    init {
        PokedexTranslationRules.validateTranslations(translations)
    }

    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "pokemon_id", nullable = false)
    private var translationEntries: MutableList<PokemonTranslation> = translations.mapTo(mutableListOf()) { it.copyFor(id) }

    // 같은 트랜잭션에서 다시 추가하면 기존 행을 갱신하도록 삭제한 번역을 보관한다. 조회된 엔티티에서는 null이다.
    @field:Transient
    private var removedTranslations: List<PokemonTranslation>? = null

    override val translations: List<PokemonTranslation> get() = translationEntries.toList()

    override fun addTranslation(translation: PokemonTranslation) =
        PokedexTranslationRules.add(id, translationEntries, removedTranslations.orEmpty(), translation)

    override fun removeTranslation(locale: String) {
        removedTranslations = removedTranslations.orEmpty() + PokedexTranslationRules.remove(translationEntries, locale)
    }
}
