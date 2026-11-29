package com.example.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.AttendanceStatus
import com.example.data.model.DiaryCalculator
import com.example.data.repository.FullClassroomData
import com.example.util.DateUtils
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max

object PdfExporter {
    // A4 Landscape (points)
    private const val PAGE_WIDTH = 842
    private const val PAGE_HEIGHT = 595
    private const val MARGIN = 24f
    private const val USABLE_WIDTH = PAGE_WIDTH - 2 * MARGIN

    private val borderPaint = Paint().apply {
        color = Color.parseColor("#64748B")
        style = Paint.Style.STROKE
        strokeWidth = 0.8f
    }

    private val headerBgPaint = Paint().apply {
        color = Color.parseColor("#E8EEF5")
        style = Paint.Style.FILL
    }

    private val pastBgPaint = Paint().apply {
        color = Color.parseColor("#E5E7EB")
        style = Paint.Style.FILL
    }

    private val noClassBgPaint = Paint().apply {
        color = Color.parseColor("#FEE2E2")
        style = Paint.Style.FILL
    }

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E3A5F")
        textSize = 13f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 8f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 8f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private val struckTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6B7280")
        textSize = 8f
        flags = flags or Paint.STRIKE_THRU_TEXT_FLAG
    }

    private val redBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C62828")
        textSize = 8f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val blueBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1565C0")
        textSize = 8f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun exportPeriodPdf(
        data: FullClassroomData,
        periodId: Long,
        outputFile: File,
    ): File {
        val doc = PdfDocument()
        try {
            var pageNum = 1
            pageNum = appendPeriodPages(doc, data, periodId, pageNum)
            FileOutputStream(outputFile).use { fos ->
                doc.writeTo(fos)
            }
        } finally {
            doc.close()
        }
        return outputFile
    }

    fun exportConsolidatedPdf(
        data: FullClassroomData,
        outputFile: File,
    ): File {
        val doc = PdfDocument()
        try {
            var pageNum = 1
            val periods = data.school.periods.sortedBy { it.periodIndex }
            for (period in periods) {
                pageNum = appendPeriodPages(doc, data, period.id, pageNum)
            }
            appendConsolidatedPages(doc, data, pageNum)
            FileOutputStream(outputFile).use { fos ->
                doc.writeTo(fos)
            }
        } finally {
            doc.close()
        }
        return outputFile
    }

    private fun appendPeriodPages(
        doc: PdfDocument,
        data: FullClassroomData,
        periodId: Long,
        startPageNum: Int,
    ): Int {
        var pageNum = startPageNum
        val period = data.school.periods.first { it.id == periodId }
        val meta = data.periodMetas.firstOrNull { it.schoolPeriodId == periodId }
        val periodDays = data.lessonDays.filter { it.schoolPeriodId == periodId }.sortedBy { it.dateIso }
        val periodEvals = data.evaluations.filter { it.schoolPeriodId == periodId }.sortedBy { it.createdOrder }

        val attendanceMap = data.attendances.associate { (it.lessonDayId to it.studentId) to it.status }
        val scoreMap = data.scores.associate { (it.evaluationId to it.studentId) to it.score }
        val summaryMap = data.summaries.associateBy { it.schoolPeriodId to it.studentId }

        val todayIso = DateUtils.today().toIso()
        val passingGrade = data.school.school.passingGrade
        val calcMethod = data.school.gradeCalcEnum

        val nameColW = 140f
        val dayColW = 24f
        val faltasColW = 34f
        val evalColW = 46f
        val avgColW = 38f
        val recColW = 36f
        val finalColW = 42f
        val rowH = 16f

        data class ColSpec(
            val title: String,
            val width: Float,
            val bg: Paint? = null,
            val kind: String,
            val refIndex: Int = -1,
        )

        val dynamicCols = mutableListOf<ColSpec>()
        periodDays.forEachIndexed { idx, day ->
            val bg = when {
                day.isNoClass -> noClassBgPaint
                day.dateIso <= todayIso -> pastBgPaint
                else -> null
            }
            dynamicCols.add(ColSpec(DateUtils.isoToDayMonth(day.dateIso), dayColW, bg, "DAY", idx))
        }
        dynamicCols.add(ColSpec("Faltas", faltasColW, headerBgPaint, "FALTAS"))
        periodEvals.forEachIndexed { idx, eval ->
            dynamicCols.add(ColSpec(eval.name.take(8), evalColW, headerBgPaint, "EVAL", idx))
        }
        dynamicCols.add(ColSpec("Média", avgColW, headerBgPaint, "MEDIA"))
        dynamicCols.add(ColSpec("Rec.", recColW, headerBgPaint, "REC"))
        dynamicCols.add(ColSpec("M.Final", finalColW, headerBgPaint, "FINAL"))

        // Chunk dynamic columns horizontally so they always fit on landscape pages cleanly
        val colChunks = mutableListOf<List<ColSpec>>()
        var currentChunk = mutableListOf<ColSpec>()
        var currentWidth = nameColW
        for (col in dynamicCols) {
            if (currentChunk.isNotEmpty() && currentWidth + col.width > USABLE_WIDTH) {
                colChunks.add(currentChunk)
                currentChunk = mutableListOf()
                currentWidth = nameColW
            }
            currentChunk.add(col)
            currentWidth += col.width
        }
        if (currentChunk.isNotEmpty()) colChunks.add(currentChunk)

        val studentsPerPage = 26
        val studentChunks = if (data.students.isEmpty()) listOf(emptyList()) else data.students.chunked(studentsPerPage)

        for (colChunk in colChunks) {
            for (sChunk in studentChunks) {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                var y = MARGIN + 12f
                y = drawPeriodHeader(
                    canvas = canvas,
                    yStart = y,
                    schoolName = data.school.school.name,
                    teacherName = data.teacherName,
                    subject = data.classroom.subject,
                    className = data.classroom.name,
                    periodLabel = "${period.name} (${period.startDate} - ${period.endDate})",
                    planned = meta?.plannedClasses ?: (periodDays.size * 2),
                    given = meta?.givenClasses ?: 0,
                )

                // Draw table header
                var x = MARGIN
                drawCell(canvas, x, y, nameColW, rowH + 4f, "Aluno", headerBgPaint, headerTextPaint, alignCenter = false)
                x += nameColW
                for (col in colChunk) {
                    drawCell(canvas, x, y, col.width, rowH + 4f, col.title, col.bg ?: headerBgPaint, headerTextPaint, alignCenter = true)
                    x += col.width
                }
                y += rowH + 4f

                // Draw student rows
                for (student in sChunk) {
                    x = MARGIN
                    val namePaint = if (student.isStruckThrough) struckTextPaint else cellTextPaint
                    drawCell(canvas, x, y, nameColW, rowH, student.name, null, namePaint, alignCenter = false)
                    x += nameColW

                    val totalAbsences = DiaryCalculator.calculateStudentPeriodAbsences(student.id, periodDays, attendanceMap)
                    val avg = DiaryCalculator.calculateStudentPeriodAverage(student.id, periodEvals, scoreMap, calcMethod)
                    val summary = summaryMap[periodId to student.id]
                    val finalGrade = DiaryCalculator.calculateStudentPeriodFinal(avg, passingGrade, summary)

                    for (col in colChunk) {
                        when (col.kind) {
                            "DAY" -> {
                                val day = periodDays[col.refIndex]
                                if (day.isNoClass) {
                                    drawCell(canvas, x, y, col.width, rowH, "S/A", noClassBgPaint, redBoldPaint, alignCenter = true)
                                } else {
                                    val code = attendanceMap[day.id to student.id] ?: AttendanceStatus.PRESENT.code
                                    val p = if (code == "F") redBoldPaint else if (student.isStruckThrough) struckTextPaint else cellTextPaint
                                    drawCell(canvas, x, y, col.width, rowH, code, null, p, alignCenter = true)
                                }
                            }
                            "FALTAS" -> {
                                drawCell(canvas, x, y, col.width, rowH, totalAbsences.toString(), null, cellTextPaint, alignCenter = true)
                            }
                            "EVAL" -> {
                                val eval = periodEvals[col.refIndex]
                                val score = scoreMap[eval.id to student.id] ?: 0.0
                                drawCell(canvas, x, y, col.width, rowH, DateUtils.formatGrade(score), null, cellTextPaint, alignCenter = true)
                            }
                            "MEDIA" -> {
                                drawCell(canvas, x, y, col.width, rowH, DateUtils.formatGrade(avg), null, headerTextPaint, alignCenter = true)
                            }
                            "REC" -> {
                                val text = if (avg >= passingGrade) "-" else summary?.recoveryScore?.let { DateUtils.formatGrade(it) } ?: "-"
                                drawCell(canvas, x, y, col.width, rowH, text, null, cellTextPaint, alignCenter = true)
                            }
                            "FINAL" -> {
                                drawCell(canvas, x, y, col.width, rowH, DateUtils.formatGrade(finalGrade), null, headerTextPaint, alignCenter = true)
                            }
                        }
                        x += col.width
                    }
                    y += rowH
                }

                doc.finishPage(page)
            }
        }

        // Draw Lesson Contents section on the period's content page (with dd/MM dates)
        if (periodDays.isNotEmpty() || data.classroom.classNotes.isNotBlank()) {
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create())
            var canvas = page.canvas
            var y = MARGIN + 12f
            y = drawPeriodHeader(
                canvas = canvas,
                yStart = y,
                schoolName = data.school.school.name,
                teacherName = data.teacherName,
                subject = data.classroom.subject,
                className = data.classroom.name,
                periodLabel = "${period.name} — Conteúdos das Aulas",
                planned = meta?.plannedClasses ?: (periodDays.size * 2),
                given = meta?.givenClasses ?: 0,
            )

            val dateW = 60f
            val contentW = USABLE_WIDTH - dateW
            drawCell(canvas, MARGIN, y, dateW, 18f, "Data", headerBgPaint, headerTextPaint, alignCenter = true)
            drawCell(canvas, MARGIN + dateW, y, contentW, 18f, "Conteúdo da Aula", headerBgPaint, headerTextPaint, alignCenter = false)
            y += 18f

            val tp = TextPaint(cellTextPaint)
            for (day in periodDays) {
                val text = day.content.ifBlank { if (day.isNoClass) "Sem aula" else "-" }
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, (contentW - 10f).toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(1f, 1.05f)
                    .build()
                val h = max(18f, layout.height + 8f)
                if (y + h > PAGE_HEIGHT - MARGIN) {
                    doc.finishPage(page)
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create())
                    canvas = page.canvas
                    y = MARGIN + 8f
                    drawCell(canvas, MARGIN, y, dateW, 18f, "Data", headerBgPaint, headerTextPaint, alignCenter = true)
                    drawCell(canvas, MARGIN + dateW, y, contentW, 18f, "Conteúdo da Aula", headerBgPaint, headerTextPaint, alignCenter = false)
                    y += 18f
                }
                val bg = if (day.isNoClass) noClassBgPaint else null
                drawCell(canvas, MARGIN, y, dateW, h, DateUtils.isoToDayMonth(day.dateIso), bg, cellTextPaint, alignCenter = true)
                if (bg != null) {
                    canvas.drawRect(MARGIN + dateW, y, MARGIN + dateW + contentW, y + h, bg)
                }
                canvas.drawRect(MARGIN + dateW, y, MARGIN + dateW + contentW, y + h, borderPaint)
                canvas.save()
                canvas.translate(MARGIN + dateW + 5f, y + 4f)
                layout.draw(canvas)
                canvas.restore()
                y += h
            }

            if (data.classroom.classNotes.isNotBlank()) {
                y += 10f
                if (y + 36f > PAGE_HEIGHT - MARGIN) {
                    doc.finishPage(page)
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create())
                    canvas = page.canvas
                    y = MARGIN + 8f
                }
                drawCell(canvas, MARGIN, y, USABLE_WIDTH, 18f, "Anotações sobre a turma: ${data.classroom.classNotes}", headerBgPaint, cellTextPaint, alignCenter = false)
            }

            doc.finishPage(page)
        }

        return pageNum
    }

    private fun appendConsolidatedPages(
        doc: PdfDocument,
        data: FullClassroomData,
        startPageNum: Int,
    ): Int {
        var pageNum = startPageNum
        val report = DiaryCalculator.buildConsolidatedReport(data)

        val nameColW = 160f
        val pGradeW = 54f
        val pAbsW = 46f
        val totalW = 58f
        val missingW = 58f
        val statusW = 52f
        val rowH = 16f

        val studentChunks = if (report.rows.isEmpty()) listOf(emptyList()) else report.rows.chunked(24)

        for (chunk in studentChunks) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create())
            val canvas = page.canvas
            var y = MARGIN + 12f

            canvas.drawText("Consolidado — ${data.classroom.name}", MARGIN, y, titlePaint)
            y += 14f
            canvas.drawText(
                "Escola: ${data.school.school.name}  |  Professor(a): ${data.teacherName.ifBlank { "Professor(a)" }}  |  Matéria: ${data.classroom.subject.ifBlank { "-" }}  |  Nota necessária: ${DateUtils.formatGrade(report.requiredTotalPoints)}",
                MARGIN,
                y,
                subTitlePaint,
            )
            y += 14f
            canvas.drawText(
                "Total de alunos ativos: ${report.activeStudentCount}   |   Aprovados: ${String.format(Locale.US, "%.1f%%", report.approvedPercentage)}   |   Reprovados: ${String.format(Locale.US, "%.1f%%", report.failedPercentage)}",
                MARGIN,
                y,
                headerTextPaint,
            )
            y += 10f

            // Header
            var x = MARGIN
            drawCell(canvas, x, y, nameColW, rowH + 4f, "Aluno", headerBgPaint, headerTextPaint, alignCenter = false)
            x += nameColW
            for (p in report.periods) {
                drawCell(canvas, x, y, pGradeW, rowH + 4f, "${p.periodIndex}º N.", headerBgPaint, headerTextPaint, alignCenter = true)
                x += pGradeW
                drawCell(canvas, x, y, pAbsW, rowH + 4f, "${p.periodIndex}º F.", headerBgPaint, headerTextPaint, alignCenter = true)
                x += pAbsW
            }
            drawCell(canvas, x, y, totalW, rowH + 4f, "Soma", headerBgPaint, headerTextPaint, alignCenter = true)
            x += totalW
            drawCell(canvas, x, y, missingW, rowH + 4f, "Falta", headerBgPaint, headerTextPaint, alignCenter = true)
            x += missingW
            drawCell(canvas, x, y, statusW, rowH + 4f, "Situação", headerBgPaint, headerTextPaint, alignCenter = true)
            y += rowH + 4f

            for (r in chunk) {
                x = MARGIN
                val namePaint = if (r.student.isStruckThrough) struckTextPaint else cellTextPaint
                drawCell(canvas, x, y, nameColW, rowH, r.student.name, null, namePaint, alignCenter = false)
                x += nameColW

                r.periodGrades.indices.forEach { idx ->
                    drawCell(canvas, x, y, pGradeW, rowH, DateUtils.formatGrade(r.periodGrades[idx]), null, cellTextPaint, alignCenter = true)
                    x += pGradeW
                    drawCell(canvas, x, y, pAbsW, rowH, r.periodAbsences[idx].toString(), null, cellTextPaint, alignCenter = true)
                    x += pAbsW
                }
                drawCell(canvas, x, y, totalW, rowH, DateUtils.formatGrade(r.totalGrade), null, headerTextPaint, alignCenter = true)
                x += totalW
                drawCell(canvas, x, y, missingW, rowH, DateUtils.formatGrade(r.missingPoints), null, cellTextPaint, alignCenter = true)
                x += missingW
                drawCell(
                    canvas,
                    x,
                    y,
                    statusW,
                    rowH,
                    if (r.isApproved) "AP" else "REP",
                    null,
                    if (r.isApproved) blueBoldPaint else redBoldPaint,
                    alignCenter = true,
                )
                y += rowH
            }

            doc.finishPage(page)
        }

        return pageNum
    }

    private fun drawPeriodHeader(
        canvas: Canvas,
        yStart: Float,
        schoolName: String,
        teacherName: String,
        subject: String,
        className: String,
        periodLabel: String,
        planned: Int,
        given: Int,
    ): Float {
        var y = yStart
        canvas.drawText("Diário de Classe — $className ($periodLabel)", MARGIN, y, titlePaint)
        y += 14f
        canvas.drawText(
            "Escola: $schoolName  |  Professor(a): ${teacherName.ifBlank { "Professor(a)" }}  |  Matéria: ${subject.ifBlank { "-" }}  |  Aulas previstas: $planned  |  Aulas dadas: $given",
            MARGIN,
            y,
            subTitlePaint,
        )
        return y + 10f
    }

    private fun drawCell(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        text: String,
        bgPaint: Paint?,
        textPaint: Paint,
        alignCenter: Boolean,
    ) {
        if (bgPaint != null) {
            canvas.drawRect(x, y, x + w, y + h, bgPaint)
        }
        canvas.drawRect(x, y, x + w, y + h, borderPaint)

        val padding = 4f
        val maxTextW = (w - 2 * padding).coerceAtLeast(4f)
        val clipped = clipText(text, textPaint, maxTextW)
        val textW = textPaint.measureText(clipped)
        val drawX = if (alignCenter) {
            x + (w - textW) / 2f
        } else {
            x + padding
        }
        val fontMetrics = textPaint.fontMetrics
        val drawY = y + h / 2f - (fontMetrics.ascent + fontMetrics.descent) / 2f
        canvas.drawText(clipped, drawX, drawY, textPaint)
    }

    private fun clipText(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxW) {
            end--
        }
        return if (end <= 1) text.take(1) else text.substring(0, end) + "…"
    }
}
