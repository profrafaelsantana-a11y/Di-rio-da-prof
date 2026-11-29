package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ExportShareDialog
import com.example.ui.components.WeekdaySelectorRow
import com.example.ui.viewmodel.DiarySubTab
import com.example.ui.viewmodel.DiaryViewModel
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(
    viewModel: DiaryViewModel,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val data by viewModel.classroomData.collectAsStateWithLifecycle()
    val selectedPeriodIdx by viewModel.selectedPeriodIndex.collectAsStateWithLifecycle()
    val isConsolidated by viewModel.isConsolidatedMode.collectAsStateWithLifecycle()
    val selectedSubTab by viewModel.selectedSubTab.collectAsStateWithLifecycle()
    val exportedFile by viewModel.exportedFile.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val exportError by viewModel.exportError.collectAsStateWithLifecycle()

    var showAddStudentDialog by remember { mutableStateOf(false) }
    var showWeekdaysDialog by remember { mutableStateOf(false) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }

    if (isConsolidated) {
        BackHandler { viewModel.closeConsolidated() }
    }

    val bundle = data
    if (bundle == null) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val periods = bundle.school.periods.sortedBy { it.periodIndex }
    val safePeriodIndex = selectedPeriodIdx.coerceIn(0, (periods.size - 1).coerceAtLeast(0))
    val activePeriod = periods.getOrNull(safePeriodIndex)

    val currentWeekdays = remember(bundle.classroom.weekdaysSerialized) {
        bundle.classroom.weekdaysSerialized
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
    }
    val weekdaysLabel = remember(currentWeekdays) {
        currentWeekdays.sorted().joinToString(", ") { DateUtils.weekdayShortLabel(it) }
            .ifEmpty { "Definir dias" }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isConsolidated) "${bundle.classroom.name} • Consolidado" else bundle.classroom.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${bundle.school.school.name} • ${bundle.classroom.subject.ifBlank { "Sem matéria" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (isConsolidated) viewModel.closeConsolidated() else onNavigateBack()
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                actions = {
                    IconButton(
                        onClick = { showAddStudentDialog = true },
                        modifier = Modifier.testTag("add_student_button"),
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Adicionar aluno")
                    }
                    TextButton(
                        onClick = {
                            if (isConsolidated) viewModel.closeConsolidated() else viewModel.openConsolidated()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("consolidated_button"),
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isConsolidated) "Diário" else "Consolidado")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
        ) {
            if (!exportError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = exportError!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            if (isConsolidated) {
                ConsolidadoView(
                    data = bundle,
                    isExporting = isExporting,
                    onExportPdf = { viewModel.exportConsolidatedPdf(context) },
                    onExportExcel = { viewModel.exportConsolidatedExcel(context) },
                    modifier = Modifier.weight(1f),
                )
            } else if (activePeriod != null) {
                // Classroom Subject & Weekdays Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Subject Dropdown
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { subjectMenuExpanded = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = bundle.classroom.subject.ifBlank { "Selecionar matéria" },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Alterar matéria", modifier = Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(
                            expanded = subjectMenuExpanded,
                            onDismissRequest = { subjectMenuExpanded = false },
                        ) {
                            bundle.school.subjects.forEach { subj ->
                                DropdownMenuItem(
                                    text = { Text(subj) },
                                    onClick = {
                                        viewModel.updateSubject(subj)
                                        subjectMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    // Weekdays Button
                    OutlinedButton(
                        onClick = { showWeekdaysDialog = true },
                        modifier = Modifier.height(36.dp),
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(weekdaysLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Period Tabs (Bimestre / Trimestre / Semestre)
                ScrollableTabRow(
                    selectedTabIndex = safePeriodIndex,
                    edgePadding = 8.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    periods.forEachIndexed { idx, period ->
                        Tab(
                            selected = idx == safePeriodIndex,
                            onClick = { viewModel.selectPeriod(idx) },
                            text = { Text(period.name, fontWeight = if (idx == safePeriodIndex) FontWeight.Bold else FontWeight.Normal) },
                        )
                    }
                }

                // Aulas Previstas / Aulas Dadas + Gerar PDF / Gerar Planilha
                val meta = bundle.periodMetas.firstOrNull { it.schoolPeriodId == activePeriod.id }
                val periodDaysCount = bundle.lessonDays.count { it.schoolPeriodId == activePeriod.id }
                var plannedText by remember(activePeriod.id, meta?.plannedClasses, periodDaysCount) {
                    mutableStateOf((meta?.plannedClasses ?: (periodDaysCount * 2)).toString())
                }
                var givenText by remember(activePeriod.id, meta?.givenClasses) {
                    mutableStateOf((meta?.givenClasses ?: 0).toString())
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = plannedText,
                        onValueChange = { raw ->
                            plannedText = raw.filter { it.isDigit() }
                            val pVal = plannedText.toIntOrNull() ?: 0
                            val gVal = givenText.toIntOrNull() ?: 0
                            viewModel.updatePeriodCounts(activePeriod.id, pVal, gVal)
                        },
                        label = { Text("Aulas prev.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("planned_classes_input"),
                    )
                    OutlinedTextField(
                        value = givenText,
                        onValueChange = { raw ->
                            givenText = raw.filter { it.isDigit() }
                            val pVal = plannedText.toIntOrNull() ?: 0
                            val gVal = givenText.toIntOrNull() ?: 0
                            viewModel.updatePeriodCounts(activePeriod.id, pVal, gVal)
                        },
                        label = { Text("Aulas dadas") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("given_classes_input"),
                    )
                    Button(
                        onClick = { viewModel.exportPeriodPdf(context, activePeriod.id) },
                        enabled = !isExporting,
                        modifier = Modifier.height(48.dp).testTag("period_pdf_button"),
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { viewModel.exportPeriodExcel(context, activePeriod.id) },
                        enabled = !isExporting,
                        modifier = Modifier.height(48.dp).testTag("period_excel_button"),
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Excel", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // 3 Sub-tabs: Chamada | Notas | Conteúdo
                TabRow(selectedTabIndex = selectedSubTab.ordinal) {
                    DiarySubTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedSubTab == tab,
                            onClick = { viewModel.selectSubTab(tab) },
                            text = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("subtab_${tab.name.lowercase()}"),
                        )
                    }
                }

                // Sub-tab Content
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedSubTab) {
                        DiarySubTab.CHAMADA -> ChamadaTab(
                            data = bundle,
                            periodId = activePeriod.id,
                            onCycleAttendance = viewModel::cycleAttendance,
                            onToggleNoClass = viewModel::toggleNoClassDay,
                            onToggleStrikethrough = viewModel::toggleStudentStrikethrough,
                        )
                        DiarySubTab.NOTAS -> NotasTab(
                            data = bundle,
                            periodId = activePeriod.id,
                            onCreateEvaluation = { name, maxVal ->
                                viewModel.createEvaluation(activePeriod.id, name, maxVal)
                            },
                            onDeleteEvaluation = viewModel::deleteEvaluation,
                            onSaveScore = viewModel::saveStudentScore,
                            onSaveRecoveryAndFinal = { studentId, rec, fin ->
                                viewModel.saveRecoveryAndFinal(activePeriod.id, studentId, rec, fin)
                            },
                        )
                        DiarySubTab.CONTEUDO -> ConteudoTab(
                            data = bundle,
                            periodId = activePeriod.id,
                            onUpdateLessonContent = viewModel::updateLessonContent,
                            onUpdateClassNotes = viewModel::updateClassNotes,
                        )
                    }
                }
            }
        }
    }

    if (showAddStudentDialog) {
        var studentName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddStudentDialog = false },
            title = { Text("Adicionar aluno") },
            text = {
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it },
                    label = { Text("Nome completo do aluno") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_student_name_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (studentName.isNotBlank()) {
                            viewModel.addStudentManually(studentName)
                            showAddStudentDialog = false
                        }
                    },
                    modifier = Modifier.testTag("manual_student_confirm"),
                ) {
                    Text("Adicionar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddStudentDialog = false }) { Text("Cancelar") }
            },
        )
    }

    if (showWeekdaysDialog) {
        var tempDays by remember(currentWeekdays) { mutableStateOf(currentWeekdays) }
        AlertDialog(
            onDismissRequest = { showWeekdaysDialog = false },
            title = { Text("Dias da semana das aulas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Alterar os dias atualiza o calendário de aulas e as aulas previstas de todos os períodos desta turma.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    WeekdaySelectorRow(
                        selectedWeekdays = tempDays,
                        onToggleWeekday = { day ->
                            tempDays = if (day in tempDays) tempDays - day else tempDays + day
                        },
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = tempDays.isNotEmpty(),
                    onClick = {
                        viewModel.updateWeekdays(tempDays)
                        showWeekdaysDialog = false
                    },
                ) {
                    Text("Atualizar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWeekdaysDialog = false }) { Text("Cancelar") }
            },
        )
    }

    exportedFile?.let { file ->
        ExportShareDialog(
            exportedFile = file,
            onDismiss = viewModel::clearExportedFile,
        )
    }
}
