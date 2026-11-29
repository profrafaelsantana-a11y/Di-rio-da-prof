package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "teacher_profile")
data class TeacherProfileEntity(
    @PrimaryKey val id: Int = 1,
    val teacherName: String = "",
    val activeSchoolId: Long = 0L,
)

@Entity(tableName = "schools")
data class SchoolEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val subjectsSerialized: String = "",
    val periodType: String = "TRIMESTRE",
    val passingGrade: Double = 6.0,
    val gradeCalcMethod: String = "AVERAGE",
)

@Entity(
    tableName = "school_periods",
    foreignKeys = [
        ForeignKey(
            entity = SchoolEntity::class,
            parentColumns = ["id"],
            childColumns = ["schoolId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("schoolId")],
)
data class SchoolPeriodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val schoolId: Long,
    val periodIndex: Int,
    val name: String,
    val startDate: String,
    val endDate: String,
)

@Entity(
    tableName = "classrooms",
    foreignKeys = [
        ForeignKey(
            entity = SchoolEntity::class,
            parentColumns = ["id"],
            childColumns = ["schoolId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("schoolId")],
)
data class ClassroomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val schoolId: Long,
    val name: String,
    val subject: String,
    val weekdaysSerialized: String,
    val classNotes: String = "",
)

@Entity(
    tableName = "students",
    foreignKeys = [
        ForeignKey(
            entity = ClassroomEntity::class,
            parentColumns = ["id"],
            childColumns = ["classroomId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("classroomId")],
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val classroomId: Long,
    val name: String,
    val isStruckThrough: Boolean = false,
    val orderIndex: Int = 0,
)

@Entity(
    tableName = "classroom_period_meta",
    foreignKeys = [
        ForeignKey(
            entity = ClassroomEntity::class,
            parentColumns = ["id"],
            childColumns = ["classroomId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SchoolPeriodEntity::class,
            parentColumns = ["id"],
            childColumns = ["schoolPeriodId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["classroomId", "schoolPeriodId"], unique = true),
        Index("schoolPeriodId"),
    ],
)
data class ClassroomPeriodMetaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val classroomId: Long,
    val schoolPeriodId: Long,
    val plannedClasses: Int = 0,
    val givenClasses: Int = 0,
)

@Entity(
    tableName = "lesson_days",
    foreignKeys = [
        ForeignKey(
            entity = ClassroomEntity::class,
            parentColumns = ["id"],
            childColumns = ["classroomId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SchoolPeriodEntity::class,
            parentColumns = ["id"],
            childColumns = ["schoolPeriodId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["classroomId", "schoolPeriodId", "dateIso"], unique = true),
        Index("schoolPeriodId"),
    ],
)
data class LessonDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val classroomId: Long,
    val schoolPeriodId: Long,
    val dateIso: String,
    val isNoClass: Boolean = false,
    val content: String = "",
)

@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = LessonDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["lessonDayId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["lessonDayId", "studentId"], unique = true),
        Index("studentId"),
    ],
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val lessonDayId: Long,
    val studentId: Long,
    val status: String = "P",
)

@Entity(
    tableName = "evaluations",
    foreignKeys = [
        ForeignKey(
            entity = ClassroomEntity::class,
            parentColumns = ["id"],
            childColumns = ["classroomId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SchoolPeriodEntity::class,
            parentColumns = ["id"],
            childColumns = ["schoolPeriodId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("classroomId"),
        Index("schoolPeriodId"),
    ],
)
data class EvaluationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val classroomId: Long,
    val schoolPeriodId: Long,
    val name: String,
    val maxValue: Double,
    val createdOrder: Int,
)

@Entity(
    tableName = "student_scores",
    foreignKeys = [
        ForeignKey(
            entity = EvaluationEntity::class,
            parentColumns = ["id"],
            childColumns = ["evaluationId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["evaluationId", "studentId"], unique = true),
        Index("studentId"),
    ],
)
data class StudentScoreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val evaluationId: Long,
    val studentId: Long,
    val score: Double = 0.0,
)

@Entity(
    tableName = "student_period_summary",
    foreignKeys = [
        ForeignKey(
            entity = ClassroomEntity::class,
            parentColumns = ["id"],
            childColumns = ["classroomId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SchoolPeriodEntity::class,
            parentColumns = ["id"],
            childColumns = ["schoolPeriodId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["classroomId", "schoolPeriodId", "studentId"], unique = true),
        Index("schoolPeriodId"),
        Index("studentId"),
    ],
)
data class StudentPeriodSummaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val classroomId: Long,
    val schoolPeriodId: Long,
    val studentId: Long,
    val recoveryScore: Double? = null,
    val manualFinalScore: Double? = null,
)
