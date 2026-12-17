package id.binlocator.data.repository

import id.binlocator.data.mapper.toDomain
import id.binlocator.data.remote.BinLocatorApi
import id.binlocator.data.remote.safeApiCall
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.repository.MapRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Denah disimpan di memori sampai [invalidate] dipanggil (tech.md §4.6). */
@Singleton
class MapRepositoryImpl @Inject constructor(
    private val api: BinLocatorApi,
) : MapRepository {

    private val mutex = Mutex()

    @Volatile
    private var cache: MapLayout? = null

    override suspend fun getMap(): DomainResult<MapLayout> = mutex.withLock {
        cache?.let { return@withLock DomainResult.Success(it) }
        val result = safeApiCall { api.getMap().data.toDomain() }
        if (result is DomainResult.Success) cache = result.value
        result
    }

    override fun invalidate() {
        cache = null
    }
}
