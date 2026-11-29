package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TeacherProfileEntity::class,
        SchoolEntity::class,
        SchoolPeriodEntity::class,
        ClassroomEntity::class,
        StudentEntity::class,
        ClassroomPeriodMetaEntity::class,
        LessonDayEntity::class,
        AttendanceEntity::class,
        EvaluationEntity::class,
        StudentScoreEntity::class,
        StudentPeriodSummaryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun teacherDao(): TeacherDao
    abstract fun schoolDao(): SchoolDao
    abstract fun classroomDao(): ClassroomDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "diario_classe_db",
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
