package com.pocketagent.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.pocketagent.data.local.dao.MessageDao
import com.pocketagent.data.local.dao.ProjectDao
import com.pocketagent.data.local.dao.SessionDao
import com.pocketagent.data.local.entity.MessageEntity
import com.pocketagent.data.local.entity.ProjectEntity
import com.pocketagent.data.local.entity.SessionEntity

@Database(
    entities = [ProjectEntity::class, SessionEntity::class, MessageEntity::class],
    version = 2,
    exportSchema = true
)
abstract class PocketAgentDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun sessionDao(): SessionDao
    abstract fun messageDao(): MessageDao
}
