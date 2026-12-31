package com.sagrd.tasktally.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.sagrd.tasktally.data.local.DAOs.RecompensaGemaDao
import com.sagrd.tasktally.data.local.DAOs.TransaccionDao
import com.sagrd.tasktally.data.local.DAOs.ZonaDao
import com.sagrd.tasktally.data.local.DAOs.gema.GemaDao
import com.sagrd.tasktally.data.local.DAOs.mentor.MentorDao
import com.sagrd.tasktally.data.local.entidades.mentor.RecompensaMentorEntity
import com.sagrd.tasktally.data.local.entidades.gemas.RecompensaGemaEntity
import com.sagrd.tasktally.data.local.entidades.mentor.TareaMentorEntity
import com.sagrd.tasktally.data.local.entidades.gemas.TareaGemaEntity
import com.sagrd.tasktally.data.local.entidades.TransaccionEntity
import com.sagrd.tasktally.data.local.entidades.ZonaEntity

@Database(
    entities = [
        ZonaEntity::class,
        TareaMentorEntity::class,
        TareaGemaEntity::class,
        RecompensaMentorEntity::class,
        RecompensaGemaEntity::class,
        TransaccionEntity::class,
    ],
    version = 16,
    exportSchema = false
)
abstract class TaskTallyDatabase : RoomDatabase() {
    abstract fun zonaDao(): ZonaDao
    abstract fun mentorDao(): MentorDao
    abstract fun recompensaGemaDao(): RecompensaGemaDao
    abstract fun transaccionDao(): TransaccionDao
    abstract fun gemaDao(): GemaDao
}
