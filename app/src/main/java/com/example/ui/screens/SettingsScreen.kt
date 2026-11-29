package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.GradeCalcMethod
import com.example.data.model.PeriodType
import com.example.data.repository.DiarioRepository
import com.example.data.repository.SchoolWithPeriods
import com.example.ui.components.DateInputWithPicker
import com.example.ui.viewmodel.HomeUiState
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    homeState: HomeUiState,
    onSelectSchoolProfile: (Long) -> Unit,
    onAddNewSchool: ((Long) -> Unit) -> Unit,
    onDeleteSchool: (Long) -> Unit,
    onSave: (
        teacherName: String,
        schoolId: Long,
        schoolName: String,
        subjects: List<String>,
        periodType: PeriodType,
        passingGrade: Double,
        gradeCalcMethod: GradeCalcMethod,
        periodInputs: List<Pair<String, String>>,
    ) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val activeSchool: SchoolWithPeriods? = homeState.activeSchool ?: homeState.schools.firstOrNull()

    var teacherName by remember(homeState.teacherName) { mutableStateOf(homeState.teacherName) }
    var schoolName by remember(activeSchool?.school?.id) {
        mutableStateOf(activeSchool?.school?.name ?: "")
    }
    val subjects = remember(activeSchool?.school?.id) {
        mutableStateListOf<String>().apply {
            addAll(activeSchool?.subjects.orEmpty())
        }
    }
    var newSubjectInput by remember { mutableStateOf("") }

    var periodType by remember(activeSchool?.school?.id) {
        mutableStateOf(activeSchool?.periodTypeEnum ?: PeriodType.TRIMESTRE)
    }

    val periodDates = remember(activeSchool?.school?.id) {
        mutableStateListOf<Pair<String, String>>().apply {
            val existing = activeSchool?.periods.orEmpty()
            val defaults = DiarioRepository.defaultPeriodsFor(0L, periodType, DateUtils.currentYear())
            for (i in 0 until 4) {
                val p = existing.getOrNull(i)
                val d = defaults.getOrNull(i)
                add(
                    (p?.startDate ?: d?.startDate ?: "02/02/${DateUtils.currentYear()}") to
                        (p?.endDate ?: d?.endDate ?: "15/12/${DateUtils.currentYear()}")
                )
            }
        }
    }

    // Ensure periodDates matches periodType defaults cleanly when switching periodType
    LaunchedEffect(periodType) {
        val defaults = DiarioRepository.defaultPeriodsFor(0L, periodType, DateUtils.currentYear())
        if (activeSchool?.periodTypeEnum != periodType) {
            for (i in defaults.indices) {
                periodDates[i] = defaults[i].startDate to defaults[i].endDate
            }
        }
    }

    var passingGradeText by remember(activeSchool?.school?.id) {
        mutableStateOf(
            activeSchool?.school?.passingGrade?.let { DateUtils.formatGrade(it) } ?: "6,00"
        )
    }
    var gradeCalcMethod by remember(activeSchool?.school?.id) {
        mutableStateOf(activeSchool?.gradeCalcEnum ?: GradeCalcMethod.AVERAGE)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Configurações", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. Teacher Profile
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Dados do Professor", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = teacherName,
                            onValueChange = { teacherName = it },
                            label = { Text("Seu nome") },
                            placeholder = { Text("Ex.: Prof. Maria Silva") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_name_input"),
                        )
                    }
                }

                // 2. School Profiles Manager
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Escolas cadastradas", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(
                                onClick = {
                                    onAddNewSchool { newId ->
                                        onSelectSchoolProfile(newId)
                                    }
                                },
                                modifier = Modifier.testTag("add_school_button"),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Adicionar escola")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            homeState.schools.forEach { s ->
                                FilterChip(
                                    selected = s.school.id == activeSchool?.school?.id,
                                    onClick = { onSelectSchoolProfile(s.school.id) },
                                    label = { Text(s.school.name) },
                                )
                            }
                        }
                    }
                }

                // 3. Active School Details
                if (activeSchool != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Configuração da Escola",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                if (homeState.schools.size > 1) {
                                    IconButton(onClick = { onDeleteSchool(activeSchool.school.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Excluir escola",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = schoolName,
                                onValueChange = { schoolName = it },
                                label = { Text("Nome da escola") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("school_name_input"),
                            )

                            // Subjects
                            Text("Matérias que leciona", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = newSubjectInput,
                                    onValueChange = { newSubjectInput = it },
                                    label = { Text("Nova matéria") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("subject_input"),
                                )
                                Button(
                                    onClick = {
                                        val trimmed = newSubjectInput.trim()
                                        if (trimmed.isNotEmpty() && !subjects.contains(trimmed)) {
                                            subjects.add(trimmed)
                                            newSubjectInput = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("add_subject_button"),
                                ) {
                                    Text("Adicionar")
                                }
                            }
                            if (subjects.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    subjects.forEach { subj ->
                                        InputChip(
                                            selected = true,
                                            onClick = { subjects.remove(subj) },
                                            label = { Text(subj) },
                                            trailingIcon = {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Remover $subj",
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                        )
                                    }
                                }
                            }

                            // Period Type
                            Text("Período das aulas", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PeriodType.entries.forEach { type ->
                                    FilterChip(
                                        selected = periodType == type,
                                        onClick = { periodType = type },
                                        label = { Text("${type.label} (${type.count})") },
                                        modifier = Modifier.testTag("period_type_${type.name.lowercase()}"),
                                    )
                                }
                            }

                            // Always-visible period date boxes (4, 3, or 2)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                for (i in 0 until periodType.count) {
                                    val pair = periodDates[i]
                                    OutlinedCard(
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "${i + 1}º ${periodType.unitName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                DateInputWithPicker(
                                                    label = "Início",
                                                    value = pair.first,
                                                    onValueChange = { newStart ->
                                                        periodDates[i] = newStart to periodDates[i].second
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    testTag = "period_${i + 1}_start",
                                                )
                                                DateInputWithPicker(
                                                    label = "Fim",
                                                    value = pair.second,
                                                    onValueChange = { newEnd ->
                                                        periodDates[i] = periodDates[i].first to newEnd
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    testTag = "period_${i + 1}_end",
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Passing Grade & Calculation Method
                            OutlinedTextField(
                                value = passingGradeText,
                                onValueChange = { passingGradeText = it },
                                label = { Text("Nota mínima para aprovação (por período)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("passing_grade_input"),
                            )

                            Text("Método de cálculo das notas", style = MaterialTheme.typography.titleSmall)
                            Column {
                                GradeCalcMethod.entries.forEach { method ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        RadioButton(
                                            selected = gradeCalcMethod == method,
                                            onClick = { gradeCalcMethod = method },
                                        )
                                        Text(
                                            text = method.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Button(
                    onClick = {
                        if (activeSchool == null) return@Button
                        val parsedGrade = DateUtils.parseGrade(passingGradeText)
                        if (parsedGrade == null || parsedGrade < 0.0) {
                            validationError = "Informe uma nota mínima válida."
                            return@Button
                        }
                        val activeDates = periodDates.take(periodType.count)
                        for (idx in activeDates.indices) {
                            val s = DateUtils.parseBr(activeDates[idx].first)
                            val e = DateUtils.parseBr(activeDates[idx].second)
                            if (s == null || e == null || e < s) {
                                validationError =
                                    "Verifique as datas do ${idx + 1}º ${periodType.unitName} no formato dd/mm/aaaa."
                                return@Button
                            }
                        }
                        validationError = null
                        val finalSubjects = subjects.toList().ifEmpty {
                            val extra = newSubjectInput.trim()
                            if (extra.isNotEmpty()) listOf(extra) else emptyList()
                        }
                        onSave(
                            teacherName,
                            activeSchool.school.id,
                            schoolName,
                            finalSubjects,
                            periodType,
                            parsedGrade,
                            gradeCalcMethod,
                            activeDates,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_settings_button"),
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Salvar configurações")
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
