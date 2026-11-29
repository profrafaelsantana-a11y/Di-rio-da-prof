package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.AttendanceEntity
import com.example.data.local.ClassroomEntity
import com.example.data.local.ClassroomPeriodMetaEntity
import com.example.data.local.EvaluationEntity
import com.example.data.local.LessonDayEntity
import com.example.data.local.SchoolEntity
import com.example.data.local.SchoolPeriodEntity
import com.example.data.local.StudentEntity
import com.example.data.local.StudentPeriodSummaryEntity
import com.example.data.local.StudentScoreEntity
import com.example.data.local.TeacherProfileEntity
import com.example.data.model.AttendanceStatus
import com.example.data.model.GradeCalcMethod
import com.example.data.model.PeriodType
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class SchoolWithPeriods(
    val school: SchoolEntity,
    val periods: List<SchoolPeriodEntity>,
) {
    val subjects: List<String>
        get() = school.subjectsSerialized
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val periodTypeEnum: PeriodType
        get() = PeriodType.fromString(school.periodType)

    val gradeCalcEnum: GradeCalcMethod
        get() = GradeCalcMethod.fromString(school.gradeCalcMethod)
}

data class ClassroomDraft(
    val name: String,
    val studentNames: List<String>,
    val subject: String,
    val weekdays: Set<Int>,
)

data class FullClassroomData(
    val teacherName: String,
    val school: SchoolWithPeriods,
    val classroom: ClassroomEntity,
    val students: List<StudentEntity>,
    val periodMetas: List<ClassroomPeriodMetaEntity>,
    val lessonDays: List<LessonDayEntity>,
    val attendances: List<AttendanceEntity>,
    val evaluations: List<EvaluationEntity>,
    val scores: List<StudentScoreEntity>,
    val summaries: List<StudentPeriodSummaryEntity>,
)

class DiarioRepository(private val db: AppDatabase) {
    private val teacherDao = db.teacherDao()
    private val schoolDao = db.schoolDao()
    private val classroomDao = db.classroomDao()

    fun observeTeacherProfile(): Flow<TeacherProfileEntity?> = teacherDao.observeProfile()

    fun observeAllSchools(): Flow<List<SchoolEntity>> = schoolDao.observeAllSchools()

    fun observeSchoolPeriods(schoolId: Long): Flow<List<SchoolPeriodEntity>> =
        schoolDao.observePeriodsForSchool(schoolId)

    fun observeClassroomsForSchool(schoolId: Long): Flow<List<ClassroomEntity>> =
        classroomDao.observeClassroomsForSchool(schoolId)

    fun observeClassroomBundle(classroomId: Long): Flow<FullClassroomData?> {
        val coreFlow = combine(
            teacherDao.observeProfile(),
            classroomDao.observeClassroom(classroomId),
            classroomDao.observeStudents(classroomId),
            classroomDao.observePeriodMetas(classroomId),
            classroomDao.observeLessonDays(classroomId),
        ) { profile, classroom, students, metas, days ->
            Quint(profile, classroom, students, metas, days)
        }

        val gradeFlow = combine(
            classroomDao.observeAttendanceForClassroom(classroomId),
            classroomDao.observeEvaluations(classroomId),
            classroomDao.observeScoresForClassroom(classroomId),
            classroomDao.observePeriodSummaries(classroomId),
            schoolDao.observeAllSchools(),
        ) { attendances, evaluations, scores, summaries, schools ->
            Quint(attendances, evaluations, scores, summaries, schools)
        }

        return combine(coreFlow, gradeFlow) { core, grades ->
            val classroom = core.second ?: return@combine null
            val school = grades.fifth.firstOrNull { it.id == classroom.schoolId } ?: return@combine null
            val periods = schoolDao.getPeriodsForSchool(school.id)
            FullClassroomData(
                teacherName = core.first?.teacherName ?: "",
                school = SchoolWithPeriods(school, periods),
                classroom = classroom,
                students = core.third,
                periodMetas = core.fourth,
                lessonDays = core.fifth,
                attendances = grades.first,
                evaluations = grades.second,
                scores = grades.third,
                summaries = grades.fourth,
            )
        }
    }

    suspend fun getFullClassroomData(classroomId: Long): FullClassroomData? {
        val classroom = classroomDao.getClassroom(classroomId) ?: return null
        val school = schoolDao.getSchool(classroom.schoolId) ?: return null
        val periods = schoolDao.getPeriodsForSchool(school.id)
        val profile = teacherDao.getProfile()
        return FullClassroomData(
            teacherName = profile?.teacherName ?: "",
            school = SchoolWithPeriods(school, periods),
            classroom = classroom,
            students = classroomDao.getStudents(classroomId),
            periodMetas = classroomDao.getPeriodMetas(classroomId),
            lessonDays = classroomDao.getAllLessonDaysForClassroom(classroomId),
            attendances = classroomDao.getAttendanceForClassroom(classroomId),
            evaluations = classroomDao.getEvaluations(classroomId),
            scores = classroomDao.getScoresForClassroom(classroomId),
            summaries = classroomDao.getPeriodSummaries(classroomId),
        )
    }

    suspend fun getPeriodsForSchool(schoolId: Long): List<SchoolPeriodEntity> =
        schoolDao.getPeriodsForSchool(schoolId)

    suspend fun ensureDefaultSchoolExists(): Long {
        val schools = schoolDao.getAllSchools()
        val profile = teacherDao.getProfile()
        if (schools.isNotEmpty()) {
            val activeId = profile?.activeSchoolId ?: 0L
            if (schools.any { it.id == activeId }) return activeId
            val firstId = schools.first().id
            teacherDao.upsertProfile(
                (profile ?: TeacherProfileEntity()).copy(activeSchoolId = firstId)
            )
            return firstId
        }
        val year = DateUtils.currentYear()
        val newSchoolId = schoolDao.insertSchool(
            SchoolEntity(
                name = "Escola Principal",
                subjectsSerialized = "Matemática",
                periodType = PeriodType.TRIMESTRE.name,
                passingGrade = 6.0,
                gradeCalcMethod = GradeCalcMethod.AVERAGE.name,
            )
        )
        val defaultPeriods = defaultPeriodsFor(newSchoolId, PeriodType.TRIMESTRE, year)
        schoolDao.insertPeriods(defaultPeriods)
        teacherDao.upsertProfile(
            (profile ?: TeacherProfileEntity()).copy(activeSchoolId = newSchoolId)
        )
        return newSchoolId
    }

    suspend fun setActiveSchool(schoolId: Long) {
        val current = teacherDao.getProfile() ?: TeacherProfileEntity()
        teacherDao.upsertProfile(current.copy(activeSchoolId = schoolId))
    }

    suspend fun saveTeacherName(name: String) {
        val current = teacherDao.getProfile() ?: TeacherProfileEntity()
        teacherDao.upsertProfile(current.copy(teacherName = name.trim()))
    }

    suspend fun createNewSchool(
        name: String,
        subjects: List<String>,
        periodType: PeriodType,
        passingGrade: Double,
        gradeCalcMethod: GradeCalcMethod,
        periodDates: List<Pair<String, String>>,
    ): Long {
        val schoolId = schoolDao.insertSchool(
            SchoolEntity(
                name = name.trim().ifEmpty { "Nova Escola" },
                subjectsSerialized = subjects.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n"),
                periodType = periodType.name,
                passingGrade = passingGrade,
                gradeCalcMethod = gradeCalcMethod.name,
            )
        )
        val year = DateUtils.currentYear()
        val defaults = defaultPeriodsFor(schoolId, periodType, year)
        val periods = defaults.mapIndexed { idx, def ->
            val custom = periodDates.getOrNull(idx)
            def.copy(
                startDate = custom?.first ?: def.startDate,
                endDate = custom?.second ?: def.endDate,
            )
        }
        schoolDao.insertPeriods(periods)
        return schoolId
    }

    suspend fun updateSchoolAndSyncClasses(
        schoolId: Long,
        name: String,
        subjects: List<String>,
        periodType: PeriodType,
        passingGrade: Double,
        gradeCalcMethod: GradeCalcMethod,
        periodInputs: List<Pair<String, String>>,
    ) {
        val existing = schoolDao.getSchool(schoolId) ?: return
        schoolDao.updateSchool(
            existing.copy(
                name = name.trim().ifEmpty { existing.name },
                subjectsSerialized = subjects.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n"),
                periodType = periodType.name,
                passingGrade = passingGrade,
                gradeCalcMethod = gradeCalcMethod.name,
            )
        )

        val currentPeriods = schoolDao.getPeriodsForSchool(schoolId).sortedBy { it.periodIndex }
        val neededCount = periodType.count
        val year = DateUtils.currentYear()
        val defaults = defaultPeriodsFor(schoolId, periodType, year)

        val updatedPeriods = mutableListOf<SchoolPeriodEntity>()
        for (i in 0 until neededCount) {
            val idx = i + 1
            val start = periodInputs.getOrNull(i)?.first ?: defaults[i].startDate
            val end = periodInputs.getOrNull(i)?.second ?: defaults[i].endDate
            val periodName = "${idx}º ${periodType.unitName}"
            val old = currentPeriods.getOrNull(i)
            if (old != null) {
                val updated = old.copy(name = periodName, startDate = start, endDate = end)
                schoolDao.updatePeriod(updated)
                updatedPeriods.add(updated)
            } else {
                val insertedIds = schoolDao.insertPeriods(
                    listOf(
                        SchoolPeriodEntity(
                            schoolId = schoolId,
                            periodIndex = idx,
                            name = periodName,
                            startDate = start,
                            endDate = end,
                        )
                    )
                )
                updatedPeriods.add(
                    SchoolPeriodEntity(
                        id = insertedIds.first(),
                        schoolId = schoolId,
                        periodIndex = idx,
                        name = periodName,
                        startDate = start,
                        endDate = end,
                    )
                )
            }
        }
        if (currentPeriods.size > neededCount) {
            val toDelete = currentPeriods.drop(neededCount).map { it.id }
            schoolDao.deletePeriodsByIds(toDelete)
        }

        // Sync lesson dates and plannedClasses for every classroom in this school
        val classrooms = classroomDao.getClassroomsForSchool(schoolId)
        for (classroom in classrooms) {
            syncClassroomSchedule(classroom, updatedPeriods)
        }
    }

    suspend fun deleteSchool(schoolId: Long) {
        schoolDao.deleteSchool(schoolId)
        val remaining = schoolDao.getAllSchools()
        val profile = teacherDao.getProfile() ?: TeacherProfileEntity()
        if (remaining.isNotEmpty()) {
            if (profile.activeSchoolId == schoolId) {
                teacherDao.upsertProfile(profile.copy(activeSchoolId = remaining.first().id))
            }
        } else {
            ensureDefaultSchoolExists()
        }
    }

    suspend fun createClassroomsFromDrafts(schoolId: Long, drafts: List<ClassroomDraft>) {
        val periods = schoolDao.getPeriodsForSchool(schoolId)
        for (draft in drafts) {
            val classroomId = classroomDao.insertClassroom(
                ClassroomEntity(
                    schoolId = schoolId,
                    name = draft.name.trim().ifEmpty { "Turma" },
                    subject = draft.subject.trim(),
                    weekdaysSerialized = draft.weekdays.sorted().joinToString(","),
                )
            )
            val students = draft.studentNames.mapIndexed { idx, sName ->
                StudentEntity(
                    classroomId = classroomId,
                    name = sName.trim(),
                    orderIndex = idx,
                )
            }
            val studentIds = classroomDao.insertStudents(students)
            val insertedStudents = students.mapIndexed { idx, s -> s.copy(id = studentIds[idx]) }

            val weekdays = draft.weekdays
            for (period in periods) {
                val dates = DateUtils.generateDatesInRange(period.startDate, period.endDate, weekdays)
                classroomDao.upsertPeriodMeta(
                    ClassroomPeriodMetaEntity(
                        classroomId = classroomId,
                        schoolPeriodId = period.id,
                        plannedClasses = dates.size * 2,
                        givenClasses = 0,
                    )
                )
                val dayEntities = dates.map { date ->
                    LessonDayEntity(
                        classroomId = classroomId,
                        schoolPeriodId = period.id,
                        dateIso = date.toIso(),
                    )
                }
                val dayIds = classroomDao.insertLessonDays(dayEntities)
                val attendances = mutableListOf<AttendanceEntity>()
                for (dayId in dayIds) {
                    for (student in insertedStudents) {
                        attendances.add(
                            AttendanceEntity(
                                lessonDayId = dayId,
                                studentId = student.id,
                                status = AttendanceStatus.PRESENT.code,
                            )
                        )
                    }
                }
                if (attendances.isNotEmpty()) {
                    classroomDao.upsertAttendances(attendances)
                }
            }
        }
    }

    suspend fun deleteClassroom(classroomId: Long) {
        classroomDao.deleteClassroom(classroomId)
    }

    suspend fun updateClassroomSubject(classroomId: Long, subject: String) {
        val existing = classroomDao.getClassroom(classroomId) ?: return
        classroomDao.updateClassroom(existing.copy(subject = subject.trim()))
    }

    suspend fun updateClassroomWeekdays(classroomId: Long, weekdays: Set<Int>) {
        val existing = classroomDao.getClassroom(classroomId) ?: return
        val updated = existing.copy(weekdaysSerialized = weekdays.sorted().joinToString(","))
        classroomDao.updateClassroom(updated)
        val periods = schoolDao.getPeriodsForSchool(existing.schoolId)
        syncClassroomSchedule(updated, periods)
    }

    private suspend fun syncClassroomSchedule(
        classroom: ClassroomEntity,
        periods: List<SchoolPeriodEntity>,
    ) {
        val weekdays = classroom.weekdaysSerialized
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
        val students = classroomDao.getStudents(classroom.id)

        for (period in periods) {
            val targetDates = DateUtils.generateDatesInRange(period.startDate, period.endDate, weekdays)
            val targetIsoSet = targetDates.map { it.toIso() }.toSet()
            val existingDays = classroomDao.getLessonDaysForPeriod(classroom.id, period.id)
            val existingIsoMap = existingDays.associateBy { it.dateIso }

            // Delete days no longer in range/weekday
            val toDelete = existingDays.filter { it.dateIso !in targetIsoSet }.map { it.id }
            if (toDelete.isNotEmpty()) {
                classroomDao.deleteLessonDaysByIds(toDelete)
            }

            // Insert missing days
            val missingDays = targetDates
                .filter { it.toIso() !in existingIsoMap }
                .map { date ->
                    LessonDayEntity(
                        classroomId = classroom.id,
                        schoolPeriodId = period.id,
                        dateIso = date.toIso(),
                    )
                }
            if (missingDays.isNotEmpty()) {
                val insertedIds = classroomDao.insertLessonDays(missingDays)
                val attendances = mutableListOf<AttendanceEntity>()
                for (dayId in insertedIds) {
                    for (student in students) {
                        attendances.add(
                            AttendanceEntity(
                                lessonDayId = dayId,
                                studentId = student.id,
                                status = AttendanceStatus.PRESENT.code,
                            )
                        )
                    }
                }
                if (attendances.isNotEmpty()) {
                    classroomDao.upsertAttendances(attendances)
                }
            }

            // Update plannedClasses = targetDates.size * 2
            val existingMeta = classroomDao.getPeriodMeta(classroom.id, period.id)
            classroomDao.upsertPeriodMeta(
                ClassroomPeriodMetaEntity(
                    id = existingMeta?.id ?: 0L,
                    classroomId = classroom.id,
                    schoolPeriodId = period.id,
                    plannedClasses = targetDates.size * 2,
                    givenClasses = existingMeta?.givenClasses ?: 0,
                )
            )
        }
    }

    suspend fun updatePeriodCounts(
        classroomId: Long,
        schoolPeriodId: Long,
        plannedClasses: Int,
        givenClasses: Int,
    ) {
        val existing = classroomDao.getPeriodMeta(classroomId, schoolPeriodId)
        classroomDao.upsertPeriodMeta(
            ClassroomPeriodMetaEntity(
                id = existing?.id ?: 0L,
                classroomId = classroomId,
                schoolPeriodId = schoolPeriodId,
                plannedClasses = plannedClasses.coerceAtLeast(0),
                givenClasses = givenClasses.coerceAtLeast(0),
            )
        )
    }

    suspend fun addStudentManually(classroomId: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existingStudents = classroomDao.getStudents(classroomId)
        val nextOrder = (existingStudents.maxOfOrNull { it.orderIndex } ?: -1) + 1
        val newStudentId = classroomDao.insertStudent(
            StudentEntity(
                classroomId = classroomId,
                name = trimmed,
                orderIndex = nextOrder,
            )
        )
        // Initialize default "P" attendance for all existing lesson days in this classroom
        val classroom = classroomDao.getClassroom(classroomId) ?: return
        val periods = schoolDao.getPeriodsForSchool(classroom.schoolId)
        val days = periods.flatMap { classroomDao.getLessonDaysForPeriod(classroomId, it.id) }
        val attendances = days.map { day ->
            AttendanceEntity(
                lessonDayId = day.id,
                studentId = newStudentId,
                status = AttendanceStatus.PRESENT.code,
            )
        }
        if (attendances.isNotEmpty()) {
            classroomDao.upsertAttendances(attendances)
        }
    }

    suspend fun toggleStudentStrikethrough(student: StudentEntity) {
        classroomDao.updateStudent(student.copy(isStruckThrough = !student.isStruckThrough))
    }

    suspend fun cycleAttendance(lessonDayId: Long, studentId: Long) {
        val existing = classroomDao.getAttendance(lessonDayId, studentId)
        val currentStatus = AttendanceStatus.fromCode(existing?.status ?: "P")
        val nextStatus = currentStatus.next()
        classroomDao.upsertAttendance(
            AttendanceEntity(
                id = existing?.id ?: 0L,
                lessonDayId = lessonDayId,
                studentId = studentId,
                status = nextStatus.code,
            )
        )
    }

    suspend fun toggleNoClassDay(lessonDay: LessonDayEntity) {
        val nextNoClass = !lessonDay.isNoClass
        val nextContent = if (nextNoClass) {
            "Sem aula"
        } else {
            if (lessonDay.content == "Sem aula") "" else lessonDay.content
        }
        classroomDao.updateLessonDay(
            lessonDay.copy(
                isNoClass = nextNoClass,
                content = nextContent,
            )
        )
    }

    suspend fun updateLessonContent(lessonDay: LessonDayEntity, newContent: String) {
        classroomDao.updateLessonDay(lessonDay.copy(content = newContent))
    }

    suspend fun updateClassNotes(classroomId: Long, notes: String) {
        val existing = classroomDao.getClassroom(classroomId) ?: return
        classroomDao.updateClassroom(existing.copy(classNotes = notes))
    }

    suspend fun createEvaluation(
        classroomId: Long,
        schoolPeriodId: Long,
        name: String,
        maxValue: Double,
    ) {
        val trimmed = name.trim().ifEmpty { "Avaliação" }
        val periodEvals = classroomDao.getEvaluations(classroomId)
            .filter { it.schoolPeriodId == schoolPeriodId }
        val nextOrder = (periodEvals.maxOfOrNull { it.createdOrder } ?: 0) + 1
        classroomDao.insertEvaluation(
            EvaluationEntity(
                classroomId = classroomId,
                schoolPeriodId = schoolPeriodId,
                name = trimmed,
                maxValue = maxValue.coerceAtLeast(0.0),
                createdOrder = nextOrder,
            )
        )
    }

    suspend fun deleteEvaluation(evaluationId: Long) {
        classroomDao.deleteEvaluation(evaluationId)
    }

    suspend fun saveStudentScore(evaluationId: Long, studentId: Long, score: Double) {
        val existing = classroomDao.getStudentScore(evaluationId, studentId)
        classroomDao.upsertScore(
            StudentScoreEntity(
                id = existing?.id ?: 0L,
                evaluationId = evaluationId,
                studentId = studentId,
                score = score,
            )
        )
    }

    suspend fun saveRecoveryAndFinal(
        classroomId: Long,
        schoolPeriodId: Long,
        studentId: Long,
        recoveryScore: Double?,
        manualFinalScore: Double?,
    ) {
        val existing = classroomDao.getPeriodSummary(classroomId, schoolPeriodId, studentId)
        classroomDao.upsertPeriodSummary(
            StudentPeriodSummaryEntity(
                id = existing?.id ?: 0L,
                classroomId = classroomId,
                schoolPeriodId = schoolPeriodId,
                studentId = studentId,
                recoveryScore = recoveryScore,
                manualFinalScore = manualFinalScore,
            )
        )
    }

    companion object {
        fun defaultPeriodsFor(
            schoolId: Long,
            periodType: PeriodType,
            year: Int,
        ): List<SchoolPeriodEntity> = when (periodType) {
            PeriodType.BIMESTRE -> listOf(
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 1, name = "1º Bimestre", startDate = "02/02/$year", endDate = "17/04/$year"),
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 2, name = "2º Bimestre", startDate = "20/04/$year", endDate = "03/07/$year"),
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 3, name = "3º Bimestre", startDate = "20/07/$year", endDate = "02/10/$year"),
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 4, name = "4º Bimestre", startDate = "05/10/$year", endDate = "15/12/$year"),
            )
            PeriodType.TRIMESTRE -> listOf(
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 1, name = "1º Trimestre", startDate = "02/02/$year", endDate = "30/04/$year"),
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 2, name = "2º Trimestre", startDate = "04/05/$year", endDate = "31/08/$year"),
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 3, name = "3º Trimestre", startDate = "01/09/$year", endDate = "15/12/$year"),
            )
            PeriodType.SEMESTRE -> listOf(
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 1, name = "1º Semestre", startDate = "02/02/$year", endDate = "03/07/$year"),
                SchoolPeriodEntity(schoolId = schoolId, periodIndex = 2, name = "2º Semestre", startDate = "20/07/$year", endDate = "15/12/$year"),
            )
        }
    }
}

private data class Quint<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
)
