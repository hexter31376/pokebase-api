package com.pokebase.api.common.domain

import jakarta.persistence.Column
import jakarta.persistence.EntityListeners
import jakarta.persistence.MappedSuperclass
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant

@MappedSuperclass
@EntityListeners(AuditingEntityListener::class)
abstract class BaseEntity : Audited {
    // 영속화 전에는 null이며, 저장할 때 UTC 시각이 기록된다.
    @field:CreatedDate
    @field:Column(name = "created_at", nullable = false, updatable = false)
    override var createdAt: Instant? = null
        protected set

    @field:LastModifiedDate
    @field:Column(name = "updated_at", nullable = false)
    var updatedAt: Instant? = null
        protected set

    override fun keepCreationTimeOf(stored: Audited) {
        createdAt = stored.createdAt
    }
}
