package id.binlocator.data.remote

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

/** Bungkus respons sukses: {"data": ...} (docs/api-contract.md §2.3). */
@Serializable
data class DataResponse<T>(val data: T)

/** Bungkus respons error: {"error": {...}} (docs/api-contract.md §2.4). */
@Serializable
data class ErrorEnvelopeDto(val error: ErrorDto)

@Serializable
data class ErrorDto(
    val code: String,
    val message: String,
    val fields: Map<String, String> = emptyMap(),
)

internal val errorJson = Json { ignoreUnknownKeys = true }

/**
 * Menjalankan panggilan API dan mengubah semua exception menjadi [DomainError].
 * Setiap method RepositoryImpl WAJIB membungkus panggilannya dengan ini.
 */
suspend fun <T> safeApiCall(block: suspend () -> T): DomainResult<T> =
    try {
        DomainResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        DomainResult.Failure(e.toDomainError())
    } catch (e: IOException) {
        DomainResult.Failure(DomainError.Network)
    } catch (e: SerializationException) {
        DomainResult.Failure(DomainError.Server(null))
    }

internal fun HttpException.toDomainError(): DomainError {
    val body = runCatching { response()?.errorBody()?.string() }.getOrNull()
    val err = body?.let { runCatching { errorJson.decodeFromString<ErrorEnvelopeDto>(it).error }.getOrNull() }
    val message = err?.message.orEmpty()
    val fields = err?.fields.orEmpty()
    return when (code()) {
        401 -> if (err?.code == "INVALID_CREDENTIALS") DomainError.Validation(message) else DomainError.Unauthenticated
        403 -> DomainError.Forbidden(message)
        404 -> DomainError.NotFound(message)
        400 -> DomainError.Validation(message, fields)
        409 -> DomainError.Conflict(err?.code ?: "CONFLICT", message, fields)
        else -> DomainError.Server(err?.message)
    }
}
