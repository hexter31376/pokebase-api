package com.pokebase.api.common.domain

import java.time.Instant

// 생성 시각을 기록하는 대상
interface Audited {
    val createdAt: Instant?

    // 다시 만든 객체를 병합해도 처음 저장한 시각이 지워지지 않게 한다.
    fun keepCreationTimeOf(stored: Audited)
}
