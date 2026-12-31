package com.sagrd.tasktally.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.sagrd.tasktally.data.firebase.CredentialStateClearer
import com.sagrd.tasktally.data.firebase.GoogleCredentialStateClearer
import com.sagrd.tasktally.data.remote.sync.WorkManagerSyncScheduler
import com.sagrd.tasktally.data.repositories.AuthRepositoryImpl
import com.sagrd.tasktally.data.repositories.GemaRepositoryImpl
import com.sagrd.tasktally.data.repositories.MentorRepositoryImpl
import com.sagrd.tasktally.data.repositories.ZonaRepositoryImpl
import com.sagrd.tasktally.domain.repository.AuthRepository
import com.sagrd.tasktally.domain.repository.GemaRepository
import com.sagrd.tasktally.domain.repository.MentorRepository
import com.sagrd.tasktally.domain.repository.ZonaRepository
import com.sagrd.tasktally.domain.sync.SyncScheduler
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

    @Binds
    @Singleton
    abstract fun bindCredentialStateClearer(
        impl: GoogleCredentialStateClearer
    ): CredentialStateClearer
}
