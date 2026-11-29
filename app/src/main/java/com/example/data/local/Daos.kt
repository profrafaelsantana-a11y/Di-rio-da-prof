package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TeacherDao {
    @Query("SELECT * FROM teacher_profile WHERE id = 1")
    fun observeProfile(): Flow<TeacherProfileEntity?>

    @Query("SELECT * FROM teacher_profile WHERE id = 1")
    suspend fun getProfile(): TeacherProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: TeacherProfileEntity)
}

@Dao
interface SchoolDao {
    @Query("SELECT * FROM schools ORDER BY id ASC")
    fun observeAllSchools(): Flow<List<SchoolEntity>>

    @Query("SELECT * FROM schools ORDER BY id ASC")
    suspend fun getAllSchools(): List<SchoolEntity>

    @Query("SELECT * FROM schools WHERE id = :schoolId")
    fun observeSchool(schoolId: Long): Flow<SchoolEntity?>

    @Query("SELECT * FROM schools WHERE id = :schoolId")
    suspend fun getSchool(schoolId: Long): SchoolEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchool(school: SchoolEntity): Long

    @Update
    suspend fun updateSchool(school: SchoolEntity)

    @Query("DELETE FROM schools WHERE id = :schoolId")
    suspend fun deleteSchool(schoolId: Long)

    @Query("SELECT * FROM school_periods WHERE schoolId = :schoolId ORDER BY periodIndex ASC")
    fun observePeriodsForSchool(schoolId: Long): Flow<List<SchoolPeriodEntity>>

    @Query("SELECT * FROM school_periods WHERE schoolId = :schoolId ORDER BY periodIndex ASC")
    suspend fun getPeriodsForSchool(schoolId: Long): List<SchoolPeriodEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeriods(periods: List<SchoolPeriodEntity>): List<Long>

    @Update
    suspend fun updatePeriod(period: SchoolPeriodEntity)

    @Query("DELETE FROM school_periods WHERE id IN (:ids)")
    suspend fun deletePeriodsByIds(ids: List<Long>)
}

@Dao
interface ClassroomDao {
    @Query("SELECT * FROM classrooms WHERE schoolId = :schoolId ORDER BY id ASC")
    fun observeClassroomsForSchool(schoolId: Long): Flow<List<ClassroomEntity>>

    @Query("SELECT * FROM classrooms WHERE schoolId = :schoolId ORDER BY id ASC")
    suspend fun getClassroomsForSchool(schoolId: Long): List<ClassroomEntity>

    @Query("SELECT * FROM classrooms WHERE id = :classroomId")
    fun observeClassroom(classroomId: Long): Flow<ClassroomEntity?>

    @Query("SELECT * FROM classrooms WHERE id = :classroomId")
    suspend fun getClassroom(classroomId: Long): ClassroomEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClassroom(classroom: ClassroomEntity): Long

    @Update
    suspend fun updateClassroom(classroom: ClassroomEntity)

    @Query("DELETE FROM classrooms WHERE id = :classroomId")
    suspend fun deleteClassroom(classroomId: Long)

    @Query("SELECT * FROM students WHERE classroomId = :classroomId ORDER BY orderIndex ASC, id ASC")
    fun observeStudents(classroomId: Long): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE classroomId = :classroomId ORDER BY orderIndex ASC, id ASC")
    suspend fun getStudents(classroomId: Long): List<StudentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(students: List<StudentEntity>): List<Long>

    @Update
    suspend fun updateStudent(student: StudentEntity)

    @Query("SELECT * FROM classroom_period_meta WHERE classroomId = :classroomId")
    fun observePeriodMetas(classroomId: Long): Flow<List<ClassroomPeriodMetaEntity>>

    @Query("SELECT * FROM classroom_period_meta WHERE classroomId = :classroomId")
    suspend fun getPeriodMetas(classroomId: Long): List<ClassroomPeriodMetaEntity>

    @Query("SELECT * FROM classroom_period_meta WHERE classroomId = :classroomId AND schoolPeriodId = :periodId")
    suspend fun getPeriodMeta(classroomId: Long, periodId: Long): ClassroomPeriodMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriodMeta(meta: ClassroomPeriodMetaEntity): Long

    @Query("SELECT * FROM lesson_days WHERE classroomId = :classroomId ORDER BY dateIso ASC")
    fun observeLessonDays(classroomId: Long): Flow<List<LessonDayEntity>>

    @Query("SELECT * FROM lesson_days WHERE classroomId = :classroomId ORDER BY dateIso ASC")
    suspend fun getAllLessonDaysForClassroom(classroomId: Long): List<LessonDayEntity>

    @Query("SELECT * FROM lesson_days WHERE classroomId = :classroomId AND schoolPeriodId = :periodId ORDER BY dateIso ASC")
    suspend fun getLessonDaysForPeriod(classroomId: Long, periodId: Long): List<LessonDayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessonDays(days: List<LessonDayEntity>): List<Long>

    @Update
    suspend fun updateLessonDay(day: LessonDayEntity)

    @Query("DELETE FROM lesson_days WHERE id IN (:ids)")
    suspend fun deleteLessonDaysByIds(ids: List<Long>)

    @Query(
        """
        SELECT a.* FROM attendance a
        INNER JOIN lesson_days l ON a.lessonDayId = l.id
        WHERE l.classroomId = :classroomId
        """
    )
    fun observeAttendanceForClassroom(classroomId: Long): Flow<List<AttendanceEntity>>

    @Query(
        """
        SELECT a.* FROM attendance a
        INNER JOIN lesson_days l ON a.lessonDayId = l.id
        WHERE l.classroomId = :classroomId
        """
    )
    suspend fun getAttendanceForClassroom(classroomId: Long): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE lessonDayId = :lessonDayId AND studentId = :studentId")
    suspend fun getAttendance(lessonDayId: Long, studentId: Long): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(attendance: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendances(attendances: List<AttendanceEntity>)

    @Query("SELECT * FROM evaluations WHERE classroomId = :classroomId ORDER BY createdOrder ASC, id ASC")
    fun observeEvaluations(classroomId: Long): Flow<List<EvaluationEntity>>

    @Query("SELECT * FROM evaluations WHERE classroomId = :classroomId ORDER BY createdOrder ASC, id ASC")
    suspend fun getEvaluations(classroomId: Long): List<EvaluationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvaluation(evaluation: EvaluationEntity): Long

    @Query("DELETE FROM evaluations WHERE id = :evaluationId")
    suspend fun deleteEvaluation(evaluationId: Long)

    @Query(
        """
        SELECT s.* FROM student_scores s
        INNER JOIN evaluations e ON s.evaluationId = e.id
        WHERE e.classroomId = :classroomId
        """
    )
    fun observeScoresForClassroom(classroomId: Long): Flow<List<StudentScoreEntity>>

    @Query(
        """
        SELECT s.* FROM student_scores s
        INNER JOIN evaluations e ON s.evaluationId = e.id
        WHERE e.classroomId = :classroomId
        """
    )
    suspend fun getScoresForClassroom(classroomId: Long): List<StudentScoreEntity>

    @Query("SELECT * FROM student_scores WHERE evaluationId = :evaluationId AND studentId = :studentId")
    suspend fun getStudentScore(evaluationId: Long, studentId: Long): StudentScoreEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScore(score: StudentScoreEntity)

    @Query("SELECT * FROM student_period_summary WHERE classroomId = :classroomId")
    fun observePeriodSummaries(classroomId: Long): Flow<List<StudentPeriodSummaryEntity>>

    @Query("SELECT * FROM student_period_summary WHERE classroomId = :classroomId")
    suspend fun getPeriodSummaries(classroomId: Long): List<StudentPeriodSummaryEntity>

    @Query("SELECT * FROM student_period_summary WHERE classroomId = :classroomId AND schoolPeriodId = :periodId AND studentId = :studentId")
    suspend fun getPeriodSummary(classroomId: Long, periodId: Long, studentId: Long): StudentPeriodSummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriodSummary(summary: StudentPeriodSummaryEntity)
}
