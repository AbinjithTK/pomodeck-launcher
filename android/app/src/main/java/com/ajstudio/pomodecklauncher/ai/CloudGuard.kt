package com.ajstudio.pomodecklauncher.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Runs one cloud call with a time limit. A timeout, an attestation error or any other failure gives [fail]
 * (the warm line), so a stalled request never leaves "Sending" on screen. A cancel from the caller still passes through.
 */
object CloudGuard {
    suspend fun <T> run(ms: Long, fail: () -> T, block: suspend () -> T): T = try {
        withTimeout(ms) { block() }
    } catch (e: TimeoutCancellationException) {
        fail()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        fail()
    }
}
