package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.ClassroomEntity
import com.example.data.repository.ClassroomDraft
import com.example.ui.components.WeekdaySelectorRow
import com.example.ui.viewmodel.HomeUiState
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    importDrafts: List<ClassroomDraft>,
    importError: String?,
    isParsingExcel: Boolean,
    onOpenSettings: () -> Unit,
    onSelectSchool: (Long) -> Unit,
    onOpenClassroom: (Long) -> Unit,
    onDeleteClassroom: (Long) -> Unit,
    onPickExcelUri: (android.net.Uri) -> Unit,
    onUpdateDraftSubject: (Int, String) -> Unit,
    onToggleDraftWeekday: (Int, Int) -> Unit,
    onConfirmCreateClasses: () -> Unit,
    onClearImportDrafts: () -> Unit,
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var classroomToDelete by remember { mutableStateOf<ClassroomEntity?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Diário de classe do Prof",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                actions = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Configurações",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (state.classrooms.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showImportDialog = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Criar turmas") },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.testTag("fab_create_classes"),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Greeting Banner
                item {
                    GreetingCard(
                        teacherName = state.teacherName,
                        onOpenSettings = onOpenSettings,
                    )
                }

                // School Profile Switcher
                if (state.schools.isNotEmpty()) {
                    item {
                        SchoolProfileSwitcher(
                            state = state,
                            onSelectSchool = onSelectSchool,
                        )
                    }
                }

                // Empty State or Classrooms List
                if (state.classrooms.isEmpty()) {
                    item {
                        EmptyClassesCard(
                            onCreateClassesClick = { showImportDialog = true },
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Turmas (${state.classrooms.size})",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            TextButton(
                                onClick = { showImportDialog = true },
                                modifier = Modifier.testTag("create_classes_button"),
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Criar turmas")
                            }
                        }
                    }

                    items(state.classrooms, key = { it.id }) { classroom ->
                        ClassroomCard(
                            classroom = classroom,
                            onClick = { onOpenClassroom(classroom.id) },
                            onDeleteClick = { classroomToDelete = classroom },
                        )
                    }

                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showImportDialog) {
        ImportTurmasDialog(
            availableSubjects = state.activeSchool?.subjects.orEmpty(),
            drafts = importDrafts,
            errorMessage = importError,
            isParsing = isParsingExcel,
            onPickExcelUri = onPickExcelUri,
            onUpdateDraftSubject = onUpdateDraftSubject,
            onToggleDraftWeekday = onToggleDraftWeekday,
            onConfirmCreate = {
                onConfirmCreateClasses()
                showImportDialog = false
            },
            onDismiss = {
                onClearImportDrafts()
                showImportDialog = false
            },
        )
    }

    classroomToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { classroomToDelete = null },
            title = { Text("Excluir turma") },
            text = {
                Text("Deseja excluir a turma \"${target.name}\"? Todos os registros de chamada, notas e conteúdos dela serão removidos.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteClassroom(target.id)
                        classroomToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_classroom"),
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { classroomToDelete = null }) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun GreetingCard(
    teacherName: String,
    onOpenSettings: () -> Unit,
) {
    val isConfigured = teacherName.isNotBlank()
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = if (isConfigured) "Olá, $teacherName" else "Olá, professora",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
            )
            if (!isConfigured) {
                Text(
                    text = "Comece configurando seus dados",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.clickable(onClick = onOpenSettings),
                )
            }
        }
    }
}

@Composable
private fun SchoolProfileSwitcher(
    state: HomeUiState,
    onSelectSchool: (Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val active = state.activeSchool

    OutlinedCard(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = state.schools.size > 1) { expanded = true }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = "Escola ativa",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Perfil da escola",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = active?.school?.name ?: "Sem escola",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (active != null) {
                            Text(
                                text = "${active.periodTypeEnum.label} • Nota mínima ${DateUtils.formatGrade(active.school.passingGrade)} • ${active.gradeCalcEnum.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (state.schools.size > 1) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Trocar escola",
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                state.schools.forEach { schoolWithPeriods ->
                    DropdownMenuItem(
                        text = { Text(schoolWithPeriods.school.name) },
                        onClick = {
                            onSelectSchool(schoolWithPeriods.school.id)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyClassesCard(
    onCreateClassesClick: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_classes),
                contentDescription = "Ilustração de diário de classe",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Nenhuma turma configurada",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Crie as turmas a partir de uma planilha de excel que contenha a lista de alunos da turma.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onCreateClassesClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("create_classes_button"),
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Criar turmas")
            }
        }
    }
}

@Composable
private fun ClassroomCard(
    classroom: ClassroomEntity,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val weekdaysLabel = remember(classroom.weekdaysSerialized) {
        classroom.weekdaysSerialized
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .joinToString(", ") { DateUtils.weekdayShortLabel(it) }
            .ifEmpty { "Sem dias definidos" }
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("classroom_card_${classroom.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Class,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = classroom.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = classroom.subject.ifBlank { "Matéria não definida" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Aulas: $weekdaysLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("delete_classroom_${classroom.id}"),
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Excluir turma ${classroom.name}",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Abrir diário",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ImportTurmasDialog(
    availableSubjects: List<String>,
    drafts: List<ClassroomDraft>,
    errorMessage: String?,
    isParsing: Boolean,
    onPickExcelUri: (android.net.Uri) -> Unit,
    onUpdateDraftSubject: (Int, String) -> Unit,
    onToggleDraftWeekday: (Int, Int) -> Unit,
    onConfirmCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onPickExcelUri(uri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 640.dp)
                .padding(vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Criar turmas pela planilha",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Selecione uma planilha Excel (.xlsx) onde cada aba seja uma turma e a coluna A contenha os nomes dos alunos abaixo do cabeçalho \"Nome\", \"Aluno\" ou \"Estudante\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedButton(
                    onClick = {
                        filePickerLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.ms-excel",
                                "text/csv",
                                "*/*",
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("choose_spreadsheet_button"),
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Escolher planilha")
                }

                if (isParsing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                if (drafts.isNotEmpty()) {
                    Text(
                        text = "Turmas encontradas (${drafts.size}):",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    drafts.forEachIndexed { index, draft ->
                        DraftTurmaCard(
                            draft = draft,
                            availableSubjects = availableSubjects,
                            onSubjectChange = { onUpdateDraftSubject(index, it) },
                            onToggleWeekday = { day -> onToggleDraftWeekday(index, day) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = onConfirmCreate,
                        enabled = drafts.isNotEmpty() && drafts.all { it.weekdays.isNotEmpty() },
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("confirm_create_classes_button"),
                    ) {
                        Text("Criar turmas")
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftTurmaCard(
    draft: ClassroomDraft,
    availableSubjects: List<String>,
    onSubjectChange: (String) -> Unit,
    onToggleWeekday: (Int) -> Unit,
) {
    var subjectMenuExpanded by remember { mutableStateOf(false) }

    OutlinedCard(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = draft.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${draft.studentNames.size} alunos",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (availableSubjects.isNotEmpty()) {
                Box {
                    OutlinedTextField(
                        value = draft.subject,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Matéria") },
                        trailingIcon = {
                            IconButton(onClick = { subjectMenuExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Selecionar matéria")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { subjectMenuExpanded = true },
                    )
                    DropdownMenu(
                        expanded = subjectMenuExpanded,
                        onDismissRequest = { subjectMenuExpanded = false },
                    ) {
                        availableSubjects.forEach { subj ->
                            DropdownMenuItem(
                                text = { Text(subj) },
                                onClick = {
                                    onSubjectChange(subj)
                                    subjectMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = draft.subject,
                    onValueChange = onSubjectChange,
                    label = { Text("Matéria") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text(
                text = "Dias da semana com aula:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            WeekdaySelectorRow(
                selectedWeekdays = draft.weekdays,
                onToggleWeekday = onToggleWeekday,
            )
        }
    }
}
