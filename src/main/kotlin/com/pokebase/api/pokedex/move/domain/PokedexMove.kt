package com.pokebase.api.pokedex.move.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.DescribedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.TranslatedPokedexEntry
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import jakarta.persistence.JoinColumn
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.CascadeType
import jakarta.persistence.OneToMany
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "move",
    uniqueConstraints = [UniqueConstraint(columnNames = ["move_key", "version_id"])],
)
class PokedexMove(
    moveKey: UUID,
    versionId: UUID,
    translations: List<PokedexMoveTranslation>,
    typeKey: UUID,
    category: Category,
    power: Int? = null,
    accuracy: Int? = null,
    pp: Int? = null,
    priority: Int = 0,
    id: UUID = UUID.randomUUID(),
) : BaseEntity(), TranslatedPokedexEntry<PokedexMoveTranslation>, DescribedPokedexEntry<PokedexMoveTranslation> {
    // 버전 간 동일한 기술을 연결하는 내부 식별자
    @field:Column(name = "move_key", nullable = false, updatable = false)
    var moveKey: UUID = moveKey
        protected set

    // 이 항목을 직접 정의한 버전. 다른 버전은 부모 연결을 통해 상속한다.
    @field:Column(name = "version_id", nullable = false, updatable = false)
    var versionId: UUID = versionId
        protected set

    init {
        PokedexTranslationRules.validateTranslations(translations)
    }

    // 이름과 설명은 기술의 버전별 정보에 속한다.
    @field:OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
    @field:JoinColumn(name = "move_id", nullable = false)
    private var translationEntries: MutableList<PokedexMoveTranslation> = translations.mapTo(mutableListOf()) { it.copyFor(id) }

    // 같은 트랜잭션에서 다시 추가하면 기존 행을 갱신하도록 삭제한 번역을 보관한다. 조회된 엔티티에서는 null이다.
    @field:Transient
    private var removedTranslations: List<PokedexMoveTranslation>? = null

    override val translations: List<PokedexMoveTranslation> get() = translationEntries.toList()

    override fun addTranslation(translation: PokedexMoveTranslation) =
        PokedexTranslationRules.add(id, translationEntries, removedTranslations.orEmpty(), translation)

    override fun removeTranslation(locale: String) {
        removedTranslations = removedTranslations.orEmpty() + PokedexTranslationRules.remove(translationEntries, locale)
    }

    // 타입의 버전별 레코드가 아닌, 동일 타입을 가리키는 내부 식별자
    @field:Column(name = "type_key", nullable = false)
    var typeKey: UUID = typeKey
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false)
    var category: Category = category
        protected set

    var power: Int? = power
        protected set

    var accuracy: Int? = accuracy
        protected set

    var pp: Int? = pp
        protected set

    @field:Column(nullable = false)
    var priority: Int = priority
        protected set

    @field:Id
    var id: UUID = id
        protected set

    init {
        require(power == null || power > 0) { "기술 위력은 양수여야 합니다." }
        require(accuracy == null || accuracy in 0..100) { "기술 명중률은 0~100이어야 합니다." }
        require(pp == null || pp > 0) { "기술 PP는 양수여야 합니다." }
        require(priority in -7..7) { "기술 우선도는 -7~7이어야 합니다." }
    }

    enum class Category {
        PHYSICAL, SPECIAL, STATUS,
    }
}
