package com.pokebase.api.pokedex.reference.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.PokedexTranslation
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "type_translation",
    uniqueConstraints = [UniqueConstraint(columnNames = ["type_id", "locale"])],
)
class PokedexTypeTranslation(
    locale: String,
    name: String,
) : BaseEntity(), PokedexTranslation<PokedexTypeTranslation> {
    @field:Id
    var id: UUID = UUID.randomUUID()
        protected set

    @field:Column(nullable = false, length = 2, updatable = false)
    override var locale: String = locale
        protected set

    @field:Column(nullable = false)
    override var name: String = name
        protected set

    init {
        PokedexTranslationRules.validateLocale(locale)
        PokedexTranslationRules.validateName(name)
    }

    override fun copyFor(ownerId: UUID): PokedexTypeTranslation =
        PokedexTypeTranslation(locale, name).also { it.id = PokedexTranslationRules.idOf(ownerId, locale) }

    override fun rename(name: String) {
        PokedexTranslationRules.validateName(name)
        this.name = name
    }
}
