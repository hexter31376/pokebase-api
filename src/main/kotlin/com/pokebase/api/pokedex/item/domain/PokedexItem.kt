package com.pokebase.api.pokedex.item.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.DescribedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import com.pokebase.api.pokedex.item.domain.values.PokedexItemCategory
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.CascadeType
import jakarta.persistence.OneToMany
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import jakarta.persistence.Transient
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "item",
    uniqueConstraints = [UniqueConstraint(columnNames = ["item_key", "version_id"])],
)
class PokedexItem(
    itemKey: UUID,
    versionId: UUID,
    category: PokedexItemCategory,
    translations: List<PokedexItemTranslation>,
    id: UUID = UUID.randomUUID(),
) : BaseEntity(), TranslatedPokedexEntry<PokedexItemTranslation>, DescribedPokedexEntry<PokedexItemTranslation> {

    // 버전이 달라도 동일한 아이템을 연결하는 내부 식별자
    @field:Column(name = "item_key", nullable = false, updatable = false)
    var itemKey: UUID = itemKey
        protected set

    // 이 항목을 직접 정의한 버전. 다른 버전은 부모 연결을 통해 상속한다.
    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: UUID = versionId
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false)
    var category: PokedexItemCategory = category
        protected set

    init {
        PokedexTranslationRules.validateTranslations(translations)
    }

    // 이름과 효과 설명은 해당 버전에 귀속된다.
    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "item_id", nullable = false)
    private var translationEntries: MutableList<PokedexItemTranslation> = translations.mapTo(mutableListOf()) { it.copyFor(id) }

    // 같은 트랜잭션에서 다시 추가하면 기존 행을 갱신하도록 삭제한 번역을 보관한다. 조회된 엔티티에서는 null이다.
    @field:Transient
    private var removedTranslations: List<PokedexItemTranslation>? = null

    override val translations: List<PokedexItemTranslation> get() = translationEntries.toList()

    override fun addTranslation(translation: PokedexItemTranslation) =
        PokedexTranslationRules.add(id, translationEntries, removedTranslations.orEmpty(), translation)

    override fun removeTranslation(locale: String) {
        removedTranslations = removedTranslations.orEmpty() + PokedexTranslationRules.remove(translationEntries, locale)
    }

    // 아이템의 특정 버전을 구분하는 행 식별자
    @field:Id
    var id: UUID = id
        protected set
}
