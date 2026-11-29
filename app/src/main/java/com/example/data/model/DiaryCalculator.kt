package com.example.data.model

import com.example.data.local.AttendanceEntity
import com.example.data.local.EvaluationEntity
import com.example.data.local.LessonDayEntity
import com.example.data.local.SchoolPeriodEntity
import com.example.data.local.StudentEntity
import com.example.data.local.StudentPeriodSummaryEntity
import com.example.data.local.StudentScoreEntity
import com.example.data.repository.FullClassroomData
import kotlin.math.max

/**
 * Pure domain calculation helpers shared across UI, PDF export, and Excel export.
 */
object DiaryCalculator {

    fun calculateStudentPeriodAbsences(
        studentId: Long,
        periodDays: List<LessonDayEntity>,
        attendanceMap: Map<Pair<Long, Long>, String>,
    ): Int {
        var fCount = 0
        for (day in periodDays) {
            if (day.isNoClass) continue
            val code = attendanceMap[day.id to studentId] ?: AttendanceStatus.PRESENT.code
            if (code == AttendanceStatus.ABSENT.code) {
                fCount++
            }
        }
        return fCount * 2
    }

    fun calculateStudentPeriodAverage(
        studentId: Long,
        periodEvaluations: List<EvaluationEntity>,
        scoreMap: Map<Pair<Long, Long>, Double>,
        calcMethod: GradeCalcMethod,
    ): Double {
        if (periodEvaluations.isEmpty()) return 0.0
        val sum = periodEvaluations.sumOf { eval ->
            scoreMap[eval.id to studentId] ?: 0.0
        }
        return when (calcMethod) {
            GradeCalcMethod.SUM -> sum
            GradeCalcMethod.AVERAGE -> sum / periodEvaluations.size
        }
    }

    fun calculateStudentPeriodFinal(
        average: Double,
        passingGrade: Double,
        summary: StudentPeriodSummaryEntity?,
    ): Double {
        return if (average >= passingGrade) {
            average
        } else {
            summary?.manualFinalScore ?: average
        }
    }

    data class ConsolidatedStudentRow(
        val student: StudentEntity,
        val periodGrades: List<Double>,
        val periodAbsences: List<Int>,
        val totalGrade: Double,
        val missingPoints: Double,
        val isApproved: Boolean,
    )

    data class ConsolidatedReport(
        val periods: List<SchoolPeriodEntity>,
        val requiredTotalPoints: Double,
        val rows: List<ConsolidatedStudentRow>,
        val activeStudentCount: Int,
        val approvedPercentage: Double,
        val failedPercentage: Double,
    )

    fun buildConsolidatedReport(data: FullClassroomData): ConsolidatedReport {
        val periods = data.school.periods.sortedBy { it.periodIndex }
        val calcMethod = data.school.gradeCalcEnum
        val passingPerPeriod = data.school.school.passingGrade
        val requiredTotal = passingPerPeriod * periods.size.coerceAtLeast(1)

        val attendanceMap = data.attendances.associate { (it.lessonDayId to it.studentId) to it.status }
        val scoreMap = data.scores.associate { (it.evaluationId to it.studentId) to it.score }
        val summaryMap = data.summaries.associateBy { it.schoolPeriodId to it.studentId }

        val daysByPeriod = data.lessonDays.groupBy { it.schoolPeriodId }
        val evalsByPeriod = data.evaluations.groupBy { it.schoolPeriodId }

        val rows = data.students.map { student ->
            val grades = mutableListOf<Double>()
            val absences = mutableListOf<Int>()
            for (period in periods) {
                val pDays = daysByPeriod[period.id].orEmpty()
                val pEvals = evalsByPeriod[period.id].orEmpty()
                val abs = calculateStudentPeriodAbsences(student.id, pDays, attendanceMap)
                val avg = calculateStudentPeriodAverage(student.id, pEvals, scoreMap, calcMethod)
                val finalGrade = calculateStudentPeriodFinal(avg, passingPerPeriod, summaryMap[period.id to student.id])
                absences.add(abs)
                grades.add(finalGrade)
            }
            val total = grades.sum()
            val missing = max(0.0, requiredTotal - total)
            val approved = total + 1e-6 >= requiredTotal
            ConsolidatedStudentRow(
                student = student,
                periodGrades = grades,
                periodAbsences = absences,
                totalGrade = total,
                missingPoints = missing,
                isApproved = approved,
            )
        }

        val activeRows = rows.filter { !it.student.isStruckThrough }
        val activeCount = activeRows.size
        val approvedCount = activeRows.count { it.isApproved }
        val failedCount = activeRows.count { !it.isApproved }
        val approvedPct = if (activeCount > 0) (approvedCount * 100.0) / activeCount else 0.0
        val failedPct = if (activeCount > 0) (failedCount * 100.0) / activeCount else 0.0

        return ConsolidatedReport(
            periods = periods,
            requiredTotalPoints = requiredTotal,
            rows = rows,
            activeStudentCount = activeCount,
            approvedPercentage = approvedPct,
            failedPercentage = failedPct,
        )
    }
}
