package id.binlocator.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import id.binlocator.BuildConfig
import id.binlocator.data.remote.ApiFactory
import id.binlocator.data.remote.AuthInterceptor
import id.binlocator.data.remote.BinLocatorApi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import id.binlocator.data.BuildConfig as DataBuildConfig

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(authInterceptor)
        .apply {
            if (BuildConfig.DEBUG) {
                // Hanya baris request/respons; header (token) dan body (password) tidak ditulis ke log.
                addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
            }
        }
        .build()

    @Provides
    @Singleton
    fun provideApi(client: OkHttpClient): BinLocatorApi = ApiFactory.create(DataBuildConfig.API_BASE_URL, client)
}
