package com.example.export

import com.example.data.model.AttendanceStatus
import com.example.data.model.DiaryCalculator
import com.example.data.repository.FullClassroomData
import com.example.util.DateUtils
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.max
import kotlin.math.min

data class ImportedExcelSheet(
    val sheetName: String,
    val studentNames: List<String>,
)

enum class ExcelCellStyle(val xfIndex: Int) {
    NORMAL(0),        // thin border, left aligned
    HEADER(1),        // bold, light blue-gray fill, thin border, center
    TITLE(2),         // bold, thin border, left
    GRADE(3),         // 0.00 numeric, thin border, right/center
    INTEGER(4),       // 0 integer, thin border, center
    CENTER(5),        // thin border, center
    NO_CLASS(6),      // light red fill, thin border, center
    PAST_HEADER(7),   // bold, gray fill, thin border, center
    AP_BLUE(8),       // bold blue text, thin border, center
    REP_RED(9),       // bold red text, thin border, center
    ABSENT_RED(10),   // bold red text, thin border, center
    STRUCK_TEXT(11),  // gray italic/struck text, thin border, left
}

sealed interface ExcelCellValue {
    data class Text(val value: String) : ExcelCellValue
    data class Number(val value: Double) : ExcelCellValue
}

data class ExcelCell(
    val value: ExcelCellValue,
    val style: ExcelCellStyle = ExcelCellStyle.NORMAL,
) {
    fun displayWidth(): Int = when (value) {
        is ExcelCellValue.Text -> value.value.lines().maxOfOrNull { it.length } ?: 0
        is ExcelCellValue.Number -> {
            if (style == ExcelCellStyle.INTEGER) value.value.toInt().toString().length
            else String.format(Locale.US, "%.2f", value.value).length
        }
    }
}

data class ExcelSheet(
    val name: String,
    val rows: List<List<ExcelCell>>,
)

object ExcelHelper {

    private val HEADER_KEYWORDS = setOf(
        "nome",
        "nomes",
        "aluno",
        "alunos",
        "estudante",
        "estudantes",
    )

    fun parseStudentSheets(inputStream: InputStream, fallbackName: String = "Turma 1"): List<ImportedExcelSheet> {
        val rawBytes = inputStream.readBytes()
        if (rawBytes.isEmpty()) return emptyList()

        // Try reading as ZIP (.xlsx)
        val entries = mutableMapOf<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val cleanName = entry.name.trimStart('/')
                        entries[cleanName] = zis.readBytes()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (_: Exception) {
            entries.clear()
        }

        if (entries.containsKey("xl/workbook.xml")) {
            return parseXlsxEntries(entries)
        }

        // Fallback: try CSV/TSV text file
        val text = rawBytes.toString(StandardCharsets.UTF_8)
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isNotEmpty()) {
            val colA = lines.map { line ->
                val sep = if (line.contains(';')) ';' else ','
                line.split(sep).firstOrNull()?.trim()?.trim('"') ?: ""
            }
            val students = extractStudentsFromColumnA(colA)
            if (students.isNotEmpty()) {
                return listOf(ImportedExcelSheet(fallbackName, students))
            }
        }
        return emptyList()
    }

    private fun parseXlsxEntries(entries: Map<String, ByteArray>): List<ImportedExcelSheet> {
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val rels = entries["xl/_rels/workbook.xml.rels"]?.let { parseWorkbookRels(it) } ?: emptyMap()
        val sheetsMeta = entries["xl/workbook.xml"]?.let { parseWorkbookSheets(it) } ?: emptyList()

        val result = mutableListOf<ImportedExcelSheet>()
        sheetsMeta.forEachIndexed { index, (sheetName, rId) ->
            val targetPath = rels[rId]?.let { raw ->
                val cleaned = raw.trimStart('/')
                if (cleaned.startsWith("xl/")) cleaned else "xl/$cleaned"
            } ?: "xl/worksheets/sheet${index + 1}.xml"

            val sheetBytes = entries[targetPath] ?: return@forEachIndexed
            val colA = parseWorksheetColumnA(sheetBytes, sharedStrings)
            val students = extractStudentsFromColumnA(colA)
            if (students.isNotEmpty()) {
                result.add(ImportedExcelSheet(sheetName = sheetName, studentNames = students))
            }
        }
        return result
    }

    internal fun extractStudentsFromColumnA(colA: List<String>): List<String> {
        if (colA.isEmpty()) return emptyList()
        val headerIdx = colA.indexOfFirst { cell ->
            val norm = cell.trim().lowercase(Locale.ROOT)
            norm in HEADER_KEYWORDS
        }
        if (headerIdx >= 0) {
            return colA.drop(headerIdx + 1)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
        // Secondary match if header contains keyword (e.g. "Nome do Aluno")
        val fuzzyIdx = colA.indexOfFirst { cell ->
            val norm = cell.trim().lowercase(Locale.ROOT)
            HEADER_KEYWORDS.any { kw -> norm == kw || norm.startsWith("$kw ") || norm.startsWith("$kw:") }
        }
        if (fuzzyIdx >= 0) {
            return colA.drop(fuzzyIdx + 1)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
        return emptyList()
    }

    private fun parseXmlDocument(bytes: ByteArray) =
        DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
        }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = parseXmlDocument(bytes)
        val siNodes = doc.getElementsByTagName("si")
        val strings = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val siElem = siNodes.item(i) as? Element ?: continue
            val tNodes = siElem.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent ?: "")
            }
            strings.add(sb.toString())
        }
        return strings
    }

    private fun parseWorkbookRels(bytes: ByteArray): Map<String, String> {
        val doc = parseXmlDocument(bytes)
        val nodes = doc.getElementsByTagName("Relationship")
        val map = mutableMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val id = el.getAttribute("Id")
            val target = el.getAttribute("Target")
            if (id.isNotBlank() && target.isNotBlank()) {
                map[id] = target
            }
        }
        return map
    }

    private fun parseWorkbookSheets(bytes: ByteArray): List<Pair<String, String>> {
        val doc = parseXmlDocument(bytes)
        val nodes = doc.getElementsByTagName("sheet")
        val list = mutableListOf<Pair<String, String>>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name").ifBlank { "Turma" }
            val rId = el.getAttribute("r:id")
            list.add(name to rId)
        }
        return list
    }

    private fun parseWorksheetColumnA(bytes: ByteArray, sharedStrings: List<String>): List<String> {
        val doc = parseXmlDocument(bytes)
        val rowNodes = doc.getElementsByTagName("row")
        val rowsMap = sortedMapOf<Int, String>()

        var sequentialRow = 0
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            sequentialRow++
            val rowIdx = rowEl.getAttribute("r").toIntOrNull() ?: sequentialRow
            val cNodes = rowEl.getElementsByTagName("c")
            for (j in 0 until cNodes.length) {
                val cEl = cNodes.item(j) as? Element ?: continue
                val ref = cEl.getAttribute("r")
                val isColA = if (ref.isNotBlank()) {
                    ref.takeWhile { it.isLetter() }.uppercase(Locale.ROOT) == "A"
                } else {
                    j == 0
                }
                if (!isColA) continue

                val cellType = cEl.getAttribute("t")
                val resolved = when (cellType) {
                    "s" -> {
                        val vText = cEl.getElementsByTagName("v").item(0)?.textContent?.trim()
                        vText?.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                    }
                    "inlineStr" -> {
                        val tNodes = cEl.getElementsByTagName("t")
                        val sb = StringBuilder()
                        for (k in 0 until tNodes.length) {
                            sb.append(tNodes.item(k).textContent ?: "")
                        }
                        sb.toString()
                    }
                    else -> {
                        cEl.getElementsByTagName("v").item(0)?.textContent ?: ""
                    }
                }
                if (resolved.isNotBlank()) {
                    rowsMap[rowIdx] = resolved.trim()
                }
            }
        }

        if (rowsMap.isEmpty()) return emptyList()
        val maxRow = rowsMap.lastKey()
        return (1..maxRow).map { rowsMap[it] ?: "" }
    }

    // =========================================================================
    // XLSX EXPORT
    // =========================================================================

    fun exportPeriodExcel(
        data: FullClassroomData,
        periodId: Long,
        outputFile: File,
    ): File {
        val period = data.school.periods.firstOrNull { it.id == periodId }
            ?: data.school.periods.first()
        val sheet = buildPeriodSheet(data, period.id)
        FileOutputStream(outputFile).use { fos ->
            writeWorkbook(listOf(sheet), fos)
        }
        return outputFile
    }

    fun exportConsolidatedExcel(
        data: FullClassroomData,
        outputFile: File,
    ): File {
        val periods = data.school.periods.sortedBy { it.periodIndex }
        val sheets = periods.map { period ->
            buildPeriodSheet(data, period.id)
        } + buildConsolidatedSheet(data)
        FileOutputStream(outputFile).use { fos ->
            writeWorkbook(sheets, fos)
        }
        return outputFile
    }

    private fun buildPeriodSheet(data: FullClassroomData, periodId: Long): ExcelSheet {
        val period = data.school.periods.first { it.id == periodId }
        val meta = data.periodMetas.firstOrNull { it.schoolPeriodId == periodId }
        val periodDays = data.lessonDays.filter { it.schoolPeriodId == periodId }.sortedBy { it.dateIso }
        val periodEvals = data.evaluations.filter { it.schoolPeriodId == periodId }.sortedBy { it.createdOrder }

        val attendanceMap = data.attendances.associate { (it.lessonDayId to it.studentId) to it.status }
        val scoreMap = data.scores.associate { (it.evaluationId to it.studentId) to it.score }
        val summaryMap = data.summaries.associateBy { it.schoolPeriodId to it.studentId }

        val todayIso = DateUtils.today().toIso()
        val rows = mutableListOf<List<ExcelCell>>()

        // Metadata header rows (all bordered!)
        rows.add(
            listOf(
                textCell("Escola: ${data.school.school.name}", ExcelCellStyle.TITLE),
                textCell("Professor(a): ${data.teacherName.ifBlank { "Professor(a)" }}", ExcelCellStyle.TITLE),
                textCell("Matéria: ${data.classroom.subject.ifBlank { "-" }}", ExcelCellStyle.TITLE),
            )
        )
        rows.add(
            listOf(
                textCell("Turma: ${data.classroom.name}", ExcelCellStyle.TITLE),
                textCell("Período: ${period.name} (${period.startDate} - ${period.endDate})", ExcelCellStyle.TITLE),
                textCell(
                    "Aulas previstas: ${meta?.plannedClasses ?: (periodDays.size * 2)} | Aulas dadas: ${meta?.givenClasses ?: 0}",
                    ExcelCellStyle.TITLE,
                ),
            )
        )
        rows.add(listOf(textCell("", ExcelCellStyle.NORMAL)))

        // Table Header: Aluno | dd/MM ... | Total Faltas | Eval1 ... | Média | Recuperação | Média Final
        val headerRow = mutableListOf<ExcelCell>()
        headerRow.add(textCell("Aluno", ExcelCellStyle.HEADER))
        for (day in periodDays) {
            val label = DateUtils.isoToDayMonth(day.dateIso)
            val style = when {
                day.isNoClass -> ExcelCellStyle.NO_CLASS
                day.dateIso <= todayIso -> ExcelCellStyle.PAST_HEADER
                else -> ExcelCellStyle.HEADER
            }
            headerRow.add(textCell(label, style))
        }
        headerRow.add(textCell("Faltas", ExcelCellStyle.HEADER))
        for (eval in periodEvals) {
            headerRow.add(textCell("${eval.name} (${DateUtils.formatGrade(eval.maxValue)})", ExcelCellStyle.HEADER))
        }
        headerRow.add(textCell("Média", ExcelCellStyle.HEADER))
        headerRow.add(textCell("Rec.", ExcelCellStyle.HEADER))
        headerRow.add(textCell("M. Final", ExcelCellStyle.HEADER))
        rows.add(headerRow)

        // Student rows
        val passingGrade = data.school.school.passingGrade
        val calcMethod = data.school.gradeCalcEnum

        for (student in data.students) {
            val row = mutableListOf<ExcelCell>()
            val nameStyle = if (student.isStruckThrough) ExcelCellStyle.STRUCK_TEXT else ExcelCellStyle.NORMAL
            val nameDisplay = if (student.isStruckThrough) "[Tachado] ${student.name}" else student.name
            row.add(textCell(nameDisplay, nameStyle))

            for (day in periodDays) {
                if (day.isNoClass) {
                    row.add(textCell("S/A", ExcelCellStyle.NO_CLASS))
                } else {
                    val status = attendanceMap[day.id to student.id] ?: AttendanceStatus.PRESENT.code
                    val style = if (status == AttendanceStatus.ABSENT.code) ExcelCellStyle.ABSENT_RED else ExcelCellStyle.CENTER
                    row.add(textCell(status, style))
                }
            }

            val totalAbsences = DiaryCalculator.calculateStudentPeriodAbsences(student.id, periodDays, attendanceMap)
            row.add(numCell(totalAbsences.toDouble(), ExcelCellStyle.INTEGER))

            for (eval in periodEvals) {
                val score = scoreMap[eval.id to student.id] ?: 0.0
                row.add(numCell(score, ExcelCellStyle.GRADE))
            }

            val avg = DiaryCalculator.calculateStudentPeriodAverage(student.id, periodEvals, scoreMap, calcMethod)
            val summary = summaryMap[periodId to student.id]
            val finalGrade = DiaryCalculator.calculateStudentPeriodFinal(avg, passingGrade, summary)

            row.add(numCell(avg, ExcelCellStyle.GRADE))
            if (avg >= passingGrade) {
                row.add(textCell("-", ExcelCellStyle.CENTER))
            } else {
                val rec = summary?.recoveryScore
                if (rec != null) row.add(numCell(rec, ExcelCellStyle.GRADE))
                else row.add(textCell("-", ExcelCellStyle.CENTER))
            }
            row.add(numCell(finalGrade, ExcelCellStyle.GRADE))
            rows.add(row)
        }

        // Lesson Contents Section (only day/month dates!)
        rows.add(listOf(textCell("", ExcelCellStyle.NORMAL)))
        rows.add(
            listOf(
                textCell("Conteúdos do Período", ExcelCellStyle.TITLE),
                textCell("", ExcelCellStyle.TITLE),
            )
        )
        rows.add(
            listOf(
                textCell("Data", ExcelCellStyle.HEADER),
                textCell("Conteúdo da Aula", ExcelCellStyle.HEADER),
            )
        )
        for (day in periodDays) {
            val dm = DateUtils.isoToDayMonth(day.dateIso)
            val contentText = day.content.ifBlank { if (day.isNoClass) "Sem aula" else "" }
            val dateStyle = if (day.isNoClass) ExcelCellStyle.NO_CLASS else ExcelCellStyle.CENTER
            val contentStyle = if (day.isNoClass) ExcelCellStyle.NO_CLASS else ExcelCellStyle.NORMAL
            rows.add(
                listOf(
                    textCell(dm, dateStyle),
                    textCell(contentText, contentStyle),
                )
            )
        }

        if (data.classroom.classNotes.isNotBlank()) {
            rows.add(listOf(textCell("", ExcelCellStyle.NORMAL)))
            rows.add(
                listOf(
                    textCell("Anotações da turma", ExcelCellStyle.HEADER),
                    textCell(data.classroom.classNotes, ExcelCellStyle.NORMAL),
                )
            )
        }

        return ExcelSheet(name = period.name, rows = rows)
    }

    private fun buildConsolidatedSheet(data: FullClassroomData): ExcelSheet {
        val report = DiaryCalculator.buildConsolidatedReport(data)
        val rows = mutableListOf<List<ExcelCell>>()

        rows.add(
            listOf(
                textCell("Consolidado - ${data.classroom.name}", ExcelCellStyle.TITLE),
                textCell("Escola: ${data.school.school.name}", ExcelCellStyle.TITLE),
                textCell("Professor(a): ${data.teacherName.ifBlank { "Professor(a)" }}", ExcelCellStyle.TITLE),
            )
        )
        rows.add(
            listOf(
                textCell("Matéria: ${data.classroom.subject.ifBlank { "-" }}", ExcelCellStyle.TITLE),
                textCell("Total necessário: ${DateUtils.formatGrade(report.requiredTotalPoints)}", ExcelCellStyle.TITLE),
                textCell(
                    "Alunos ativos: ${report.activeStudentCount} | AP: ${String.format(Locale.US, "%.1f%%", report.approvedPercentage)} | REP: ${String.format(Locale.US, "%.1f%%", report.failedPercentage)}",
                    ExcelCellStyle.TITLE,
                ),
            )
        )
        rows.add(listOf(textCell("", ExcelCellStyle.NORMAL)))

        val header = mutableListOf<ExcelCell>()
        header.add(textCell("Aluno", ExcelCellStyle.HEADER))
        for (p in report.periods) {
            header.add(textCell("${p.name} (Nota)", ExcelCellStyle.HEADER))
            header.add(textCell("${p.name} (Faltas)", ExcelCellStyle.HEADER))
        }
        header.add(textCell("Soma Notas", ExcelCellStyle.HEADER))
        header.add(textCell("Falta p/ Aprovar", ExcelCellStyle.HEADER))
        header.add(textCell("Situação", ExcelCellStyle.HEADER))
        rows.add(header)

        for (r in report.rows) {
            val row = mutableListOf<ExcelCell>()
            val nameStyle = if (r.student.isStruckThrough) ExcelCellStyle.STRUCK_TEXT else ExcelCellStyle.NORMAL
            val nameDisplay = if (r.student.isStruckThrough) "[Tachado] ${r.student.name}" else r.student.name
            row.add(textCell(nameDisplay, nameStyle))

            r.periodGrades.indices.forEach { idx ->
                row.add(numCell(r.periodGrades[idx], ExcelCellStyle.GRADE))
                row.add(numCell(r.periodAbsences[idx].toDouble(), ExcelCellStyle.INTEGER))
            }
            row.add(numCell(r.totalGrade, ExcelCellStyle.GRADE))
            row.add(numCell(r.missingPoints, ExcelCellStyle.GRADE))
            row.add(
                textCell(
                    if (r.isApproved) "AP" else "REP",
                    if (r.isApproved) ExcelCellStyle.AP_BLUE else ExcelCellStyle.REP_RED,
                )
            )
            rows.add(row)
        }

        return ExcelSheet(name = "Consolidado", rows = rows)
    }

    private fun textCell(value: String, style: ExcelCellStyle = ExcelCellStyle.NORMAL) =
        ExcelCell(ExcelCellValue.Text(value), style)

    private fun numCell(value: Double, style: ExcelCellStyle = ExcelCellStyle.GRADE) =
        ExcelCell(ExcelCellValue.Number(value), style)

    fun writeWorkbook(sheets: List<ExcelSheet>, outputStream: OutputStream) {
        val sanitizedSheets = makeUniqueSheetNames(sheets)
        val sharedStringsList = mutableListOf<String>()
        val sharedStringsMap = LinkedHashMap<String, Int>()

        fun internString(text: String): Int {
            return sharedStringsMap.getOrPut(text) {
                val idx = sharedStringsList.size
                sharedStringsList.add(text)
                idx
            }
        }

        // Pre-intern all text cells so sharedStrings.xml is complete
        for (sheet in sanitizedSheets) {
            for (row in sheet.rows) {
                for (cell in row) {
                    if (cell.value is ExcelCellValue.Text) {
                        internString(cell.value.value)
                    }
                }
            }
        }

        ZipOutputStream(outputStream).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", buildContentTypesXml(sanitizedSheets.size))
            writeZipEntry(zos, "_rels/.rels", buildRootRelsXml())
            writeZipEntry(zos, "xl/workbook.xml", buildWorkbookXml(sanitizedSheets.map { it.name }))
            writeZipEntry(zos, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sanitizedSheets.size))
            writeZipEntry(zos, "xl/styles.xml", buildStylesXml())
            writeZipEntry(zos, "xl/sharedStrings.xml", buildSharedStringsXml(sharedStringsList))

            sanitizedSheets.forEachIndexed { idx, sheet ->
                val xml = buildSheetXml(sheet, sharedStringsMap)
                writeZipEntry(zos, "xl/worksheets/sheet${idx + 1}.xml", xml)
            }
        }
    }

    private fun makeUniqueSheetNames(sheets: List<ExcelSheet>): List<ExcelSheet> {
        val used = mutableSetOf<String>()
        return sheets.mapIndexed { idx, sheet ->
            val cleaned = sheet.name
                .replace(Regex("[\\\\/?*\\[\\]:]"), " ")
                .trim()
                .ifEmpty { "Aba ${idx + 1}" }
                .take(31)
            var candidate = cleaned
            var suffix = 2
            while (!used.add(candidate.lowercase(Locale.ROOT))) {
                val tag = " ($suffix)"
                candidate = cleaned.take(31 - tag.length) + tag
                suffix++
            }
            sheet.copy(name = candidate)
        }
    }

    private fun writeZipEntry(zos: ZipOutputStream, path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        append("""<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""")
        append("</Types>")
    }

    private fun buildRootRelsXml(): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""")
        append("</Relationships>")
    }

    private fun buildWorkbookXml(sheetNames: List<String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheetNames.forEachIndexed { index, name ->
            append("""<sheet name="${escapeXml(name)}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        append("</sheets>")
        append("</workbook>")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""<Relationship Id="rId${sheetCount + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>""")
        append("</Relationships>")
    }

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="7">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF1E3A5F"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF1565C0"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFC62828"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFB91C1C"/><name val="Calibri"/></font>
    <font><i/><strike/><sz val="11"/><color rgb="FF6B7280"/><name val="Calibri"/></font>
  </fonts>
  <fills count="5">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE8EEF5"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFEE2E2"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE5E7EB"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FF64748B"/></left>
      <right style="thin"><color rgb="FF64748B"/></right>
      <top style="thin"><color rgb="FF64748B"/></top>
      <bottom style="thin"><color rgb="FF64748B"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="12">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
    <xf numFmtId="2" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="1" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="5" fillId="3" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="1" fillId="4" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="4" fillId="0" borderId="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="5" fillId="0" borderId="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="6" fillId="0" borderId="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
  </cellXfs>
</styleSheet>"""

    private fun buildSharedStringsXml(strings: List<String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${strings.size}" uniqueCount="${strings.size}">""")
        for (s in strings) {
            append("""<si><t xml:space="preserve">${escapeXml(s)}</t></si>""")
        }
        append("</sst>")
    }

    private fun buildSheetXml(sheet: ExcelSheet, sharedStringsMap: Map<String, Int>): String = buildString {
        val maxCols = sheet.rows.maxOfOrNull { it.size } ?: 1
        // Compute tightest column width per column from cell content
        val colMaxChars = IntArray(maxCols) { 3 }
        for (row in sheet.rows) {
            // Skip metadata banner rows (rows 0..1) when sizing narrow attendance columns 2+ unless needed
            row.forEachIndexed { colIdx, cell ->
                val w = cell.displayWidth()
                if (w > colMaxChars[colIdx]) {
                    colMaxChars[colIdx] = w
                }
            }
        }

        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("<cols>")
        for (colIdx in 0 until maxCols) {
            val width = min(60.0, max(4.5, colMaxChars[colIdx] + 2.2))
            val colOneBased = colIdx + 1
            append(
                String.format(
                    Locale.US,
                    """<col min="%d" max="%d" width="%.2f" customWidth="1" bestFit="1"/>""",
                    colOneBased,
                    colOneBased,
                    width,
                )
            )
        }
        append("</cols>")
        append("<sheetData>")
        sheet.rows.forEachIndexed { rowIdx, row ->
            val rOneBased = rowIdx + 1
            append("""<row r="$rOneBased">""")
            for (colIdx in 0 until maxCols) {
                val cell = row.getOrNull(colIdx)
                val ref = "${columnLetter(colIdx)}$rOneBased"
                if (cell == null) {
                    // Empty bordered cell so all grid cells have borders
                    append("""<c r="$ref" s="${ExcelCellStyle.NORMAL.xfIndex}"/>""")
                } else {
                    when (val v = cell.value) {
                        is ExcelCellValue.Text -> {
                            val sIdx = sharedStringsMap[v.value] ?: 0
                            append("""<c r="$ref" t="s" s="${cell.style.xfIndex}"><v>$sIdx</v></c>""")
                        }
                        is ExcelCellValue.Number -> {
                            val formattedNum = if (cell.style == ExcelCellStyle.INTEGER) {
                                v.value.toInt().toString()
                            } else {
                                String.format(Locale.US, "%.2f", v.value)
                            }
                            append("""<c r="$ref" s="${cell.style.xfIndex}"><v>$formattedNum</v></c>""")
                        }
                    }
                }
            }
            append("</row>")
        }
        append("</sheetData>")
        append("</worksheet>")
    }

    private fun columnLetter(zeroBasedIndex: Int): String {
        var idx = zeroBasedIndex
        val sb = StringBuilder()
        while (idx >= 0) {
            val rem = idx % 26
            sb.insert(0, ('A' + rem))
            idx = (idx / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    // Strip invalid XML 1.0 control characters
                    if (ch.code == 0x9 || ch.code == 0xA || ch.code == 0xD || ch.code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
