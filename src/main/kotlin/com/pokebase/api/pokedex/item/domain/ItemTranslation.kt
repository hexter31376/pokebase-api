package com.pokebase.api.pokedex.item.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.Describable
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
    name = "item_translation",
    uniqueConstraints = [UniqueConstraint(columnNames = ["item_id", "locale"])],
)
class ItemTranslation(
    locale: String,
    name: String,
    description: String = "",
) : BaseEntity(), Translation<ItemTranslation>, Describable {
    @field:Id
    var id: UUID = UUID.randomUUID()
        protected set

    @field:Column(nullable = false, length = 2, updatable = false)
    override var locale: String = locale
        protected set

    @field:Column(nullable = false)
    override var name: String = name
        protected set

    @field:Column(nullable = false, columnDefinition = "text")
    override var description: String = description
        protected set

    init {
        TranslationRules.validateLocale(locale)
        TranslationRules.validateName(name)
        TranslationRules.validateDescription(description)
    }

    override fun copyFor(ownerId: UUID): ItemTranslation =
        ItemTranslation(locale, name, description).also { it.id = TranslationRules.idOf(ownerId, locale) }

    override fun rename(name: String) {
        TranslationRules.validateName(name)
        this.name = name
    }

    override fun changeDescription(description: String) {
        TranslationRules.validateDescription(description)
        this.description = description
    }
}
