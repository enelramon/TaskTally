package edu.ucne.tasktally.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import edu.ucne.tasktally.data.remote.sync.WorkManagerSyncScheduler
import edu.ucne.tasktally.data.repositories.AuthRepositoryImpl
import edu.ucne.tasktally.data.repositories.GemaRepositoryImpl
import edu.ucne.tasktally.data.repositories.MentorRepositoryImpl
import edu.ucne.tasktally.data.repositories.ZonaRepositoryImpl
import edu.ucne.tasktally.domain.repository.AuthRepository
import edu.ucne.tasktally.domain.repository.GemaRepository
import edu.ucne.tasktally.domain.repository.MentorRepository
import edu.ucne.tasktally.domain.repository.ZonaRepository
import edu.ucne.tasktally.domain.sync.SyncScheduler
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindGemaRepository(
        impl: GemaRepositoryImpl
    ): GemaRepository

    @Binds
    @Singleton
    abstract fun bindMentorRepository(
        impl: MentorRepositoryImpl
    ): MentorRepository

    @Binds
    @Singleton
    abstract fun bindZonaRepository(
        impl: ZonaRepositoryImpl
    ): ZonaRepository

    @Binds
    @Singleton
    abstract fun bindSyncScheduler(
        impl: WorkManagerSyncScheduler
    ): SyncScheduler
}
