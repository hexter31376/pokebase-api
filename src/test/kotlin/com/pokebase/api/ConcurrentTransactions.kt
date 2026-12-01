package com.pokebase.api

import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.TimeoutException

// 첫 번째 쓰기를 커밋하기 전에 다른 트랜잭션에서 두 번째 쓰기를 실행한다.
class ConcurrentTransactions(transactionManager: PlatformTransactionManager) {
    private val transactions = TransactionTemplate(transactionManager)

    fun run(first: () -> Unit, second: () -> Unit): Outcome {
        val firstWritten = CountDownLatch(1)
        val commitFirst = CountDownLatch(1)
        val firstResult = CompletableFuture.runAsync {
            transactions.executeWithoutResult {
                first()
                firstWritten.countDown()
                check(commitFirst.await(WAIT_SECONDS, SECONDS)) { "첫 번째 트랜잭션을 커밋하지 못했습니다." }
            }
        }
        try {
            check(firstWritten.await(WAIT_SECONDS, SECONDS)) { "첫 번째 쓰기가 끝나지 않았습니다." }
            val secondResult = CompletableFuture.supplyAsync {
                runCatching { transactions.executeWithoutResult { second() } }.exceptionOrNull()
            }
            val waited = isStillRunning(secondResult)
            commitFirst.countDown()
            firstResult.get(WAIT_SECONDS, SECONDS)
            return Outcome(waited, secondResult.get(WAIT_SECONDS, SECONDS))
        } finally {
            commitFirst.countDown()
        }
    }

    private fun isStillRunning(result: CompletableFuture<*>): Boolean =
        try {
            result.get(BLOCKED_MILLIS, MILLISECONDS)
            false
        } catch (_: TimeoutException) {
            true
        }

    class Outcome(val secondWaited: Boolean, val secondFailure: Throwable?)

    private companion object {
        const val WAIT_SECONDS = 10L
        const val BLOCKED_MILLIS = 500L
    }
}
