package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ClassroomEntity
import com.example.data.local.SchoolEntity
import com.example.data.local.SchoolPeriodEntity
import com.example.data.local.TeacherProfileEntity
import com.example.data.model.GradeCalcMethod
import com.example.data.model.PeriodType
import com.example.data.repository.ClassroomDraft
import com.example.data.repository.DiarioRepository
import com.example.data.repository.SchoolWithPeriods
import com.example.export.ExcelHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeUiState(
    val teacherName: String = "",
    val schools: List<SchoolWithPeriods> = emptyList(),
    val activeSchool: SchoolWithPeriods? = null,
    val classrooms: List<ClassroomEntity> = emptyList(),
    val isReady: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    val repository = DiarioRepository(db)

    private val _importDrafts = MutableStateFlow<List<ClassroomDraft>>(emptyList())
    val importDrafts: StateFlow<List<ClassroomDraft>> = _importDrafts.asStateFlow()

    private val _importError = MutableStateFlow<String?>(null)
    val importError: StateFlow<String?> = _importError.asStateFlow()

    private val _isParsingExcel = MutableStateFlow(false)
    val isParsingExcel: StateFlow<Boolean> = _isParsingExcel.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultSchoolExists()
        }
    }

    private val schoolsWithPeriodsFlow = repository.observeAllSchools().flatMapLatest { schools ->
        if (schools.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(
                schools.map { school ->
                    repository.observeSchoolPeriods(school.id)
                }
            ) { periodsArray ->
                schools.mapIndexed { idx, school ->
                    SchoolWithPeriods(school, periodsArray[idx].sortedBy { it.periodIndex })
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeClassroomsFlow = repository.observeTeacherProfile().flatMapLatest { profile ->
        val activeId = profile?.activeSchoolId ?: 0L
        if (activeId == 0L) flowOf(emptyList())
        else repository.observeClassroomsForSchool(activeId)
    }

    val homeState: StateFlow<HomeUiState> = combine(
        repository.observeTeacherProfile(),
        schoolsWithPeriodsFlow,
        activeClassroomsFlow,
    ) { profile, schools, classrooms ->
        val activeSchool = schools.firstOrNull { it.school.id == profile?.activeSchoolId }
            ?: schools.firstOrNull()
        HomeUiState(
            teacherName = profile?.teacherName ?: "",
            schools = schools,
            activeSchool = activeSchool,
            classrooms = classrooms,
            isReady = schools.isNotEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(),
    )

    fun selectActiveSchool(schoolId: Long) {
        viewModelScope.launch {
            repository.setActiveSchool(schoolId)
        }
    }

    fun saveTeacherAndSchool(
        teacherName: String,
        schoolId: Long,
        schoolName: String,
        subjects: List<String>,
        periodType: PeriodType,
        passingGrade: Double,
        gradeCalcMethod: GradeCalcMethod,
        periodInputs: List<Pair<String, String>>,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            repository.saveTeacherName(teacherName)
            repository.updateSchoolAndSyncClasses(
                schoolId = schoolId,
                name = schoolName,
                subjects = subjects,
                periodType = periodType,
                passingGrade = passingGrade,
                gradeCalcMethod = gradeCalcMethod,
                periodInputs = periodInputs,
            )
            onComplete()
        }
    }

    fun addNewSchool(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val existingCount = homeState.value.schools.size + 1
            val newId = repository.createNewSchool(
                name = "Escola $existingCount",
                subjects = listOf("Matemática"),
                periodType = PeriodType.TRIMESTRE,
                passingGrade = 6.0,
                gradeCalcMethod = GradeCalcMethod.AVERAGE,
                periodDates = emptyList(),
            )
            repository.setActiveSchool(newId)
            onCreated(newId)
        }
    }

    fun deleteSchool(schoolId: Long) {
        viewModelScope.launch {
            repository.deleteSchool(schoolId)
        }
    }

    fun parseExcelFile(uri: Uri) {
        viewModelScope.launch {
            _isParsingExcel.value = true
            _importError.value = null
            try {
                val parsed = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        ExcelHelper.parseStudentSheets(stream)
                    } ?: emptyList()
                }
                if (parsed.isEmpty()) {
                    _importError.value =
                        "Nenhum aluno encontrado na coluna A abaixo de \"Nome\", \"Aluno\" ou \"Estudante\"."
                    _importDrafts.value = emptyList()
                } else {
                    val defaultSubject = homeState.value.activeSchool?.subjects?.firstOrNull() ?: ""
                    _importDrafts.value = parsed.map { sheet ->
                        ClassroomDraft(
                            name = sheet.sheetName,
                            studentNames = sheet.studentNames,
                            subject = defaultSubject,
                            weekdays = setOf(1, 3), // Seg, Qua default editable
                        )
                    }
                }
            } catch (e: Exception) {
                _importError.value = "Erro ao ler a planilha: ${e.localizedMessage ?: "formato inválido"}"
                _importDrafts.value = emptyList()
            } finally {
                _isParsingExcel.value = false
            }
        }
    }

    fun updateDraftSubject(index: Int, subject: String) {
        val current = _importDrafts.value.toMutableList()
        if (index in current.indices) {
            current[index] = current[index].copy(subject = subject)
            _importDrafts.value = current
        }
    }

    fun toggleDraftWeekday(index: Int, day: Int) {
        val current = _importDrafts.value.toMutableList()
        if (index in current.indices) {
            val days = current[index].weekdays.toMutableSet()
            if (day in days) days.remove(day) else days.add(day)
            current[index] = current[index].copy(weekdays = days)
            _importDrafts.value = current
        }
    }

    fun clearImportDrafts() {
        _importDrafts.value = emptyList()
        _importError.value = null
    }

    fun confirmCreateClassrooms(onDone: () -> Unit) {
        val schoolId = homeState.value.activeSchool?.school?.id ?: return
        val drafts = _importDrafts.value
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            repository.createClassroomsFromDrafts(schoolId, drafts)
            _importDrafts.value = emptyList()
            _importError.value = null
            onDone()
        }
    }

    fun deleteClassroom(classroomId: Long) {
        viewModelScope.launch {
            repository.deleteClassroom(classroomId)
        }
    }
}
