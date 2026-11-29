package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.LessonDayEntity
import com.example.data.local.StudentEntity
import com.example.data.repository.DiarioRepository
import com.example.data.repository.FullClassroomData
import com.example.export.ExcelHelper
import com.example.export.ExportedFile
import com.example.export.PdfExporter
import com.example.export.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class DiarySubTab(val label: String) {
    CHAMADA("Chamada"),
    NOTAS("Notas"),
    CONTEUDO("Conteúdo"),
}

class DiaryViewModel(
    application: Application,
    private val classroomId: Long,
) : AndroidViewModel(application) {

    private val repository = DiarioRepository(AppDatabase.getInstance(application))

    val classroomData: StateFlow<FullClassroomData?> =
        repository.observeClassroomBundle(classroomId).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null,
        )

    private val _selectedPeriodIndex = MutableStateFlow(0)
    val selectedPeriodIndex: StateFlow<Int> = _selectedPeriodIndex.asStateFlow()

    private val _isConsolidatedMode = MutableStateFlow(false)
    val isConsolidatedMode: StateFlow<Boolean> = _isConsolidatedMode.asStateFlow()

    private val _selectedSubTab = MutableStateFlow(DiarySubTab.CHAMADA)
    val selectedSubTab: StateFlow<DiarySubTab> = _selectedSubTab.asStateFlow()

    private val _exportedFile = MutableStateFlow<ExportedFile?>(null)
    val exportedFile: StateFlow<ExportedFile?> = _exportedFile.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportError = MutableStateFlow<String?>(null)
    val exportError: StateFlow<String?> = _exportError.asStateFlow()

    fun selectPeriod(index: Int) {
        _isConsolidatedMode.value = false
        _selectedPeriodIndex.value = index
    }

    fun openConsolidated() {
        _isConsolidatedMode.value = true
    }

    fun closeConsolidated() {
        _isConsolidatedMode.value = false
    }

    fun selectSubTab(tab: DiarySubTab) {
        _selectedSubTab.value = tab
    }

    fun updateSubject(subject: String) {
        viewModelScope.launch {
            repository.updateClassroomSubject(classroomId, subject)
        }
    }

    fun updateWeekdays(weekdays: Set<Int>) {
        viewModelScope.launch {
            repository.updateClassroomWeekdays(classroomId, weekdays)
        }
    }

    fun updatePeriodCounts(schoolPeriodId: Long, planned: Int, given: Int) {
        viewModelScope.launch {
            repository.updatePeriodCounts(classroomId, schoolPeriodId, planned, given)
        }
    }

    fun addStudentManually(name: String) {
        viewModelScope.launch {
            repository.addStudentManually(classroomId, name)
        }
    }

    fun toggleStudentStrikethrough(student: StudentEntity) {
        viewModelScope.launch {
            repository.toggleStudentStrikethrough(student)
        }
    }

    fun cycleAttendance(lessonDayId: Long, studentId: Long) {
        viewModelScope.launch {
            repository.cycleAttendance(lessonDayId, studentId)
        }
    }

    fun toggleNoClassDay(lessonDay: LessonDayEntity) {
        viewModelScope.launch {
            repository.toggleNoClassDay(lessonDay)
        }
    }

    fun updateLessonContent(lessonDay: LessonDayEntity, content: String) {
        viewModelScope.launch {
            repository.updateLessonContent(lessonDay, content)
        }
    }

    fun updateClassNotes(notes: String) {
        viewModelScope.launch {
            repository.updateClassNotes(classroomId, notes)
        }
    }

    fun createEvaluation(schoolPeriodId: Long, name: String, maxValue: Double) {
        viewModelScope.launch {
            repository.createEvaluation(classroomId, schoolPeriodId, name, maxValue)
        }
    }

    fun deleteEvaluation(evaluationId: Long) {
        viewModelScope.launch {
            repository.deleteEvaluation(evaluationId)
        }
    }

    fun saveStudentScore(evaluationId: Long, studentId: Long, score: Double) {
        viewModelScope.launch {
            repository.saveStudentScore(evaluationId, studentId, score)
        }
    }

    fun saveRecoveryAndFinal(
        schoolPeriodId: Long,
        studentId: Long,
        recoveryScore: Double?,
        manualFinalScore: Double?,
    ) {
        viewModelScope.launch {
            repository.saveRecoveryAndFinal(
                classroomId = classroomId,
                schoolPeriodId = schoolPeriodId,
                studentId = studentId,
                recoveryScore = recoveryScore,
                manualFinalScore = manualFinalScore,
            )
        }
    }

    fun exportPeriodPdf(context: Context, periodId: Long) {
        val data = classroomData.value ?: return
        val period = data.school.periods.firstOrNull { it.id == periodId } ?: return
        runExport(context) {
            val safeName = sanitizeFileName("Diario_${data.classroom.name}_${period.name}.pdf")
            val file = File(ShareHelper.getExportsDir(context), safeName)
            PdfExporter.exportPeriodPdf(data, periodId, file)
            ShareHelper.buildExportedFile(
                context = context,
                file = file,
                mimeType = ShareHelper.MIME_PDF,
                title = "Diário ${data.classroom.name} - ${period.name}",
            )
        }
    }

    fun exportPeriodExcel(context: Context, periodId: Long) {
        val data = classroomData.value ?: return
        val period = data.school.periods.firstOrNull { it.id == periodId } ?: return
        runExport(context) {
            val safeName = sanitizeFileName("Diario_${data.classroom.name}_${period.name}.xlsx")
            val file = File(ShareHelper.getExportsDir(context), safeName)
            ExcelHelper.exportPeriodExcel(data, periodId, file)
            ShareHelper.buildExportedFile(
                context = context,
                file = file,
                mimeType = ShareHelper.MIME_XLSX,
                title = "Planilha ${data.classroom.name} - ${period.name}",
            )
        }
    }

    fun exportConsolidatedPdf(context: Context) {
        val data = classroomData.value ?: return
        runExport(context) {
            val safeName = sanitizeFileName("Consolidado_${data.classroom.name}.pdf")
            val file = File(ShareHelper.getExportsDir(context), safeName)
            PdfExporter.exportConsolidatedPdf(data, file)
            ShareHelper.buildExportedFile(
                context = context,
                file = file,
                mimeType = ShareHelper.MIME_PDF,
                title = "Diário Consolidado - ${data.classroom.name}",
            )
        }
    }

    fun exportConsolidatedExcel(context: Context) {
        val data = classroomData.value ?: return
        runExport(context) {
            val safeName = sanitizeFileName("Consolidado_${data.classroom.name}.xlsx")
            val file = File(ShareHelper.getExportsDir(context), safeName)
            ExcelHelper.exportConsolidatedExcel(data, file)
            ShareHelper.buildExportedFile(
                context = context,
                file = file,
                mimeType = ShareHelper.MIME_XLSX,
                title = "Planilha Consolidada - ${data.classroom.name}",
            )
        }
    }

    private fun runExport(context: Context, block: () -> ExportedFile) {
        viewModelScope.launch {
            _isExporting.value = true
            _exportError.value = null
            try {
                val result = withContext(Dispatchers.IO) { block() }
                _exportedFile.value = result
            } catch (e: Exception) {
                _exportError.value = "Erro ao gerar arquivo: ${e.localizedMessage ?: "tente novamente"}"
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun clearExportedFile() {
        _exportedFile.value = null
        _exportError.value = null
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
}
