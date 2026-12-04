package com.pokebase.api.pokedex.reference.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.Translated
import com.pokebase.api.pokedex.domain.translation.TranslationRules
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.CascadeType
import jakarta.persistence.OneToMany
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
class Type(
    typeKey: UUID,
    versionId: UUID,
    translations: List<TypeTranslation>,
    id: UUID = UUID.randomUUID(),
) : BaseEntity(), Translated<TypeTranslation> {
    @field:Id
    var id: UUID = id
        protected set

    // 버전 간 동일한 타입을 연결하는 내부 식별자
    @field:Column(name = "type_key", nullable = false, updatable = false)
    var typeKey: UUID = typeKey
        protected set

    // 이 항목을 직접 정의한 버전. 다른 버전은 부모 연결을 통해 상속한다.
    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: UUID = versionId
        protected set

    init {
        TranslationRules.validateTranslations(translations)
    }

    // 타입의 한국어·영어·일본어 이름
    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "type_id", nullable = false)
    private var entries: MutableList<TypeTranslation> = translations.mapTo(mutableListOf()) { it.copyFor(id) }

    // 같은 트랜잭션에서 다시 추가하면 기존 행을 갱신하도록 삭제한 번역을 보관한다. 조회된 엔티티에서는 null이다.
    @field:Transient
    private var removedEntries: List<TypeTranslation>? = null

    override val translations: List<TypeTranslation> get() = entries.toList()

    override fun addTranslation(translation: TypeTranslation) =
        TranslationRules.add(id, entries, removedEntries.orEmpty(), translation)

    override fun removeTranslation(locale: String) {
        removedEntries = removedEntries.orEmpty() + TranslationRules.remove(entries, locale)
    }
}
