package com.pokebase.api.pokedex.ability.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.PokedexEntryCodeRules
import com.pokebase.api.pokedex.domain.translation.DescribedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.EffectExplainedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import jakarta.persistence.CascadeType
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import jakarta.persistence.Transient
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "pokemon_ability",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["ability_key", "version_id"]),
        UniqueConstraint(columnNames = ["ability_code", "version_id"]),
    ],
)
class PokemonAbility(
    abilityKey: UUID,
    versionId: Long,
    abilityCode: String,
    translations: List<PokemonAbilityTranslation>,
    abilityTags: Set<PokemonAbilityTag> = emptySet(),
    pokemonAbilityId: Long? = null,
) : BaseEntity(),
    TranslatedPokedexEntry<PokemonAbilityTranslation>,
    DescribedPokedexEntry<PokemonAbilityTranslation>,
    EffectExplainedPokedexEntry<PokemonAbilityTranslation> {
    // 버전 간 동일한 특성을 연결하는 내부 식별자
    @field:Column(name = "ability_key", nullable = false, updatable = false)
    var abilityKey: UUID = abilityKey
        protected set

    // 이 항목을 직접 정의한 버전. 다른 버전은 부모 연결을 통해 상속한다.
    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: Long = versionId
        protected set

    // 외부 데이터와 맞추는 특성 코드. 영문 소문자와 숫자로 적는다 (예: `levitate`).
    @field:Column(
        name = "ability_code",
        nullable = false,
        updatable = false,
        length = PokedexEntryCodeRules.MAX_POKEDEX_ENTRY_CODE_LENGTH,
    )
    var abilityCode: String = abilityCode
        protected set

    init {
        PokedexEntryCodeRules.requireLowercaseAlphanumericPokedexEntryCode(abilityCode, "특성")
        PokedexTranslationRules.validateTranslations(translations)
    }

    // 이름, 소개 설명, 효과 문장, 특이사항은 언어별·버전별 번역에 속한다.
    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "ability_id", nullable = false)
    private var translationEntries: MutableList<PokemonAbilityTranslation> = translations.mapTo(mutableListOf()) { it.copyAsNewTranslation() }

    // 같은 트랜잭션에서 다시 추가하면 기존 행을 갱신하도록 삭제한 번역을 보관한다. 조회된 엔티티에서는 null이다.
    @field:Transient
    private var removedTranslations: List<PokemonAbilityTranslation>? = null

    // 구분·판정 태그. 언어와 무관하며 버전마다 다를 수 있다.
    @field:ElementCollection(fetch = FetchType.EAGER)
    @field:CollectionTable(name = "pokemon_ability_tag", joinColumns = [JoinColumn(name = "ability_id")])
    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "ability_tag", nullable = false, length = 60)
    private var abilityTagEntries: MutableSet<PokemonAbilityTag> = abilityTags.toMutableSet()

    override val translations: List<PokemonAbilityTranslation> get() = translationEntries.toList()

    val abilityTags: Set<PokemonAbilityTag> get() = abilityTagEntries.toSet()

    override fun addTranslation(translation: PokemonAbilityTranslation) =
        PokedexTranslationRules.addTranslation(translationEntries, removedTranslations.orEmpty(), translation)

    override fun removeTranslation(localeCode: String) {
        removedTranslations = removedTranslations.orEmpty() + PokedexTranslationRules.removeTranslation(translationEntries, localeCode)
    }

    fun hasAbilityTag(abilityTag: PokemonAbilityTag): Boolean = abilityTag in abilityTagEntries

    fun addAbilityTag(abilityTag: PokemonAbilityTag) {
        abilityTagEntries.add(abilityTag)
    }

    fun removeAbilityTag(abilityTag: PokemonAbilityTag) {
        abilityTagEntries.remove(abilityTag)
    }

    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = pokemonAbilityId
        protected set
}
