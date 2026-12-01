package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.pokedex.version.domain.PokedexVersion
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(readOnly = true)
class JpaPokedexVersionRepository(private val entityManager: EntityManager) : PokedexVersionRepository {
    @Transactional
    override fun save(version: PokedexVersion): PokedexVersion {
        // 부모는 먼저 저장하며, 저장된 부모 연결은 변경하지 않는다.
        version.parentId?.let { requireNotNull(findById(it)) { "존재하지 않는 부모 버전입니다: $it" } }
        val existing = findById(version.id)
        require(existing == null || existing.parentId == version.parentId) { "저장된 버전의 부모는 변경할 수 없습니다." }
        require(existing == null || existing.code == version.code) { "저장된 버전의 코드는 변경할 수 없습니다." }
        val sameCode = findByCode(version.code)
        require(sameCode == null || sameCode.id == version.id) { "이미 사용 중인 버전 코드입니다: ${version.code}" }
        // 새로 만든 객체를 병합하면 비어 있는 생성 시각까지 덮어쓰므로, 조회한 버전의 이름만 바꾼다.
        return existing?.apply { rename(version.name) } ?: entityManager.merge(version)
    }

    override fun findById(id: UUID): PokedexVersion? = entityManager.find(PokedexVersion::class.java, id)

    override fun findByCode(code: String): PokedexVersion? =
        entityManager.createQuery("select v from PokedexVersion v where v.code = :code", PokedexVersion::class.java)
            .setParameter("code", code)
            .resultList
            .firstOrNull()

    // 별도의 트랜잭션을 시작하면 반환하자마자 잠금이 풀리므로, 진행 중인 트랜잭션이 있어야 한다.
    @Transactional(propagation = Propagation.MANDATORY)
    override fun lock(id: UUID): PokedexVersion? =
        entityManager.createQuery("select v from PokedexVersion v where v.id = :id", PokedexVersion::class.java)
            .setParameter("id", id)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .resultList
            .firstOrNull()
}
