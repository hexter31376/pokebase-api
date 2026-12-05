package com.pokebase.api.pokedex.ability.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.DescribedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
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
    name = "ability",
    uniqueConstraints = [UniqueConstraint(columnNames = ["ability_key", "version_id"])],
)
class PokedexAbility(
    abilityKey: UUID,
    versionId: Long,
    translations: List<PokedexAbilityTranslation>,
    pokedexAbilityId: Long? = null,
) : BaseEntity(), TranslatedPokedexEntry<PokedexAbilityTranslation>, DescribedPokedexEntry<PokedexAbilityTranslation> {
    // 버전 간 동일한 특성을 연결하는 내부 식별자
    @field:Column(name = "ability_key", nullable = false, updatable = false)
    var abilityKey: UUID = abilityKey
        protected set

    // 이 항목을 직접 정의한 버전. 다른 버전은 부모 연결을 통해 상속한다.
    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: Long = versionId
        protected set

    init {
        PokedexTranslationRules.validateTranslations(translations)
    }

    // 이름과 효과 설명은 해당 버전에 귀속된다.
    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "ability_id", nullable = false)
    private var translationEntries: MutableList<PokedexAbilityTranslation> = translations.mapTo(mutableListOf()) { it.copyAsNewTranslation() }

    // 같은 트랜잭션에서 다시 추가하면 기존 행을 갱신하도록 삭제한 번역을 보관한다. 조회된 엔티티에서는 null이다.
    @field:Transient
    private var removedTranslations: List<PokedexAbilityTranslation>? = null

    override val translations: List<PokedexAbilityTranslation> get() = translationEntries.toList()

    override fun addTranslation(translation: PokedexAbilityTranslation) =
        PokedexTranslationRules.addTranslation(translationEntries, removedTranslations.orEmpty(), translation)

    override fun removeTranslation(localeCode: String) {
        removedTranslations = removedTranslations.orEmpty() + PokedexTranslationRules.removeTranslation(translationEntries, localeCode)
    }

    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = pokedexAbilityId
        protected set
}
