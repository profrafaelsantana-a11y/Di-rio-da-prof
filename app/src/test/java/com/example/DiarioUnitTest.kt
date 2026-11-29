package com.example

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
import com.example.data.model.DiaryCalculator
import com.example.data.model.GradeCalcMethod
import com.example.data.model.PeriodType
import com.example.data.repository.FullClassroomData
import com.example.data.repository.SchoolWithPeriods
import com.example.export.ExcelCell
import com.example.export.ExcelCellValue
import com.example.export.ExcelHelper
import com.example.export.ExcelSheet
import com.example.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

class DiarioUnitTest {

    @Test
    fun dateUtils_parsesAndGeneratesWeekdaysCorrectly() {
        val dates = DateUtils.generateDatesInRange(
            startBr = "02/02/2026",
            endBr = "13/02/2026",
            weekdays = setOf(1, 3),
        )
        assertEquals(4, dates.size)
        assertEquals("02/02", dates.first().toDayMonth())
        assertEquals("11/02/2026", dates.last().toBr())
    }

    @Test
    fun excelHelper_importsMultipleSheetsWithDifferentHeaders() {
        val sheets = listOf(
            ExcelSheet(
                name = "6º Ano A",
                rows = listOf(
                    listOf(ExcelCell(ExcelCellValue.Text("Lista de chamada"))),
                    listOf(ExcelCell(ExcelCellValue.Text("Aluno"))),
                    listOf(ExcelCell(ExcelCellValue.Text("Ana Clara"))),
                    listOf(ExcelCell(ExcelCellValue.Text("Bruno Lima"))),
                ),
            ),
            ExcelSheet(
                name = "7º Ano B",
                rows = listOf(
                    listOf(ExcelCell(ExcelCellValue.Text("Estudantes"))),
                    listOf(ExcelCell(ExcelCellValue.Text("Carlos Souza"))),
                ),
            ),
        )
        val baos = ByteArrayOutputStream()
        ExcelHelper.writeWorkbook(sheets, baos)

        val imported = ExcelHelper.parseStudentSheets(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(2, imported.size)
        assertEquals("6º Ano A", imported[0].sheetName)
        assertEquals(listOf("Ana Clara", "Bruno Lima"), imported[0].studentNames)
        assertEquals("7º Ano B", imported[1].sheetName)
        assertEquals(listOf("Carlos Souza"), imported[1].studentNames)
    }

    @Test
    fun diaryCalculator_calculatesAbsencesMultipliedByTwoAndConsolidatedStatus() {
        val data = sampleClassroomData()
        val report = DiaryCalculator.buildConsolidatedReport(data)

        assertEquals(2, report.activeStudentCount)
        assertEquals(18.0, report.requiredTotalPoints, 0.001)

        val ana = report.rows[0]
        assertEquals(2, ana.periodAbsences[0])
        assertTrue(ana.isApproved)
        assertEquals(0.0, ana.missingPoints, 0.001)

        val bruno = report.rows[1]
        assertFalse(bruno.isApproved)
        assertTrue(bruno.missingPoints > 0.0)

        assertEquals(50.0, report.approvedPercentage, 0.01)
        assertEquals(50.0, report.failedPercentage, 0.01)
    }

    @Test
    fun excelExport_generatesFourSheetsForThreeTrimesters() {
        val data = sampleClassroomData()
        val tempDir = java.nio.file.Files.createTempDirectory("diario_test").toFile()
        try {
            val xlsxFile = File(tempDir, "consolidado.xlsx")
            ExcelHelper.exportConsolidatedExcel(data, xlsxFile)
            assertTrue(xlsxFile.exists() && xlsxFile.length() > 500)

            var sheetXmlCount = 0
            ZipInputStream(xlsxFile.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name.startsWith("xl/worksheets/sheet") && entry.name.endsWith(".xml")) {
                        sheetXmlCount++
                    }
                    entry = zis.nextEntry
                }
            }
            assertEquals(4, sheetXmlCount)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun sampleClassroomData(): FullClassroomData {
        val school = SchoolEntity(
            id = 1L,
            name = "Colégio Modelo",
            subjectsSerialized = "Matemática",
            periodType = PeriodType.TRIMESTRE.name,
            passingGrade = 6.0,
            gradeCalcMethod = GradeCalcMethod.AVERAGE.name,
        )
        val periods = listOf(
            SchoolPeriodEntity(1L, 1L, 1, "1º Trimestre", "02/02/2026", "30/04/2026"),
            SchoolPeriodEntity(2L, 1L, 2, "2º Trimestre", "04/05/2026", "31/08/2026"),
            SchoolPeriodEntity(3L, 1L, 3, "3º Trimestre", "01/09/2026", "15/12/2026"),
        )
        val classroom = ClassroomEntity(
            id = 1L,
            schoolId = 1L,
            name = "8º Ano A",
            subject = "Matemática",
            weekdaysSerialized = "1,3",
            classNotes = "Turma participativa",
        )
        val students = listOf(
            StudentEntity(1L, 1L, "Ana", isStruckThrough = false, orderIndex = 0),
            StudentEntity(2L, 1L, "Bruno", isStruckThrough = false, orderIndex = 1),
            StudentEntity(3L, 1L, "Carlos (Transferido)", isStruckThrough = true, orderIndex = 2),
        )
        val days = listOf(
            LessonDayEntity(1L, 1L, 1L, "2026-02-02", isNoClass = false, content = "Frações"),
            LessonDayEntity(2L, 1L, 1L, "2026-02-04", isNoClass = true, content = "Sem aula"),
        )
        val attendances = listOf(
            AttendanceEntity(1L, 1L, 1L, "F"),
            AttendanceEntity(2L, 1L, 2L, "P"),
        )
        val evals = listOf(
            EvaluationEntity(1L, 1L, 1L, "Prova 1", 10.0, 1),
            EvaluationEntity(2L, 1L, 2L, "Prova 2", 10.0, 1),
            EvaluationEntity(3L, 1L, 3L, "Prova 3", 10.0, 1),
        )
        val scores = listOf(
            StudentScoreEntity(1L, 1L, 1L, 7.0),
            StudentScoreEntity(2L, 2L, 1L, 7.0),
            StudentScoreEntity(3L, 3L, 1L, 7.0),
            StudentScoreEntity(4L, 1L, 2L, 4.0),
            StudentScoreEntity(5L, 2L, 2L, 4.0),
            StudentScoreEntity(6L, 3L, 2L, 4.0),
        )
        val summaries = listOf(
            StudentPeriodSummaryEntity(1L, 1L, 1L, 2L, recoveryScore = 5.0, manualFinalScore = 5.0),
        )
        val metas = periods.map {
            ClassroomPeriodMetaEntity(it.id, 1L, it.id, plannedClasses = 4, givenClasses = 2)
        }

        return FullClassroomData(
            teacherName = "Prof. Helena",
            school = SchoolWithPeriods(school, periods),
            classroom = classroom,
            students = students,
            periodMetas = metas,
            lessonDays = days,
            attendances = attendances,
            evaluations = evals,
            scores = scores,
            summaries = summaries,
        )
    }
}
