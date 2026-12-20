package com.fieldlog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [VisitEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(VisitTypeConverters::class)
abstract class FieldLogDatabase : RoomDatabase() {
    abstract fun visitDao(): VisitDao

    companion object {
        private const val DATABASE_NAME = "fieldlog.db"

        fun create(context: Context): FieldLogDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                FieldLogDatabase::class.java,
                DATABASE_NAME,
            ).build()
        }
    }
}
