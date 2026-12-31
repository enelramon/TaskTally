package com.sagrd.tasktally.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.sagrd.tasktally.data.local.DAOs.RecompensaGemaDao
import com.sagrd.tasktally.data.local.DAOs.TransaccionDao
import com.sagrd.tasktally.data.local.TaskTallyDatabase
import com.sagrd.tasktally.data.local.DAOs.ZonaDao
import com.sagrd.tasktally.data.local.DAOs.gema.GemaDao
import com.sagrd.tasktally.data.local.DAOs.mentor.MentorDao
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
object DatabaseModule {
    @Provides
    @Singleton
    fun provideTaskTallyDatabase(@ApplicationContext context: Context): TaskTallyDatabase {
        return Room.databaseBuilder(
            context,
            TaskTallyDatabase::class.java,
            "TaskTally.db"
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    @Provides
    fun provideGemaDao(db: TaskTallyDatabase): GemaDao =
        db.gemaDao()

    @Provides
    fun provideMentorDao(db: TaskTallyDatabase): MentorDao =
        db.mentorDao()
    @Provides
    fun provideRecompensaGemaDao(db: TaskTallyDatabase): RecompensaGemaDao =
        db.recompensaGemaDao()
    @Provides
    fun provideTransaccionDao(db: TaskTallyDatabase): TransaccionDao =
        db.transaccionDao()
    @Provides
    fun provideZonaDao(db: TaskTallyDatabase): ZonaDao =
        db.zonaDao()
    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager {
        return WorkManager.getInstance(context)
    }
}
