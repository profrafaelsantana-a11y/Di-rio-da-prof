package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.LessonDayEntity
import com.example.data.local.StudentEntity
import com.example.data.model.AttendanceStatus
import com.example.data.model.DiaryCalculator
import com.example.data.repository.FullClassroomData
import com.example.ui.components.ColumnResizeHandle
import com.example.ui.theme.AbsentRedBg
import com.example.ui.theme.AbsentRedText
import com.example.ui.theme.FutureLessonHeaderBg
import com.example.ui.theme.FutureLessonHeaderDarkBg
import com.example.ui.theme.JustifiedAmberBg
import com.example.ui.theme.JustifiedAmberText
import com.example.ui.theme.NoClassAccentText
import com.example.ui.theme.NoClassLightRedBg
import com.example.ui.theme.NoClassLightRedDarkBg
import com.example.ui.theme.PastLessonHeaderBg
import com.example.ui.theme.PastLessonHeaderDarkBg
import com.example.ui.theme.PresentGreenBg
import com.example.ui.theme.PresentGreenText
import com.example.ui.theme.TabularNumberStyle
import com.example.util.DateUtils

@Composable
fun ChamadaTab(
    data: FullClassroomData,
    periodId: Long,
    onCycleAttendance: (lessonDayId: Long, studentId: Long) -> Unit,
    onToggleNoClass: (LessonDayEntity) -> Unit,
    onToggleStrikethrough: (StudentEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val density = LocalDensity.current
    val borderColor = MaterialTheme.colorScheme.outline

    var nameColWidth by remember { mutableStateOf(150.dp) }
    var dayColWidth by remember { mutableStateOf(54.dp) }
    var selectedDayForDialog by remember { mutableStateOf<LessonDayEntity?>(null) }

    val periodDays = remember(data.lessonDays, periodId) {
        data.lessonDays.filter { it.schoolPeriodId == periodId }.sortedBy { it.dateIso }
    }
    val periodEvals = remember(data.evaluations, periodId) {
        data.evaluations.filter { it.schoolPeriodId == periodId }.sortedBy { it.createdOrder }
    }
    val attendanceMap = remember(data.attendances) {
        data.attendances.associate { (it.lessonDayId to it.studentId) to it.status }
    }
    val scoreMap = remember(data.scores) {
        data.scores.associate { (it.evaluationId to it.studentId) to it.score }
    }
    val summaryMap = remember(data.summaries) {
        data.summaries.associateBy { it.schoolPeriodId to it.studentId }
    }

    val todayIso = remember { DateUtils.today().toIso() }

    // Find next upcoming lesson index so it opens right next to the frozen student name column
    val nextLessonIndex = remember(periodDays, todayIso) {
        if (periodDays.isEmpty()) 0
        else {
            val idx = periodDays.indexOfFirst { it.dateIso >= todayIso }
            if (idx >= 0) idx else (periodDays.size - 1)
        }
    }

    val horizontalScrollState = rememberScrollState()
    LaunchedEffect(periodId, periodDays.size) {
        if (periodDays.isNotEmpty()) {
            val targetPx = with(density) { (dayColWidth * nextLessonIndex).roundToPx() }
            horizontalScrollState.scrollTo(targetPx)
        }
    }

    val rowHeight = 44.dp
    val headerHeight = 46.dp
    val summaryColWidth = 56.dp

    if (data.students.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Nenhum aluno cadastrado nesta turma. Use \"Adicionar aluno\" para incluir.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Legend / quick hint
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Toque na célula: P → F → J",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "• Toque na data para \"Sem aula\"",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Synchronized Header + Vertical Scrollable Rows
        val verticalScroll = rememberScrollState()

        // Header Row (Frozen Name | Scrollable Dates | Frozen Faltas & Notas)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight),
        ) {
            // Frozen Student Name Header + Resize Handle
            Box(
                modifier = Modifier
                    .width(nameColWidth)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                    .border(0.8.dp, borderColor),
            ) {
                Text(
                    text = "Aluno",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp, end = 16.dp),
                )
                ColumnResizeHandle(
                    onDragDeltaPx = { delta ->
                        val deltaDp = with(density) { delta.toDp() }
                        nameColWidth = (nameColWidth + deltaDp).coerceIn(110.dp, 280.dp)
                    },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            // Middle Horizontal Scrollable Lesson Dates Header
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizontalScrollState),
                ) {
                    if (periodDays.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .width(140.dp)
                                .fillMaxHeight()
                                .border(0.8.dp, borderColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Sem datas", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        periodDays.forEach { day ->
                            val isPast = day.dateIso <= todayIso
                            val bg = when {
                                day.isNoClass -> if (isDark) NoClassLightRedDarkBg else NoClassLightRedBg
                                isPast -> if (isDark) PastLessonHeaderDarkBg else PastLessonHeaderBg
                                else -> if (isDark) FutureLessonHeaderDarkBg else FutureLessonHeaderBg
                            }
                            Box(
                                modifier = Modifier
                                    .width(dayColWidth)
                                    .fillMaxHeight()
                                    .background(bg)
                                    .border(0.8.dp, borderColor)
                                    .clickable { selectedDayForDialog = day },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = DateUtils.isoToDayMonth(day.dateIso),
                                        style = TabularNumberStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = if (day.isNoClass) NoClassAccentText else MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (day.isNoClass) {
                                        Text(
                                            text = "S/A",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NoClassAccentText,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // Resize handle for date columns width on right edge of date area
                ColumnResizeHandle(
                    onDragDeltaPx = { delta ->
                        val deltaDp = with(density) { delta.toDp() }
                        dayColWidth = (dayColWidth + deltaDp).coerceIn(44.dp, 108.dp)
                    },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            // Frozen Right Summary Headers: Faltas & Notas
            Box(
                modifier = Modifier
                    .width(summaryColWidth)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                    .border(0.8.dp, borderColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Faltas",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Box(
                modifier = Modifier
                    .width(summaryColWidth)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                    .border(0.8.dp, borderColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Notas",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        // Scrollable Student Body Rows
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScroll),
        ) {
            data.students.forEach { student ->
                val totalAbsences = DiaryCalculator.calculateStudentPeriodAbsences(
                    studentId = student.id,
                    periodDays = periodDays,
                    attendanceMap = attendanceMap,
                )
                val avg = DiaryCalculator.calculateStudentPeriodAverage(
                    studentId = student.id,
                    periodEvaluations = periodEvals,
                    scoreMap = scoreMap,
                    calcMethod = data.school.gradeCalcEnum,
                )
                val summary = summaryMap[periodId to student.id]
                val finalGrade = DiaryCalculator.calculateStudentPeriodFinal(
                    average = avg,
                    passingGrade = data.school.school.passingGrade,
                    summary = summary,
                )

                val rowBg = if (student.isStruckThrough) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.surface
                }
                val textDecor = if (student.isStruckThrough) TextDecoration.LineThrough else TextDecoration.None

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight),
                ) {
                    // Frozen Student Name + Tiny Strikethrough Button
                    Row(
                        modifier = Modifier
                            .width(nameColWidth)
                            .fillMaxHeight()
                            .background(rowBg)
                            .border(0.8.dp, borderColor)
                            .padding(start = 8.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = textDecor),
                            color = if (student.isStruckThrough) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onToggleStrikethrough(student) },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("strike_student_${student.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatStrikethrough,
                                contentDescription = "Tachar ${student.name}",
                                tint = if (student.isStruckThrough) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                },
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Middle Horizontally Scrollable Attendance Cells
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScrollState),
                    ) {
                        if (periodDays.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .width(140.dp)
                                    .fillMaxHeight()
                                    .background(rowBg)
                                    .border(0.8.dp, borderColor),
                            )
                        } else {
                            periodDays.forEach { day ->
                                if (day.isNoClass) {
                                    val noClassBg = if (isDark) NoClassLightRedDarkBg else NoClassLightRedBg
                                    Box(
                                        modifier = Modifier
                                            .width(dayColWidth)
                                            .fillMaxHeight()
                                            .background(noClassBg)
                                            .border(0.8.dp, borderColor),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "—",
                                            style = TabularNumberStyle.copy(textDecoration = textDecor),
                                            color = NoClassAccentText,
                                        )
                                    }
                                } else {
                                    val code = attendanceMap[day.id to student.id] ?: AttendanceStatus.PRESENT.code
                                    val (cellBg, cellTextCol) = when (code) {
                                        AttendanceStatus.ABSENT.code -> {
                                            (if (isDark) AbsentRedBg.copy(alpha = 0.2f) else AbsentRedBg) to AbsentRedText
                                        }
                                        AttendanceStatus.JUSTIFIED.code -> {
                                            (if (isDark) JustifiedAmberBg.copy(alpha = 0.2f) else JustifiedAmberBg) to JustifiedAmberText
                                        }
                                        else -> {
                                            (if (student.isStruckThrough) rowBg else if (isDark) rowBg else PresentGreenBg.copy(alpha = 0.35f)) to PresentGreenText
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(dayColWidth)
                                            .fillMaxHeight()
                                            .background(if (student.isStruckThrough) rowBg else cellBg)
                                            .border(0.8.dp, borderColor)
                                            .clickable { onCycleAttendance(day.id, student.id) }
                                            .testTag("att_${day.id}_${student.id}"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = code,
                                            style = TabularNumberStyle.copy(
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = textDecor,
                                            ),
                                            color = if (student.isStruckThrough) MaterialTheme.colorScheme.onSurfaceVariant else cellTextCol,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Frozen Total Faltas (F * 2)
                    Box(
                        modifier = Modifier
                            .width(summaryColWidth)
                            .fillMaxHeight()
                            .background(rowBg)
                            .border(0.8.dp, borderColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = totalAbsences.toString(),
                            style = TabularNumberStyle.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = textDecor,
                            ),
                            color = if (totalAbsences > 0 && !student.isStruckThrough) AbsentRedText else MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    // Frozen Total Notas
                    Box(
                        modifier = Modifier
                            .width(summaryColWidth)
                            .fillMaxHeight()
                            .background(rowBg)
                            .border(0.8.dp, borderColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = DateUtils.formatGrade(finalGrade),
                            style = TabularNumberStyle.copy(textDecoration = textDecor),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    selectedDayForDialog?.let { day ->
        AlertDialog(
            onDismissRequest = { selectedDayForDialog = null },
            icon = { Icon(Icons.Default.Block, contentDescription = null) },
            title = { Text("Aula do dia ${DateUtils.isoToBr(day.dateIso)}") },
            text = {
                Text(
                    if (day.isNoClass) {
                        "Este dia está marcado como \"Sem aula\". Deseja restaurá-lo como dia letivo normal?"
                    } else {
                        "Marcar este dia como \"Sem aula\"? A coluna ficará em vermelho claro e \"Sem aula\" será preenchido no conteúdo."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleNoClass(day)
                        selectedDayForDialog = null
                    },
                    colors = if (!day.isNoClass) {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.testTag("toggle_no_class_confirm"),
                ) {
                    Text(if (day.isNoClass) "Restaurar aula" else "Marcar Sem aula")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDayForDialog = null }) {
                    Text("Fechar")
                }
            },
        )
    }
}
