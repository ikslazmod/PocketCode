package com.pocketagent.di

import android.content.Context
import androidx.room.Room
import com.pocketagent.data.local.PocketAgentDatabase
import com.pocketagent.data.local.dao.MemoryDao
import com.pocketagent.data.local.dao.MessageDao
import com.pocketagent.data.local.dao.ProjectDao
import com.pocketagent.data.local.dao.SessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PocketAgentDatabase =
        Room.databaseBuilder(
            context,
            PocketAgentDatabase::class.java,
            "pocketagent.db"
        ).build()

    @Provides fun provideProjectDao(db: PocketAgentDatabase): ProjectDao = db.projectDao()
    @Provides fun provideSessionDao(db: PocketAgentDatabase): SessionDao = db.sessionDao()
    @Provides fun provideMessageDao(db: PocketAgentDatabase): MessageDao = db.messageDao()
    @Provides fun provideMemoryDao(db: PocketAgentDatabase): MemoryDao = db.memoryDao()
}
