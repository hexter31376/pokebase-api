package com.pokebase.api.pokedex.reference.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.CascadeType
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.OneToMany
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.MapKeyColumn
import jakarta.persistence.Table
import jakarta.persistence.Transient
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "type",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["type_key", "version_id"]),
        UniqueConstraint(columnNames = ["type_code", "version_id"]),
    ],
)
class PokedexType(
    typeKey: UUID,
    versionId: Long,
    typeCode: String,
    translations: List<PokedexTypeTranslation>,
    damageTakenEffectiveness: Map<String, PokedexTypeEffectiveness> = emptyMap(),
    pokedexTypeId: Long? = null,
) : BaseEntity(), TranslatedPokedexEntry<PokedexTypeTranslation> {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = pokedexTypeId
        protected set

    // 버전 간 동일한 타입을 연결하는 내부 식별자
    @field:Column(name = "type_key", nullable = false, updatable = false)
    var typeKey: UUID = typeKey
        protected set

    // 이 항목을 직접 정의한 버전. 다른 버전은 부모 연결을 통해 상속한다.
    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: Long = versionId
        protected set

    // 상성 배율에서 타입을 가리키는 코드. Pokémon Showdown의 타입 ID(`fire` 등)와 같다.
    @field:Column(name = "type_code", nullable = false, updatable = false, length = 20)
    var typeCode: String = typeCode
        protected set

    init {
        requireTypeCode(typeCode)
        damageTakenEffectiveness.keys.forEach(::requireTypeCode)
        PokedexTranslationRules.validateTranslations(translations)
    }

    // 이 타입이 방어할 때 공격 타입 코드별로 받는 배율. 1배는 저장하지 않는다.
    @field:ElementCollection(fetch = FetchType.EAGER)
    @field:CollectionTable(name = "type_damage_taken", joinColumns = [JoinColumn(name = "type_id")])
    @field:MapKeyColumn(name = "attacking_type_code", length = 20)
    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "effectiveness", nullable = false, length = 20)
    private var damageTakenEntries: MutableMap<String, PokedexTypeEffectiveness> =
        damageTakenEffectiveness.filterTo(mutableMapOf()) { it.value != PokedexTypeEffectiveness.NEUTRAL }

    // 타입의 한국어·영어·일본어 이름
    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "type_id", nullable = false)
    private var translationEntries: MutableList<PokedexTypeTranslation> = translations.mapTo(mutableListOf()) { it.copyAsNewTranslation() }

    // 같은 트랜잭션에서 다시 추가하면 기존 행을 갱신하도록 삭제한 번역을 보관한다. 조회된 엔티티에서는 null이다.
    @field:Transient
    private var removedTranslations: List<PokedexTypeTranslation>? = null

    val damageTakenEffectiveness: Map<String, PokedexTypeEffectiveness> get() = damageTakenEntries.toMap()

    override val translations: List<PokedexTypeTranslation> get() = translationEntries.toList()

    /** 공격 타입 코드의 기술을 받을 때의 배율. 저장되지 않은 조합은 1배다. */
    fun damageTakenFrom(attackingTypeCode: String): PokedexTypeEffectiveness =
        damageTakenEntries[attackingTypeCode] ?: PokedexTypeEffectiveness.NEUTRAL

    /** 공격 타입 코드에 대해 받는 배율을 바꾼다. 1배로 바꾸면 저장된 배율을 지운다. */
    fun changeDamageTaken(attackingTypeCode: String, effectiveness: PokedexTypeEffectiveness) {
        requireTypeCode(attackingTypeCode)
        if (effectiveness == PokedexTypeEffectiveness.NEUTRAL) {
            damageTakenEntries.remove(attackingTypeCode)
        } else {
            damageTakenEntries[attackingTypeCode] = effectiveness
        }
    }

    override fun addTranslation(translation: PokedexTypeTranslation) =
        PokedexTranslationRules.addTranslation(translationEntries, removedTranslations.orEmpty(), translation)

    override fun removeTranslation(localeCode: String) {
        removedTranslations = removedTranslations.orEmpty() + PokedexTranslationRules.removeTranslation(translationEntries, localeCode)
    }

    private fun requireTypeCode(typeCode: String) =
        require(TYPE_CODE_PATTERN.matches(typeCode)) { "타입 코드는 영문 소문자로 20자 이내여야 합니다: $typeCode" }

    private companion object {
        val TYPE_CODE_PATTERN = Regex("[a-z]{1,20}")
    }
}
