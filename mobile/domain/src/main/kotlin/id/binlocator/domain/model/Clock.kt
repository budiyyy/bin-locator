package id.binlocator.domain.model

import java.time.Instant

/** Sumber waktu; diganti di test. */
fun interface Clock {
    fun now(): Instant
}
