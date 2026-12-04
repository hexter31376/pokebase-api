package com.pokebase.api.pokedex.reference.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.CascadeType
import jakarta.persistence.OneToMany
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import jakarta.persistence.Transient
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "type",
    uniqueConstraints = [UniqueConstraint(columnNames = ["type_key", "version_id"])],
)
class PokedexType(
    typeKey: UUID,
    versionId: Long,
    translations: List<PokedexTypeTranslation>,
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

    init {
        PokedexTranslationRules.validateTranslations(translations)
    }

    // 타입의 한국어·영어·일본어 이름
    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "type_id", nullable = false)
    private var translationEntries: MutableList<PokedexTypeTranslation> = translations.mapTo(mutableListOf()) { it.copyAsNewTranslation() }

    // 같은 트랜잭션에서 다시 추가하면 기존 행을 갱신하도록 삭제한 번역을 보관한다. 조회된 엔티티에서는 null이다.
    @field:Transient
    private var removedTranslations: List<PokedexTypeTranslation>? = null

    override val translations: List<PokedexTypeTranslation> get() = translationEntries.toList()

    override fun addTranslation(translation: PokedexTypeTranslation) =
        PokedexTranslationRules.addTranslation(translationEntries, removedTranslations.orEmpty(), translation)

    override fun removeTranslation(localeCode: String) {
        removedTranslations = removedTranslations.orEmpty() + PokedexTranslationRules.removeTranslation(translationEntries, localeCode)
    }
}
