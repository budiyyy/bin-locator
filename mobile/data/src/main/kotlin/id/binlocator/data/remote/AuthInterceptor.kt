package id.binlocator.data.remote

import id.binlocator.data.local.SessionDataStore
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

/**
 * Menambahkan `Authorization: Bearer <token>` dan menangani 401 secara global (tech.md §4.7):
 * respons 401 dari endpoint selain login menghapus sesi dan menandainya "berakhir".
 */
class AuthInterceptor @Inject constructor(
    private val sessionStore: SessionDataStore,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = runBlocking { sessionStore.currentToken() }
        val request = chain.request().newBuilder().apply {
            if (token != null) header("Authorization", "Bearer $token")
        }.build()

        val response = chain.proceed(request)
        val isLogin = request.url.encodedPath.endsWith("/auth/login")
        if (response.code == 401 && !isLogin && token != null) {
            runBlocking { sessionStore.clear(expired = true) }
        }
        return response
    }
}
