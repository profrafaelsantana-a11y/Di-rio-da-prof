package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.EvaluationEntity
import com.example.data.local.StudentEntity
import com.example.data.model.DiaryCalculator
import com.example.data.repository.FullClassroomData
import com.example.ui.components.ColumnResizeHandle
import com.example.ui.theme.ApprovedBlueText
import com.example.ui.theme.FailedRedText
import com.example.ui.theme.TabularNumberStyle
import com.example.util.DateUtils

private sealed interface ScoreEditTarget {
    data class EvaluationScore(
        val evaluation: EvaluationEntity,
        val student: StudentEntity,
        val currentValue: Double,
    ) : ScoreEditTarget

    data class RecoveryAndFinal(
        val student: StudentEntity,
        val currentRecovery: Double?,
        val currentFinal: Double?,
    ) : ScoreEditTarget
}

@Composable
fun NotasTab(
    data: FullClassroomData,
    periodId: Long,
    onCreateEvaluation: (name: String, maxValue: Double) -> Unit,
    onDeleteEvaluation: (evaluationId: Long) -> Unit,
    onSaveScore: (evaluationId: Long, studentId: Long, score: Double) -> Unit,
    onSaveRecoveryAndFinal: (studentId: Long, recovery: Double?, finalScore: Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val borderColor = MaterialTheme.colorScheme.outline

    var showCreateEvalDialog by remember { mutableStateOf(false) }
    var evalToDelete by remember { mutableStateOf<EvaluationEntity?>(null) }
    var editTarget by remember { mutableStateOf<ScoreEditTarget?>(null) }

    var nameColWidth by remember { mutableStateOf(130.dp) }
    // Custom resizable width override for the grades viewport (null = fill remaining width)
    var customGradesAreaWidth by remember { mutableStateOf<androidx.compose.ui.unit.Dp?>(null) }

    val periodEvals = remember(data.evaluations, periodId) {
        data.evaluations.filter { it.schoolPeriodId == periodId }.sortedBy { it.createdOrder }
    }
    val scoreMap = remember(data.scores) {
        data.scores.associate { (it.evaluationId to it.studentId) to it.score }
    }
    val summaryMap = remember(data.summaries) {
        data.summaries.associateBy { it.schoolPeriodId to it.studentId }
    }

    val evalColWidth = 76.dp
    val avgColWidth = 58.dp
    val recColWidth = 58.dp
    val finalColWidth = 62.dp
    val summaryTotalWidth = avgColWidth + recColWidth + finalColWidth
    val headerHeight = 48.dp
    val rowHeight = 44.dp

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxSize()) {
        // Top action bar: Add Evaluation button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Avaliações (${periodEvals.size}) • Nota mín.: ${DateUtils.formatGrade(data.school.school.passingGrade)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { showCreateEvalDialog = true },
                modifier = Modifier.testTag("add_evaluation_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Adicionar avaliação")
            }
        }

        if (data.students.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Nenhum aluno cadastrado nesta turma.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val defaultGradesWidth = (maxWidth - nameColWidth - summaryTotalWidth).coerceAtLeast(80.dp)
                val maxGradesWidth = (maxWidth - 96.dp - summaryTotalWidth).coerceAtLeast(80.dp)
                val gradesViewportWidth = (customGradesAreaWidth ?: defaultGradesWidth)
                    .coerceIn(70.dp, maxGradesWidth)

                Column(modifier = Modifier.fillMaxSize()) {
                    // Header Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(headerHeight),
                    ) {
                        // Frozen Student Names Header (resizable)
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
                                    nameColWidth = (nameColWidth + deltaDp).coerceIn(96.dp, 240.dp)
                                },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }

                        // Resizable Grades Area Header (horizontal scroll without changing individual column width!)
                        Box(
                            modifier = Modifier
                                .width(gradesViewportWidth)
                                .fillMaxHeight(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .horizontalScroll(horizontalScrollState),
                            ) {
                                if (periodEvals.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .width(gradesViewportWidth)
                                            .fillMaxHeight()
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                            .border(0.8.dp, borderColor),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Sem avaliações",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    periodEvals.forEach { eval ->
                                        Box(
                                            modifier = Modifier
                                                .width(evalColWidth)
                                                .fillMaxHeight()
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                                .border(0.8.dp, borderColor)
                                                .clickable { evalToDelete = eval }
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = eval.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "(${DateUtils.formatGrade(eval.maxValue)})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            // Drag handle to resize grades viewport width without altering eval column widths
                            ColumnResizeHandle(
                                onDragDeltaPx = { delta ->
                                    val deltaDp = with(density) { delta.toDp() }
                                    val base = customGradesAreaWidth ?: defaultGradesWidth
                                    customGradesAreaWidth = (base + deltaDp).coerceIn(70.dp, maxGradesWidth)
                                },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }

                        // Frozen Right Columns: Média | Rec. | M. Final
                        Box(
                            modifier = Modifier
                                .width(avgColWidth)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                .border(0.8.dp, borderColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Média", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .width(recColWidth)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                .border(0.8.dp, borderColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Rec.", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .width(finalColWidth)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                .border(0.8.dp, borderColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("M. Final", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Body Rows
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(verticalScrollState),
                    ) {
                        data.students.forEach { student ->
                            val rowBg = if (student.isStruckThrough) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                            val textDecor = if (student.isStruckThrough) TextDecoration.LineThrough else TextDecoration.None
                            val avg = DiaryCalculator.calculateStudentPeriodAverage(
                                studentId = student.id,
                                periodEvaluations = periodEvals,
                                scoreMap = scoreMap,
                                calcMethod = data.school.gradeCalcEnum,
                            )
                            val passing = data.school.school.passingGrade
                            val summary = summaryMap[periodId to student.id]
                            val needsRecovery = avg < passing
                            val finalGrade = DiaryCalculator.calculateStudentPeriodFinal(avg, passing, summary)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowHeight),
                            ) {
                                // Frozen Student Name
                                Box(
                                    modifier = Modifier
                                        .width(nameColWidth)
                                        .fillMaxHeight()
                                        .background(rowBg)
                                        .border(0.8.dp, borderColor)
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.bodySmall.copy(textDecoration = textDecor),
                                        color = if (student.isStruckThrough) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                // Resizable Evaluations Viewport
                                Row(
                                    modifier = Modifier
                                        .width(gradesViewportWidth)
                                        .fillMaxHeight()
                                        .horizontalScroll(horizontalScrollState),
                                ) {
                                    if (periodEvals.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .width(gradesViewportWidth)
                                                .fillMaxHeight()
                                                .background(rowBg)
                                                .border(0.8.dp, borderColor),
                                        )
                                    } else {
                                        periodEvals.forEach { eval ->
                                            val score = scoreMap[eval.id to student.id] ?: 0.0
                                            Box(
                                                modifier = Modifier
                                                    .width(evalColWidth)
                                                    .fillMaxHeight()
                                                    .background(rowBg)
                                                    .border(0.8.dp, borderColor)
                                                    .clickable {
                                                        editTarget = ScoreEditTarget.EvaluationScore(
                                                            evaluation = eval,
                                                            student = student,
                                                            currentValue = score,
                                                        )
                                                    }
                                                    .testTag("score_${eval.id}_${student.id}"),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = DateUtils.formatGrade(score),
                                                    style = TabularNumberStyle.copy(textDecoration = textDecor),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Média
                                Box(
                                    modifier = Modifier
                                        .width(avgColWidth)
                                        .fillMaxHeight()
                                        .background(rowBg)
                                        .border(0.8.dp, borderColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = DateUtils.formatGrade(avg),
                                        style = TabularNumberStyle.copy(
                                            fontWeight = FontWeight.Bold,
                                            textDecoration = textDecor,
                                        ),
                                        color = if (avg >= passing) ApprovedBlueText else FailedRedText,
                                    )
                                }

                                // Recuperação
                                Box(
                                    modifier = Modifier
                                        .width(recColWidth)
                                        .fillMaxHeight()
                                        .background(
                                            if (needsRecovery) {
                                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                            } else {
                                                rowBg
                                            }
                                        )
                                        .border(0.8.dp, borderColor)
                                        .clickable(enabled = needsRecovery) {
                                            editTarget = ScoreEditTarget.RecoveryAndFinal(
                                                student = student,
                                                currentRecovery = summary?.recoveryScore,
                                                currentFinal = summary?.manualFinalScore,
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (!needsRecovery) "-" else summary?.recoveryScore?.let { DateUtils.formatGrade(it) } ?: "Lançar",
                                        style = TabularNumberStyle.copy(textDecoration = textDecor),
                                        color = if (needsRecovery) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                // Média Final
                                Box(
                                    modifier = Modifier
                                        .width(finalColWidth)
                                        .fillMaxHeight()
                                        .background(
                                            if (needsRecovery) {
                                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                            } else {
                                                rowBg
                                            }
                                        )
                                        .border(0.8.dp, borderColor)
                                        .clickable(enabled = needsRecovery) {
                                            editTarget = ScoreEditTarget.RecoveryAndFinal(
                                                student = student,
                                                currentRecovery = summary?.recoveryScore,
                                                currentFinal = summary?.manualFinalScore,
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = DateUtils.formatGrade(finalGrade),
                                        style = TabularNumberStyle.copy(
                                            fontWeight = FontWeight.Bold,
                                            textDecoration = textDecor,
                                        ),
                                        color = if (finalGrade >= passing) ApprovedBlueText else FailedRedText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateEvalDialog) {
        CreateEvaluationDialog(
            onConfirm = { name, maxVal ->
                onCreateEvaluation(name, maxVal)
                showCreateEvalDialog = false
            },
            onDismiss = { showCreateEvalDialog = false },
        )
    }

    evalToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { evalToDelete = null },
            icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
            title = { Text("Avaliação: ${target.name}") },
            text = { Text("Valor máximo: ${DateUtils.formatGrade(target.maxValue)}. Deseja excluir esta avaliação?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEvaluation(target.id)
                        evalToDelete = null
                    },
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { evalToDelete = null }) {
                    Text("Fechar")
                }
            },
        )
    }

    editTarget?.let { target ->
        when (target) {
            is ScoreEditTarget.EvaluationScore -> {
                var input by remember(target) {
                    mutableStateOf(
                        if (target.currentValue == 0.0) "" else DateUtils.formatGrade(target.currentValue)
                    )
                }
                AlertDialog(
                    onDismissRequest = { editTarget = null },
                    title = { Text("${target.evaluation.name} — ${target.student.name}") },
                    text = {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            label = { Text("Nota (máx. ${DateUtils.formatGrade(target.evaluation.maxValue)})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("score_dialog_input"),
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val parsed = DateUtils.parseGrade(input) ?: 0.0
                                onSaveScore(target.evaluation.id, target.student.id, parsed)
                                editTarget = null
                            },
                            modifier = Modifier.testTag("score_dialog_save"),
                        ) {
                            Text("Salvar")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { editTarget = null }) { Text("Cancelar") }
                    },
                )
            }
            is ScoreEditTarget.RecoveryAndFinal -> {
                var recInput by remember(target) {
                    mutableStateOf(target.currentRecovery?.let { DateUtils.formatGrade(it) } ?: "")
                }
                var finalInput by remember(target) {
                    mutableStateOf(target.currentFinal?.let { DateUtils.formatGrade(it) } ?: "")
                }
                AlertDialog(
                    onDismissRequest = { editTarget = null },
                    title = { Text("Recuperação — ${target.student.name}") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = recInput,
                                onValueChange = { recInput = it },
                                label = { Text("Nota de Recuperação") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = finalInput,
                                onValueChange = { finalInput = it },
                                label = { Text("Média Final") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val rec = DateUtils.parseGrade(recInput)
                                val fin = DateUtils.parseGrade(finalInput)
                                onSaveRecoveryAndFinal(target.student.id, rec, fin)
                                editTarget = null
                            },
                        ) {
                            Text("Salvar")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { editTarget = null }) { Text("Cancelar") }
                    },
                )
            }
        }
    }
}

@Composable
private fun CreateEvaluationDialog(
    onConfirm: (name: String, maxValue: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var maxValText by remember { mutableStateOf("10,00") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova avaliação") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome da avaliação") },
                    placeholder = { Text("Ex.: Prova 1, Trabalho") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("eval_name_input"),
                )
                OutlinedTextField(
                    value = maxValText,
                    onValueChange = { maxValText = it },
                    label = { Text("Valor da avaliação") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("eval_value_input"),
                )
                if (!error.isNullOrBlank()) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = DateUtils.parseGrade(maxValText)
                    if (name.trim().isEmpty()) {
                        error = "Informe o nome da avaliação."
                        return@Button
                    }
                    if (v == null || v <= 0.0) {
                        error = "Informe um valor válido."
                        return@Button
                    }
                    onConfirm(name.trim(), v)
                },
                modifier = Modifier.testTag("eval_create_confirm"),
            ) {
                Text("Criar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
