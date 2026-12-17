package id.binlocator.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import id.binlocator.data.repository.AuthRepositoryImpl
import id.binlocator.data.repository.ItemRepositoryImpl
import id.binlocator.data.repository.MapRepositoryImpl
import id.binlocator.data.repository.RackRepositoryImpl
import id.binlocator.data.repository.SessionRepositoryImpl
import id.binlocator.data.repository.UserRepositoryImpl
import id.binlocator.data.repository.ZoneRepositoryImpl
import id.binlocator.domain.repository.AuthRepository
import id.binlocator.domain.repository.ItemRepository
import id.binlocator.domain.repository.MapRepository
import id.binlocator.domain.repository.RackRepository
import id.binlocator.domain.repository.SessionRepository
import id.binlocator.domain.repository.UserRepository
import id.binlocator.domain.repository.ZoneRepository
import javax.inject.Singleton

/** @Binds *RepositoryImpl (:data) → interface (:domain). */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository
    @Binds @Singleton abstract fun bindSessionRepository(impl: SessionRepositoryImpl): SessionRepository
    @Binds @Singleton abstract fun bindItemRepository(impl: ItemRepositoryImpl): ItemRepository
    @Binds @Singleton abstract fun bindMapRepository(impl: MapRepositoryImpl): MapRepository
    @Binds @Singleton abstract fun bindZoneRepository(impl: ZoneRepositoryImpl): ZoneRepository
    @Binds @Singleton abstract fun bindRackRepository(impl: RackRepositoryImpl): RackRepository
    @Binds @Singleton abstract fun bindUserRepository(impl: UserRepositoryImpl): UserRepository
}
