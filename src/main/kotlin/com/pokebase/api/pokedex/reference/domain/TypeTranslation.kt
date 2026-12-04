package com.pokebase.api.pokedex.reference.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.Translation
import com.pokebase.api.pokedex.domain.translation.TranslationRules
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
class TypeTranslation(
    locale: String,
    name: String,
) : BaseEntity(), Translation<TypeTranslation> {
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
        TranslationRules.validateLocale(locale)
        TranslationRules.validateName(name)
    }

    override fun copyFor(ownerId: UUID): TypeTranslation =
        TypeTranslation(locale, name).also { it.id = TranslationRules.idOf(ownerId, locale) }

    override fun rename(name: String) {
        TranslationRules.validateName(name)
        this.name = name
    }
}
