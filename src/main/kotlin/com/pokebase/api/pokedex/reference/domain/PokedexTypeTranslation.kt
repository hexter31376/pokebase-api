package com.pokebase.api.pokedex.reference.domain

import com.pokebase.api.common.domain.BaseEntity
import com.pokebase.api.pokedex.domain.translation.PokedexTranslation
import com.pokebase.api.pokedex.domain.translation.PokedexTranslationRules
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "type_translation",
    uniqueConstraints = [UniqueConstraint(columnNames = ["type_id", "locale"])],
)
class PokedexTypeTranslation(
    localeCode: String,
    translatedName: String,
) : BaseEntity(), PokedexTranslation<PokedexTypeTranslation> {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @field:Column(name = "locale", nullable = false, length = 2, updatable = false)
    override var localeCode: String = localeCode
        protected set

    @field:Column(name = "name", nullable = false)
    override var translatedName: String = translatedName
        protected set

    override fun copyAsNewTranslation(): PokedexTypeTranslation = PokedexTypeTranslation(localeCode, translatedName)

    override fun renameTranslation(translatedName: String) {
        PokedexTranslationRules.validateTranslatedName(translatedName)
        this.translatedName = translatedName
    }
}
