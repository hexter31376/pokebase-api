package com.pokebase.api.pokedex.version.infrastructure

import com.pokebase.api.pokedex.version.domain.PokedexVersion
import com.pokebase.api.pokedex.version.domain.PokedexVersionRepository
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/** EntityManager로 도감 버전을 조회·저장하고, 변경 시 데이터베이스 행 잠금을 적용한다. */
@Repository
@Transactional(readOnly = true)
class JpaPokedexVersionRepository(private val entityManager: EntityManager) : PokedexVersionRepository {
    /**
     * 새 버전은 영속화하고 기존 버전은 표시 이름만 갱신한다.
     * 부모 버전은 미리 저장되어야 하며, 코드 중복·기존 코드 변경·부모 변경은 거부한다.
     */
    @Transactional
    override fun save(pokedexVersion: PokedexVersion): PokedexVersion {
        // 부모 버전은 미리 저장되어 있어야 하며, 저장된 부모 연결은 변경하지 않는다.
        pokedexVersion.parentPokedexVersionId?.let { parentPokedexVersionId ->
            requireNotNull(findByPokedexVersionId(parentPokedexVersionId)) {
                "존재하지 않는 부모 도감 버전입니다: $parentPokedexVersionId"
            }
        }
        val existingPokedexVersion = pokedexVersion.id?.let { pokedexVersionId ->
            requireNotNull(findByPokedexVersionId(pokedexVersionId)) {
                "존재하지 않는 도감 버전입니다: $pokedexVersionId"
            }
        }
        require(
            existingPokedexVersion == null ||
                existingPokedexVersion.parentPokedexVersionId == pokedexVersion.parentPokedexVersionId,
        ) {
            "저장된 도감 버전의 부모는 변경할 수 없습니다."
        }
        require(
            existingPokedexVersion == null ||
                existingPokedexVersion.pokedexVersionCode == pokedexVersion.pokedexVersionCode,
        ) {
            "저장된 도감 버전 코드는 변경할 수 없습니다."
        }
        val versionWithSamePokedexVersionCode = findByPokedexVersionCode(pokedexVersion.pokedexVersionCode)
        require(versionWithSamePokedexVersionCode == null || versionWithSamePokedexVersionCode.id == pokedexVersion.id) {
            "이미 사용 중인 도감 버전 코드입니다: ${pokedexVersion.pokedexVersionCode}"
        }
        // 새로 만든 객체를 병합하면 비어 있는 생성 시각까지 덮어쓰므로, 조회한 버전의 이름만 바꾼다.
        return existingPokedexVersion?.apply {
            renameDisplayName(pokedexVersion.pokedexVersionDisplayName)
        } ?: pokedexVersion.also(entityManager::persist)
    }

    /** EntityManager의 1차 키 조회로 버전을 찾는다. */
    override fun findByPokedexVersionId(pokedexVersionId: Long): PokedexVersion? =
        entityManager.find(PokedexVersion::class.java, pokedexVersionId)

    /** JPQL로 고유 버전 코드를 조회한다. */
    override fun findByPokedexVersionCode(pokedexVersionCode: String): PokedexVersion? =
        entityManager.createQuery(
            "select pokedexVersion from PokedexVersion pokedexVersion " +
                "where pokedexVersion.pokedexVersionCode = :pokedexVersionCode",
            PokedexVersion::class.java,
        )
            .setParameter("pokedexVersionCode", pokedexVersionCode)
            .resultList
            .firstOrNull()

    /** 기존 트랜잭션 안에서 JPQL 비관적 쓰기 잠금을 획득한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    override fun lock(pokedexVersionId: Long): PokedexVersion? =
        entityManager.createQuery(
            "select pokedexVersion from PokedexVersion pokedexVersion " +
                "where pokedexVersion.id = :pokedexVersionId",
            PokedexVersion::class.java,
        )
            .setParameter("pokedexVersionId", pokedexVersionId)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .resultList
            .firstOrNull()
}
